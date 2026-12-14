package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_round")
public class GameRoundEntity {
    @Id
    private UUID id;
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;
    @Column(name = "question_id", nullable = false)
    private String questionId;
    @Column(name = "round_number", nullable = false)
    private int roundNumber;
    @Column(nullable = false)
    private String status;
    @Column(name = "winner_player_id")
    private UUID winnerPlayerId;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;
    @Column(name = "completed_at")
    private Instant completedAt;

    protected GameRoundEntity() {
    }

    public GameRoundEntity(UUID id, UUID sessionId, String questionId, int roundNumber, Instant startedAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.questionId = questionId;
        this.roundNumber = roundNumber;
        this.startedAt = startedAt;
        this.status = "IN_PROGRESS";
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public String getQuestionId() { return questionId; }
    public int getRoundNumber() { return roundNumber; }
    public String getStatus() { return status; }
    public UUID getWinnerPlayerId() { return winnerPlayerId; }

    public void complete(UUID winner, Instant at) {
        this.status = "COMPLETED";
        this.winnerPlayerId = winner;
        this.completedAt = at;
    }
}
