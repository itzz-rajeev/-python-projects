package com.bibleauction.persistence;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.Bid;
import com.bibleauction.game.domain.FinalResults;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.domain.RoundState;
import com.bibleauction.game.engine.GameRecorder;
import com.bibleauction.persistence.entity.AnswerEntity;
import com.bibleauction.persistence.entity.BidEntity;
import com.bibleauction.persistence.entity.ChatMessageEntity;
import com.bibleauction.persistence.entity.GameRoomEntity;
import com.bibleauction.persistence.entity.GameRoundEntity;
import com.bibleauction.persistence.entity.GameSessionEntity;
import com.bibleauction.persistence.entity.LeaderboardEntryEntity;
import com.bibleauction.persistence.entity.PowerUsageEntity;
import com.bibleauction.persistence.entity.RoomPlayerEntity;
import com.bibleauction.persistence.repository.AnswerRepository;
import com.bibleauction.persistence.repository.BidRepository;
import com.bibleauction.persistence.repository.ChatMessageRepository;
import com.bibleauction.persistence.repository.GameRoomRepository;
import com.bibleauction.persistence.repository.GameRoundRepository;
import com.bibleauction.persistence.repository.GameSessionRepository;
import com.bibleauction.persistence.repository.LeaderboardEntryRepository;
import com.bibleauction.persistence.repository.PowerUsageRepository;
import com.bibleauction.persistence.repository.RoomPlayerRepository;

import jakarta.annotation.PreDestroy;

/**
 * Writes the game's audit trail to PostgreSQL.
 *
 * <p>The engine calls this while holding a room lock, so every method copies the values it needs
 * immediately and hands the database work to a single writer thread. One thread keeps writes in
 * order (a room row exists before its players, a round before its bids), and each task runs in its
 * own transaction. A failed write is logged and never interrupts a live game.
 */
@Component
public class JpaGameRecorder implements GameRecorder {
    private static final Logger log = LoggerFactory.getLogger(JpaGameRecorder.class);

    private final GameRoomRepository rooms;
    private final RoomPlayerRepository players;
    private final GameSessionRepository sessions;
    private final GameRoundRepository rounds;
    private final BidRepository bids;
    private final AnswerRepository answers;
    private final PowerUsageRepository powers;
    private final ChatMessageRepository chats;
    private final LeaderboardEntryRepository leaderboard;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "game-recorder");
        t.setDaemon(true);
        return t;
    });

    public JpaGameRecorder(GameRoomRepository rooms, RoomPlayerRepository players, GameSessionRepository sessions,
                           GameRoundRepository rounds, BidRepository bids, AnswerRepository answers,
                           PowerUsageRepository powers, ChatMessageRepository chats,
                           LeaderboardEntryRepository leaderboard, TransactionTemplate tx, Clock clock) {
        this.rooms = rooms;
        this.players = players;
        this.sessions = sessions;
        this.rounds = rounds;
        this.bids = bids;
        this.answers = answers;
        this.powers = powers;
        this.chats = chats;
        this.leaderboard = leaderboard;
        this.tx = tx;
        this.clock = clock;
    }

    /** Live rooms are in memory, so any room left open by a previous run is now gone. */
    @EventListener(ApplicationReadyEvent.class)
    public void closeRoomsFromPreviousRun() {
        Integer closed = tx.execute(s -> rooms.closeAllOpen());
        if (closed != null && closed > 0) {
            log.info("Closed {} room(s) left open by a previous run", closed);
        }
    }

    @Override
    public void roomCreated(GameRoom room) {
        var s = room.settings();
        GameRoomEntity entity = new GameRoomEntity(room.id(), room.code(), s.mode().name(), s.totalRounds(),
                s.startingCoins(), s.minPlayers(), s.maxPlayers(), s.chatEnabled(), room.createdAt());
        write(status -> rooms.save(entity));
    }

    @Override
    public void playerJoined(GameRoom room, Player player) {
        UUID roomId = room.id();
        UUID hostId = uuid(room.hostId());
        RoomPlayerEntity entity = new RoomPlayerEntity(uuid(player.id()), roomId, player.userId(),
                player.username(), player.avatar(), player.coins(), player.joinedAt());
        write(status -> {
            players.save(entity);
            rooms.findById(roomId).ifPresent(r -> r.setHostPlayerId(hostId));
        });
    }

    @Override
    public void playerLeft(GameRoom room, Player player) {
        UUID playerId = uuid(player.id());
        Instant at = clock.instant();
        write(status -> players.findById(playerId).ifPresent(p -> p.setLeftAt(at)));
    }

    @Override
    public void sessionStarted(GameRoom room) {
        var s = room.settings();
        GameSessionEntity entity = new GameSessionEntity(room.sessionId(), room.id(), s.mode().name(),
                s.totalRounds(), clock.instant());
        UUID roomId = room.id();
        write(status -> {
            sessions.save(entity);
            rooms.findById(roomId).ifPresent(r -> r.setStatus("IN_GAME"));
        });
    }

    @Override
    public void roundStarted(GameRoom room) {
        RoundState round = room.round();
        UUID sessionId = room.sessionId();
        GameRoundEntity entity = new GameRoundEntity(round.id(), sessionId, round.question().id(), round.number(),
                clock.instant());
        int number = round.number();
        String phase = room.phase().name();
        write(status -> {
            rounds.save(entity);
            sessions.findById(sessionId).ifPresent(s -> {
                s.setCurrentRound(number);
                s.setGameState(phase);
            });
        });
    }

    @Override
    public void bidsClosed(GameRoom room) {
        RoundState round = room.round();
        Instant at = clock.instant();
        List<BidEntity> rows = new ArrayList<>();
        for (Bid b : round.bids().values()) {
            rows.add(new BidEntity(UUID.randomUUID(), round.id(), uuid(b.playerId()), b.amount(),
                    b.isPass() ? "PASSED" : "PLACED", at));
        }
        write(status -> bids.saveAll(rows));
    }

    @Override
    public void answerRecorded(GameRoom room, AnswerAttempt attempt) {
        AnswerEntity entity = new AnswerEntity(UUID.randomUUID(), room.round().id(), uuid(attempt.playerId()),
                attempt.answer(), attempt.correct(), attempt.coinDelta(), attempt.viaSteal(), clock.instant());
        write(status -> answers.save(entity));
    }

    @Override
    public void powerUsed(GameRoom room, Player player, PowerType type) {
        PowerUsageEntity entity = new PowerUsageEntity(UUID.randomUUID(), room.round().id(), uuid(player.id()),
                type.name(), clock.instant());
        write(status -> powers.save(entity));
    }

    @Override
    public void roundCompleted(GameRoom room) {
        RoundState round = room.round();
        UUID roundId = round.id();
        UUID winner = uuid(round.winnerId());
        UUID sessionId = room.sessionId();
        Instant at = clock.instant();
        write(status -> {
            rounds.findById(roundId).ifPresent(r -> r.complete(winner, at));
            sessions.findById(sessionId).ifPresent(s -> s.setGameState("ROUND_RESULT"));
        });
    }

    @Override
    public void gameFinished(GameRoom room) {
        UUID sessionId = room.sessionId();
        UUID roomId = room.id();
        Instant at = clock.instant();
        FinalResults results = room.finalResults();
        List<LeaderboardEntryEntity> rows = results.standings().stream()
                .map(s -> new LeaderboardEntryEntity(UUID.randomUUID(), sessionId, uuid(s.playerId()), s.coins(),
                        s.rank()))
                .toList();
        write(status -> {
            sessions.findById(sessionId).ifPresent(s -> {
                s.setGameState("GAME_FINISHED");
                s.setFinishedAt(at);
            });
            leaderboard.saveAll(rows);
            for (LeaderboardEntryEntity row : rows) {
                players.findById(row.getPlayerId()).ifPresent(p -> p.setCoins(row.getFinalCoins()));
            }
            rooms.findById(roomId).ifPresent(r -> r.setStatus("FINISHED"));
        });
    }

    @Override
    public void roomClosed(GameRoom room) {
        UUID roomId = room.id();
        Instant at = clock.instant();
        write(status -> rooms.findById(roomId).ifPresent(r -> {
            r.setStatus("CLOSED");
            r.setClosedAt(at);
        }));
    }

    @Override
    public void chatMessage(GameRoom room, Player player, String message) {
        ChatMessageEntity entity = new ChatMessageEntity(UUID.randomUUID(), room.id(), uuid(player.id()), message,
                clock.instant());
        write(status -> chats.save(entity));
    }

    /** Blocks until every queued write has run. Used by tests and on shutdown. */
    public void flush() {
        try {
            writer.submit(() -> { }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Recorder flush failed", e);
        }
    }

    @PreDestroy
    public void shutdown() throws InterruptedException {
        writer.shutdown();
        writer.awaitTermination(10, TimeUnit.SECONDS);
    }

    private void write(Consumer<TransactionStatus> work) {
        writer.execute(() -> {
            try {
                tx.executeWithoutResult(work);
            } catch (RuntimeException e) {
                log.error("Failed to record game event", e);
            }
        });
    }

    private static UUID uuid(String id) {
        return id == null ? null : UUID.fromString(id);
    }
}
