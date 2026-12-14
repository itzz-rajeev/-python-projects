package com.bibleauction.support;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import com.bibleauction.game.domain.GameMode;
import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.QuestionData;
import com.bibleauction.game.domain.RoomSettings;
import com.bibleauction.game.engine.AnswerMatcher;
import com.bibleauction.game.engine.AwardsCalculator;
import com.bibleauction.game.engine.GameEngine;
import com.bibleauction.game.engine.GameRecorder;
import com.bibleauction.game.engine.GameRules;
import com.bibleauction.game.engine.GameTimings;
import com.bibleauction.game.engine.QuestionProvider;
import com.bibleauction.game.engine.RoundMessages;

/** Builds a real engine wired to in-memory fakes, plus a room with seated players. */
public class GameFixture {
    public final MutableClock clock = new MutableClock();
    public final ManualScheduler scheduler = new ManualScheduler();
    public final CapturingNotifier notifier = new CapturingNotifier();
    public final Deque<QuestionData> questions = new ArrayDeque<>();
    public final GameEngine engine;
    public final GameRoom room;
    private int questionCounter;

    public GameFixture(int rounds, String... playerNames) {
        QuestionProvider provider = (exclude, round, total, prev) ->
                questions.isEmpty() ? question("Who defeated Goliath?", "David", List.of("King David"), "Son of Jesse")
                        : questions.poll();
        engine = new GameEngine(new GameRules(), new AnswerMatcher(), new AwardsCalculator(), new RoundMessages(),
                provider, scheduler, notifier, GameRecorder.NO_OP, GameTimings.defaults(), clock);
        RoomSettings settings = new RoomSettings(GameMode.CLASSIC, rounds, 1000, 2, 10, true, 20, 15).validated();
        room = new GameRoom("ABC234", settings, clock.instant());
        for (String name : playerNames) {
            addPlayer(name);
        }
    }

    public Player addPlayer(String name) {
        clock.advance(Duration.ofSeconds(1));
        Player p = new Player(UUID.randomUUID().toString(), name, "lion", null, clock.instant(), 1000);
        p.resetForNewGame(1000, GameRules.POWERS_PER_TYPE);
        p.markConnected();
        room.addPlayer(p);
        return p;
    }

    public QuestionData question(String text, String answer, List<String> alternatives, String hint) {
        questionCounter++;
        return new QuestionData("Q" + questionCounter, "Bible Characters", "EASY", text, answer, alternatives,
                "Because the Bible says so.", "1 Samuel 17:50", hint);
    }

    public Player player(String name) {
        return room.players().stream().filter(p -> p.username().equals(name)).findFirst().orElseThrow();
    }

    public String id(String name) {
        return player(name).id();
    }

    /** Marks everyone ready and starts the game, then fires the reveal timer so bidding is open. */
    public void startAndOpenBidding() {
        room.players().forEach(p -> p.setReady(true));
        engine.startGame(room, room.hostId());
        openBidding();
    }

    public void openBidding() {
        if (room.phase() != GamePhase.QUESTION_REVEAL) {
            throw new IllegalStateException("Expected QUESTION_REVEAL but was " + room.phase());
        }
        scheduler.fireLatest();
    }

    public void bid(String name, int amount) {
        engine.submitBid(room, id(name), amount, false);
    }

    public void pass(String name) {
        engine.submitBid(room, id(name), null, true);
    }

    public void answer(String name, String text) {
        engine.submitAnswer(room, id(name), text);
    }

    /** Fires the auction-reveal timer so the first answerer is up. */
    public void toAnswering() {
        if (room.phase() != GamePhase.AUCTION_REVEAL) {
            throw new IllegalStateException("Expected AUCTION_REVEAL but was " + room.phase());
        }
        scheduler.fireLatest();
    }

    public int coins(String name) {
        return player(name).coins();
    }
}
