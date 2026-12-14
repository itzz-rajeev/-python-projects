package com.bibleauction.game.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * In-memory aggregate for one room. The engine is the only writer, and every access is made while
 * holding this object's monitor ({@code synchronized (room)}), so the class itself is not thread-safe.
 */
public class GameRoom {
    private final UUID id = UUID.randomUUID();
    private final String code;
    private final RoomSettings settings;
    private final Instant createdAt;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private String hostId;

    private GamePhase phase = GamePhase.WAITING;
    /** Incremented on every phase change; scheduled timers carry the value they were created for. */
    private long phaseSeq;
    private Instant phaseEndsAt;
    private long bidSequence;

    private UUID sessionId;
    private int roundNumber;
    private RoundState round;
    private final Set<String> usedQuestionIds = new HashSet<>();
    private FinalResults finalResults;
    private Instant lastActivity;
    private boolean closed;
    private long stateVersion;

    public GameRoom(String code, RoomSettings settings, Instant createdAt) {
        this.code = code;
        this.settings = settings;
        this.createdAt = createdAt;
        this.lastActivity = createdAt;
    }

    public void transitionTo(GamePhase next, Instant endsAt) {
        if (!phase.canTransitionTo(next)) {
            throw new IllegalStateException("Illegal transition " + phase + " -> " + next);
        }
        phase = next;
        phaseEndsAt = endsAt;
        phaseSeq++;
    }

    /** Extends or shortens the current phase without changing it; invalidates any pending timer. */
    public void rescheduleCurrentPhase(Instant endsAt) {
        phaseEndsAt = endsAt;
        phaseSeq++;
    }

    public void addPlayer(Player player) {
        players.put(player.id(), player);
        if (hostId == null) {
            hostId = player.id();
        }
    }

    public void removePlayer(String playerId) {
        players.remove(playerId);
        if (playerId.equals(hostId)) {
            hostId = null;
            reassignHost();
        }
    }

    /** Hands host to the longest-seated connected player. Returns true if the host changed. */
    public boolean reassignHost() {
        Optional<Player> next = players.values().stream()
                .filter(p -> !p.id().equals(hostId))
                .filter(Player::connected)
                .min(Comparator.comparing(Player::joinedAt));
        if (next.isEmpty() && hostId == null) {
            next = players.values().stream().min(Comparator.comparing(Player::joinedAt));
        }
        if (next.isPresent()) {
            hostId = next.get().id();
            return true;
        }
        return false;
    }

    /** Monotonic version stamped on every broadcast so clients can discard stale snapshots. */
    public long nextStateVersion() {
        return ++stateVersion;
    }

    public long stateVersion() {
        return stateVersion;
    }

    public long nextBidSequence() {
        return ++bidSequence;
    }

    public void startSession(UUID sessionId) {
        this.sessionId = sessionId;
        this.roundNumber = 0;
        this.round = null;
        this.finalResults = null;
        this.usedQuestionIds.clear();
    }

    public RoundState startRound(QuestionData question) {
        roundNumber++;
        usedQuestionIds.add(question.id());
        round = new RoundState(roundNumber, question);
        return round;
    }

    public void resetToLobby() {
        transitionTo(GamePhase.WAITING, null);
        round = null;
        roundNumber = 0;
        finalResults = null;
        sessionId = null;
        players.values().forEach(p -> p.setReady(false));
    }

    public boolean isLastRound() {
        return roundNumber >= settings.totalRounds();
    }

    public Optional<Player> player(String playerId) {
        return Optional.ofNullable(players.get(playerId));
    }

    public Collection<Player> players() {
        return players.values();
    }

    public List<Player> connectedPlayers() {
        return players.values().stream().filter(Player::connected).toList();
    }

    public List<Player> ranking() {
        List<Player> ranked = new ArrayList<>(players.values());
        ranked.sort(Comparator.comparingInt(Player::coins).reversed().thenComparing(Player::joinedAt));
        return ranked;
    }

    public boolean isHost(String playerId) {
        return playerId != null && playerId.equals(hostId);
    }

    public boolean nameTaken(String username) {
        return players.values().stream().anyMatch(p -> p.username().equalsIgnoreCase(username));
    }

    public void touch(Instant now) {
        lastActivity = now;
    }

    public UUID id() { return id; }
    public String code() { return code; }
    public RoomSettings settings() { return settings; }
    public Instant createdAt() { return createdAt; }
    public String hostId() { return hostId; }
    public GamePhase phase() { return phase; }
    public long phaseSeq() { return phaseSeq; }
    public Instant phaseEndsAt() { return phaseEndsAt; }
    public UUID sessionId() { return sessionId; }
    public int roundNumber() { return roundNumber; }
    public RoundState round() { return round; }
    public Set<String> usedQuestionIds() { return usedQuestionIds; }
    public FinalResults finalResults() { return finalResults; }
    public Instant lastActivity() { return lastActivity; }
    public boolean closed() { return closed; }

    public void setFinalResults(FinalResults finalResults) {
        this.finalResults = finalResults;
    }

    public void close() {
        closed = true;
        phaseSeq++;
    }
}
