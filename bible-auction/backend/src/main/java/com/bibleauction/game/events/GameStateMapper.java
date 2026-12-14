package com.bibleauction.game.events;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.bibleauction.game.domain.Bid;
import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.domain.RoundState;
import com.bibleauction.game.engine.GameRules;

/**
 * The only place internal state is turned into what clients see. Two secrets are enforced here:
 * sealed bid amounts stay hidden until bidding closes, and the answer stays hidden until the round
 * is resolved.
 */
@Component
public class GameStateMapper {
    private static final Set<GamePhase> BIDS_SEALED = EnumSet.of(GamePhase.QUESTION_REVEAL, GamePhase.BIDDING);

    public PublicGameState toPublic(GameRoom room, long version, long serverTime) {
        var s = room.settings();
        var settings = new PublicGameState.Settings(s.mode().name(), s.mode().displayName(), s.totalRounds(),
                s.startingCoins(), s.minPlayers(), s.maxPlayers(), s.chatEnabled(), s.bidSeconds(), s.answerSeconds(),
                GameRules.MIN_BID, GameRules.STEAL_FEE);
        List<PublicGameState.PublicPlayer> players = room.players().stream()
                .map(p -> new PublicGameState.PublicPlayer(p.id(), p.username(), p.avatar(), p.coins(), p.ready(),
                        p.connected(), room.isHost(p.id()), p.left(), powerMap(p)))
                .toList();
        boolean showRound = room.round() != null && room.phase() != GamePhase.WAITING;
        return new PublicGameState(room.code(), version, room.phase().name(),
                room.phaseEndsAt() == null ? null : room.phaseEndsAt().toEpochMilli(), serverTime,
                room.hostId(), settings, players, room.roundNumber(),
                showRound ? toPublicRound(room) : null,
                room.phase() == GamePhase.GAME_FINISHED ? room.finalResults() : null);
    }

    private PublicGameState.PublicRound toPublicRound(GameRoom room) {
        RoundState r = room.round();
        GamePhase phase = room.phase();
        var q = r.question();
        var question = new PublicGameState.PublicQuestion(q.id(), q.category(), q.difficulty(), q.text(), q.hasHint());

        boolean sealed = BIDS_SEALED.contains(phase);
        boolean tieOpen = phase == GamePhase.TIE_BREAK;
        List<PublicGameState.PublicBid> bids = List.of();
        if (!sealed) {
            bids = new ArrayList<>();
            List<String> order = r.auctionOrder();
            for (Bid b : r.bids().values()) {
                Bid tie = r.tieBreakBids().get(b.playerId());
                Integer tieAmount = tieOpen || tie == null ? null : tie.amount();
                int rank = order.indexOf(b.playerId()) + 1;
                bids.add(new PublicGameState.PublicBid(b.playerId(), b.amount(), tieAmount, rank));
            }
        }
        var attempts = r.attempts().stream()
                .map(a -> new PublicGameState.PublicAttempt(a.playerId(), a.answer(), a.correct(), a.timedOut(),
                        a.viaSteal(), a.stake(), a.coinDelta()))
                .toList();
        var powers = r.powerLog().stream()
                .map(u -> new PublicGameState.PublicPower(u.playerId(), u.type().name()))
                .toList();
        PublicGameState.Resolution resolution = null;
        if (r.resolved()) {
            resolution = new PublicGameState.Resolution(q.answer(), q.explanation(), q.reference(), r.winnerId(),
                    new LinkedHashMap<>(r.coinChanges()), r.resultMessage());
        }
        Integer stake = null;
        if (r.currentAnswererId() != null) {
            stake = r.currentIsSteal() ? GameRules.STEAL_FEE : r.effectiveBid(r.currentAnswererId());
        }
        return new PublicGameState.PublicRound(r.number(), question,
                phase == GamePhase.BIDDING ? List.copyOf(r.bids().keySet()) : List.of(),
                List.copyOf(r.tiedPlayerIds()),
                r.tieBreakHeld() ? r.tiedAmount() : null,
                List.copyOf(r.tieBreakBids().keySet()),
                bids,
                sealed || tieOpen ? List.of() : List.copyOf(r.auctionOrder()),
                r.currentAnswererId(), stake, r.currentIsSteal(), r.stealUsed(),
                attempts, powers, resolution);
    }

    public PrivatePlayerState toPrivate(GameRoom room, Player player, long version) {
        RoundState r = room.round();
        Integer myBid = null;
        boolean submitted = false;
        Integer myTie = null;
        boolean tieSubmitted = false;
        List<String> active = List.of();
        String hint = null;
        if (r != null && room.phase() != GamePhase.WAITING) {
            Bid bid = r.bids().get(player.id());
            if (bid != null) {
                submitted = true;
                myBid = bid.amount();
            }
            Bid tie = r.tieBreakBids().get(player.id());
            if (tie != null) {
                tieSubmitted = true;
                myTie = tie.amount();
            }
            List<String> used = new ArrayList<>();
            for (PowerType t : PowerType.values()) {
                if (r.hasUsedPower(player.id(), t)) {
                    used.add(t.name());
                }
            }
            active = used;
            if (r.hasUsedPower(player.id(), PowerType.HINT)) {
                hint = r.question().hint();
            }
        }
        return new PrivatePlayerState(player.id(), room.code(), version, player.coins(), room.isHost(player.id()),
                myBid, submitted, myTie, tieSubmitted, powerMap(player), active, hint);
    }

    private Map<String, Integer> powerMap(Player p) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (PowerType t : PowerType.values()) {
            map.put(t.name(), p.powersLeft(t));
        }
        return map;
    }
}
