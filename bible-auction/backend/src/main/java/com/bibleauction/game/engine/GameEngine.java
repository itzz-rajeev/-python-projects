package com.bibleauction.game.engine;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.Bid;
import com.bibleauction.game.domain.FinalResults;
import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.domain.QuestionData;
import com.bibleauction.game.domain.RoundState;
import com.bibleauction.game.events.GameEventType;

/**
 * The authoritative game loop. Every public method and every timer callback runs while holding the
 * room's monitor, so a room is only ever mutated by one thread at a time.
 *
 * <p>Timers are tagged with the room's phase sequence number when scheduled. A timer whose phase has
 * already ended (because everyone bid early, the host skipped ahead, etc.) finds a different sequence
 * number and does nothing, so no phase can be resolved twice.
 */
@Service
public class GameEngine {
    private static final Logger log = LoggerFactory.getLogger(GameEngine.class);
    private static final Set<GamePhase> HINT_PHASES =
            EnumSet.of(GamePhase.BIDDING, GamePhase.TIE_BREAK, GamePhase.AUCTION_REVEAL, GamePhase.ANSWERING);

    private final GameRules rules;
    private final AnswerMatcher matcher;
    private final AwardsCalculator awards;
    private final RoundMessages messages;
    private final QuestionProvider questions;
    private final GameScheduler scheduler;
    private final GameNotifier notifier;
    private final GameRecorder recorder;
    private final GameTimings timings;
    private final Clock clock;

    public GameEngine(GameRules rules, AnswerMatcher matcher, AwardsCalculator awards, RoundMessages messages,
                      QuestionProvider questions, GameScheduler scheduler, GameNotifier notifier,
                      GameRecorder recorder, GameTimings timings, Clock clock) {
        this.rules = rules;
        this.matcher = matcher;
        this.awards = awards;
        this.messages = messages;
        this.questions = questions;
        this.scheduler = scheduler;
        this.notifier = notifier;
        this.recorder = recorder;
        this.timings = timings;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- host controls

    public void startGame(GameRoom room, String playerId) {
        synchronized (room) {
            requireMember(room, playerId);
            requireHost(room, playerId);
            requirePhase(room, GamePhase.WAITING);
            List<Player> connected = room.connectedPlayers();
            if (connected.size() < room.settings().minPlayers()) {
                throw GameException.conflict("NOT_ENOUGH_PLAYERS",
                        "Need at least " + room.settings().minPlayers() + " connected players to start");
            }
            boolean allReady = connected.stream().allMatch(p -> p.ready() || room.isHost(p.id()));
            if (!allReady) {
                throw GameException.conflict("PLAYERS_NOT_READY", "Every player must be ready before starting");
            }
            for (Player p : room.players()) {
                p.resetForNewGame(room.settings().startingCoins(), GameRules.POWERS_PER_TYPE);
            }
            room.startSession(java.util.UUID.randomUUID());
            room.touch(now());
            recorder.sessionStarted(room);
            notifier.publish(room, GameEventType.GAME_STARTED, Map.of());
            beginRound(room);
        }
    }

    /** Host skips the result screen. */
    public void nextRound(GameRoom room, String playerId) {
        synchronized (room) {
            requireMember(room, playerId);
            requireHost(room, playerId);
            requirePhase(room, GamePhase.ROUND_RESULT);
            advanceAfterRound(room);
        }
    }

    /** Host takes everyone from the winner screen back to the lobby for another game. */
    public void playAgain(GameRoom room, String playerId) {
        synchronized (room) {
            requireMember(room, playerId);
            requireHost(room, playerId);
            requirePhase(room, GamePhase.GAME_FINISHED);
            List<String> departed = room.players().stream().filter(Player::left).map(Player::id).toList();
            departed.forEach(room::removePlayer);
            room.resetToLobby();
            room.players().forEach(p -> p.resetForNewGame(room.settings().startingCoins(), GameRules.POWERS_PER_TYPE));
            room.touch(now());
            notifier.publish(room, GameEventType.RETURNED_TO_LOBBY, Map.of());
        }
    }

    // ---------------------------------------------------------------- player actions

    /** A sealed bid ({@code pass == true} or an amount). During a tie-break this is the sudden-death raise. */
    public void submitBid(GameRoom room, String playerId, Integer amount, boolean pass) {
        synchronized (room) {
            Player player = requireMember(room, playerId);
            if (room.phase() == GamePhase.TIE_BREAK) {
                submitTieBreakBid(room, player, amount, pass);
                return;
            }
            requirePhase(room, GamePhase.BIDDING);
            RoundState round = room.round();
            if (round.bids().containsKey(playerId)) {
                throw GameException.conflict("DUPLICATE_BID", "You already submitted a bid this round");
            }
            int value = pass ? 0 : rules.validateBid(player, amount);
            round.bids().put(playerId, new Bid(playerId, value, room.nextBidSequence()));
            room.touch(now());
            notifier.publish(room, GameEventType.BID_SUBMITTED, Map.of("playerId", playerId));
            if (allBidsIn(room)) {
                closeBidding(room);
            }
        }
    }

    public void submitAnswer(GameRoom room, String playerId, String answer) {
        synchronized (room) {
            Player player = requireMember(room, playerId);
            requirePhase(room, GamePhase.ANSWERING);
            if (!playerId.equals(room.round().currentAnswererId())) {
                throw GameException.forbidden("NOT_YOUR_TURN", "It is not your turn to answer");
            }
            String text = answer == null ? "" : answer.strip();
            if (text.isEmpty()) {
                throw GameException.badRequest("EMPTY_ANSWER", "Type an answer first");
            }
            if (text.length() > AnswerMatcher.MAX_ANSWER_LENGTH) {
                text = text.substring(0, AnswerMatcher.MAX_ANSWER_LENGTH);
            }
            room.touch(now());
            settleAttempt(room, player, text, false);
        }
    }

    public void usePower(GameRoom room, String playerId, PowerType type) {
        synchronized (room) {
            Player player = requireMember(room, playerId);
            if (type == null) {
                throw GameException.badRequest("INVALID_POWER", "Unknown power");
            }
            if (!room.phase().inGame() || room.round() == null || room.round().resolved()) {
                throw GameException.conflict("POWER_NOT_ALLOWED", "Powers can only be used during a round");
            }
            if (player.powersLeft(type) <= 0) {
                throw GameException.conflict("POWER_EXHAUSTED", "You have no " + label(type) + " left");
            }
            RoundState round = room.round();
            if (round.hasUsedPower(playerId, type)) {
                throw GameException.conflict("POWER_ALREADY_ACTIVE", label(type) + " is already active this round");
            }
            switch (type) {
                case DOUBLE_DOWN, SHIELD -> validateStakePower(room, player, type);
                case HINT -> validateHint(room);
                case STEAL -> validateSteal(room, player);
            }
            player.consumePower(type);
            round.recordPower(playerId, type);
            recorder.powerUsed(room, player, type);
            room.touch(now());
            if (type == PowerType.STEAL) {
                beginSteal(room, player);
            }
            notifier.publish(room, GameEventType.POWER_USED, Map.of("playerId", playerId, "power", type.name()));
        }
    }

    // ---------------------------------------------------------------- availability changes

    /** Called when a player disconnects or leaves mid-game so the game never waits on an absent player. */
    public void onPlayerUnavailable(GameRoom room, Player player) {
        synchronized (room) {
            if (room.phase() == GamePhase.BIDDING && allBidsIn(room)) {
                closeBidding(room);
            } else if (room.phase() == GamePhase.TIE_BREAK && allTieBidsIn(room)) {
                finalizeAuction(room);
            } else if (room.phase() == GamePhase.ANSWERING && player.left()
                    && player.id().equals(room.round().currentAnswererId())) {
                settleAttempt(room, player, null, true);
            }
        }
    }

    // ---------------------------------------------------------------- phase machinery

    private void beginRound(GameRoom room) {
        String previousCategory = room.round() == null ? null : room.round().question().category();
        QuestionData question = questions.pick(room.usedQuestionIds(), room.roundNumber() + 1,
                room.settings().totalRounds(), previousCategory);
        room.startRound(question);
        enter(room, GamePhase.QUESTION_REVEAL, timings.questionRevealSeconds());
        recorder.roundStarted(room);
        notifier.publish(room, GameEventType.QUESTION_REVEALED, Map.of("roundNumber", room.roundNumber()));
        schedule(room, timings.questionRevealSeconds(), () -> openBidding(room));
    }

    private void openBidding(GameRoom room) {
        enter(room, GamePhase.BIDDING, room.settings().bidSeconds());
        RoundState round = room.round();
        for (Player p : room.players()) {
            if (p.left() || !rules.canAffordMinimumBid(p)) {
                round.bids().put(p.id(), new Bid(p.id(), 0, room.nextBidSequence()));
            }
        }
        notifier.publish(room, GameEventType.BIDDING_TIMER_UPDATED,
                Map.of("endsAt", room.phaseEndsAt().toEpochMilli()));
        schedule(room, room.settings().bidSeconds(), () -> closeBidding(room));
        if (allBidsIn(room)) {
            closeBidding(room);
        }
    }

    private void closeBidding(GameRoom room) {
        RoundState round = room.round();
        for (Player p : room.players()) {
            round.bids().computeIfAbsent(p.id(), id -> new Bid(id, 0, room.nextBidSequence()));
        }
        recorder.bidsClosed(room);
        List<Bid> live = round.bids().values().stream()
                .filter(b -> !b.isPass())
                .sorted(Comparator.comparingInt(Bid::amount).reversed().thenComparingLong(Bid::sequence))
                .toList();
        if (live.isEmpty()) {
            recordBidStats(room);
            notifier.publish(room, GameEventType.BIDDING_CLOSED, Map.of("tie", false));
            resolveRound(room, null);
            return;
        }
        int top = live.get(0).amount();
        Set<String> tied = live.stream().filter(b -> b.amount() == top).map(Bid::playerId)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        if (tied.size() > 1) {
            round.startTieBreak(tied, top);
            enter(room, GamePhase.TIE_BREAK, timings.tieBreakSeconds());
            notifier.publish(room, GameEventType.BIDDING_CLOSED, Map.of("tie", true));
            notifier.publish(room, GameEventType.TIE_BREAK_STARTED,
                    Map.of("playerIds", List.copyOf(tied), "amount", top));
            schedule(room, timings.tieBreakSeconds(), () -> finalizeAuction(room));
            if (allTieBidsIn(room)) {
                finalizeAuction(room);
            }
            return;
        }
        notifier.publish(room, GameEventType.BIDDING_CLOSED, Map.of("tie", false));
        finalizeAuction(room);
    }

    private void submitTieBreakBid(GameRoom room, Player player, Integer amount, boolean pass) {
        RoundState round = room.round();
        if (!round.tiedPlayerIds().contains(player.id())) {
            throw GameException.forbidden("NOT_IN_TIE_BREAK", "Only tied players bid in sudden death");
        }
        if (round.tieBreakBids().containsKey(player.id())) {
            throw GameException.conflict("DUPLICATE_BID", "You already submitted your sudden-death bid");
        }
        int value = 0;
        if (!pass) {
            value = rules.validateBid(player, amount);
            if (value < round.tiedAmount()) {
                throw GameException.badRequest("BID_TOO_LOW",
                        "Sudden-death bids must be at least the tied amount of " + round.tiedAmount());
            }
        }
        round.tieBreakBids().put(player.id(), new Bid(player.id(), value, room.nextBidSequence()));
        room.touch(now());
        notifier.publish(room, GameEventType.BID_SUBMITTED, Map.of("playerId", player.id(), "tieBreak", true));
        if (allTieBidsIn(room)) {
            finalizeAuction(room);
        }
    }

    /**
     * Orders bidders for answering. Highest stake first; among equal stakes a sudden-death raiser beats a
     * player who held, earlier raises beat later ones, and finally earlier sealed bids beat later ones.
     */
    private void finalizeAuction(GameRoom room) {
        RoundState round = room.round();
        recordBidStats(room);
        Comparator<Bid> order = Comparator
                .comparingInt((Bid b) -> round.effectiveBid(b.playerId())).reversed()
                .thenComparingLong(b -> tieSequence(round, b.playerId()))
                .thenComparingLong(Bid::sequence);
        List<String> ranking = round.bids().values().stream()
                .filter(b -> !b.isPass())
                .sorted(order)
                .map(Bid::playerId)
                .toList();
        round.auctionOrder().addAll(ranking);
        round.answerQueue().addAll(ranking);
        enter(room, GamePhase.AUCTION_REVEAL, timings.auctionRevealSeconds());
        notifier.publish(room, GameEventType.AUCTION_RESULTS, Map.of("order", ranking));
        schedule(room, timings.auctionRevealSeconds(), () -> nextAnswerer(room));
    }

    private long tieSequence(RoundState round, String playerId) {
        Bid tie = round.tieBreakBids().get(playerId);
        return tie == null || tie.isPass() ? Long.MAX_VALUE : tie.sequence();
    }

    private void nextAnswerer(GameRoom room) {
        RoundState round = room.round();
        String next = null;
        while (!round.answerQueue().isEmpty()) {
            String candidate = round.answerQueue().poll();
            boolean eligible = !round.attempted().contains(candidate)
                    && room.player(candidate).map(Player::active).orElse(false);
            if (eligible) {
                next = candidate;
                break;
            }
        }
        if (next == null) {
            resolveRound(room, null);
            return;
        }
        round.setCurrentAnswerer(next, false);
        enter(room, GamePhase.ANSWERING, room.settings().answerSeconds());
        notifier.publish(room, GameEventType.ANSWER_TURN,
                Map.of("playerId", next, "stake", round.effectiveBid(next)));
        scheduleAnswerTimeout(room);
    }

    private void scheduleAnswerTimeout(GameRoom room) {
        schedule(room, room.settings().answerSeconds(), () -> {
            String current = room.round().currentAnswererId();
            room.player(current).ifPresent(p -> settleAttempt(room, p, null, true));
        });
    }

    private void beginSteal(GameRoom room, Player stealer) {
        RoundState round = room.round();
        String displaced = round.currentAnswererId();
        round.answerQueue().addFirst(displaced);
        round.markStealUsed(displaced);
        round.setCurrentAnswerer(stealer.id(), true);
        enter(room, GamePhase.ANSWERING, room.settings().answerSeconds());
        scheduleAnswerTimeout(room);
        notifier.publish(room, GameEventType.ANSWER_TURN,
                Map.of("playerId", stealer.id(), "stake", GameRules.STEAL_FEE, "steal", true));
    }

    private void settleAttempt(GameRoom room, Player player, String answer, boolean timedOut) {
        RoundState round = room.round();
        boolean correct = !timedOut && matcher.matches(answer, round.question());
        AnswerAttempt attempt;
        if (round.currentIsSteal()) {
            attempt = rules.settleSteal(player, round.effectiveBid(round.stealDisplacedId()), answer, correct, timedOut);
        } else {
            attempt = rules.settleBid(player, round.effectiveBid(player.id()), answer, correct, timedOut,
                    round.hasUsedPower(player.id(), PowerType.DOUBLE_DOWN),
                    round.hasUsedPower(player.id(), PowerType.SHIELD));
        }
        round.attempts().add(attempt);
        round.attempted().add(player.id());
        round.addCoinChange(player.id(), attempt.coinDelta());
        player.stats().recordAttempt(correct, attempt.coinDelta());
        recorder.answerRecorded(room, attempt);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("playerId", player.id());
        result.put("answer", answer == null ? "" : answer);
        result.put("correct", correct);
        result.put("timedOut", timedOut);
        result.put("coinDelta", attempt.coinDelta());
        result.put("steal", attempt.viaSteal());
        if (!timedOut) {
            notifier.publish(room, GameEventType.ANSWER_SUBMITTED, Map.of("playerId", player.id()));
        }
        notifier.publish(room, GameEventType.ANSWER_RESULT, result);
        notifier.publish(room, GameEventType.PLAYER_BALANCE_UPDATED,
                Map.of("playerId", player.id(), "coins", player.coins(), "delta", attempt.coinDelta()));
        if (correct) {
            resolveRound(room, player.id());
        } else {
            nextAnswerer(room);
        }
    }

    private void resolveRound(GameRoom room, String winnerId) {
        RoundState round = room.round();
        round.resolve(winnerId, messages.headline(room, round, winnerId));
        enter(room, GamePhase.ROUND_RESULT, timings.roundResultSeconds());
        recorder.roundCompleted(room);
        notifier.publish(room, GameEventType.ROUND_COMPLETED,
                winnerId == null ? Map.of() : Map.of("winnerId", winnerId));
        schedule(room, timings.roundResultSeconds(), () -> advanceAfterRound(room));
    }

    private void advanceAfterRound(GameRoom room) {
        if (room.isLastRound()) {
            finishGame(room);
        } else {
            beginRound(room);
        }
    }

    private void finishGame(GameRoom room) {
        FinalResults results = awards.calculate(room);
        room.setFinalResults(results);
        enter(room, GamePhase.GAME_FINISHED, null);
        recorder.gameFinished(room);
        notifier.publish(room, GameEventType.GAME_COMPLETED,
                Map.of("winnerId", results.standings().isEmpty() ? "" : results.standings().get(0).playerId()));
    }

    // ---------------------------------------------------------------- power validation

    private void validateStakePower(GameRoom room, Player player, PowerType type) {
        if (room.phase() != GamePhase.BIDDING && room.phase() != GamePhase.TIE_BREAK) {
            throw GameException.conflict("POWER_NOT_ALLOWED", label(type) + " can only be activated while bidding");
        }
        Bid bid = room.round().bids().get(player.id());
        if (bid == null || bid.isPass()) {
            throw GameException.conflict("POWER_NEEDS_BID", "Place a bid before activating " + label(type));
        }
        PowerType other = type == PowerType.DOUBLE_DOWN ? PowerType.SHIELD : PowerType.DOUBLE_DOWN;
        if (room.round().hasUsedPower(player.id(), other)) {
            throw GameException.conflict("POWER_CONFLICT", "Double Down and Shield cannot be combined");
        }
    }

    private void validateHint(GameRoom room) {
        if (!HINT_PHASES.contains(room.phase())) {
            throw GameException.conflict("POWER_NOT_ALLOWED", "Hints are available once bidding opens");
        }
        if (!room.round().question().hasHint()) {
            throw GameException.conflict("NO_HINT", "This question has no hint");
        }
    }

    private void validateSteal(GameRoom room, Player player) {
        RoundState round = room.round();
        if (room.phase() != GamePhase.ANSWERING) {
            throw GameException.conflict("POWER_NOT_ALLOWED", "Steal can only be used while someone is answering");
        }
        if (round.stealUsed() || round.currentIsSteal()) {
            throw GameException.conflict("STEAL_TAKEN", "Someone already stole this round");
        }
        if (player.id().equals(round.currentAnswererId())) {
            throw GameException.conflict("CANNOT_STEAL_SELF", "You are already answering");
        }
        if (round.attempted().contains(player.id())) {
            throw GameException.conflict("ALREADY_ATTEMPTED", "You already answered this round");
        }
        if (player.coins() < GameRules.STEAL_FEE) {
            throw GameException.conflict("CANNOT_AFFORD_STEAL", "Steal costs " + GameRules.STEAL_FEE + " coins");
        }
    }

    // ---------------------------------------------------------------- helpers

    /**
     * True when every connected player has bid. Disconnected players are not waited for (they auto-pass
     * when the timer ends). With nobody connected the timer is left to run, so a room whose players are
     * all refreshing does not race through its rounds.
     */
    private boolean allBidsIn(GameRoom room) {
        Map<String, Bid> bids = room.round().bids();
        List<Player> waitingOn = room.players().stream().filter(p -> p.active() && p.connected()).toList();
        return !waitingOn.isEmpty() && waitingOn.stream().allMatch(p -> bids.containsKey(p.id()));
    }

    private boolean allTieBidsIn(GameRoom room) {
        RoundState round = room.round();
        List<Player> waitingOn = round.tiedPlayerIds().stream()
                .map(room::player)
                .flatMap(java.util.Optional::stream)
                .filter(p -> p.active() && p.connected())
                .toList();
        return !waitingOn.isEmpty() && waitingOn.stream().allMatch(p -> round.tieBreakBids().containsKey(p.id()));
    }

    private void recordBidStats(GameRoom room) {
        RoundState round = room.round();
        for (Bid bid : round.bids().values()) {
            room.player(bid.playerId()).ifPresent(p -> p.stats().recordBid(round.effectiveBid(bid.playerId())));
        }
    }

    private void enter(GameRoom room, GamePhase phase, Integer seconds) {
        Instant endsAt = seconds == null ? null : now().plusSeconds(seconds);
        room.transitionTo(phase, endsAt);
    }

    private void schedule(GameRoom room, int seconds, Runnable action) {
        long seq = room.phaseSeq();
        scheduler.schedule(Duration.ofSeconds(seconds), () -> {
            synchronized (room) {
                if (room.closed() || room.phaseSeq() != seq) {
                    return;
                }
                try {
                    action.run();
                } catch (RuntimeException e) {
                    log.error("Timer action failed in room {} during {}", room.code(), room.phase(), e);
                }
            }
        });
    }

    private Player requireMember(GameRoom room, String playerId) {
        Player player = room.player(playerId).orElseThrow(() ->
                GameException.forbidden("NOT_A_MEMBER", "You are not a member of this room"));
        if (player.left()) {
            throw GameException.forbidden("NOT_A_MEMBER", "You have left this room");
        }
        return player;
    }

    private void requireHost(GameRoom room, String playerId) {
        if (!room.isHost(playerId)) {
            throw GameException.forbidden("HOST_ONLY", "Only the host can do that");
        }
    }

    private void requirePhase(GameRoom room, GamePhase phase) {
        if (room.phase() != phase) {
            throw GameException.conflict("WRONG_PHASE", "That action is not allowed right now");
        }
    }

    private static String label(PowerType type) {
        return switch (type) {
            case DOUBLE_DOWN -> "Double Down";
            case SHIELD -> "Shield";
            case HINT -> "Hint";
            case STEAL -> "Steal";
        };
    }

    private Instant now() {
        return clock.instant();
    }
}
