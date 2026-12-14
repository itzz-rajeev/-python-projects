package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_session")
public class GameSessionEntity {
    @Id
    private UUID id;
    @Column(name = "room_id", nullable = false)
    private UUID roomId;
    @Column(name = "game_mode", nullable = false)
    private String gameMode;
    @Column(name = "total_rounds", nullable = false)
    private int totalRounds;
    @Column(name = "current_round", nullable = false)
    private int currentRound;
    @Column(name = "game_state", nullable = false)
    private String gameState;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;
    @Column(name = "finished_at")
    private Instant finishedAt;

    protected GameSessionEntity() {
    }

    public GameSessionEntity(UUID id, UUID roomId, String gameMode, int totalRounds, Instant startedAt) {
        this.id = id;
        this.roomId = roomId;
        this.gameMode = gameMode;
        this.totalRounds = totalRounds;
        this.startedAt = startedAt;
        this.gameState = "QUESTION_REVEAL";
    }

    public UUID getId() { return id; }
    public UUID getRoomId() { return roomId; }
    public int getCurrentRound() { return currentRound; }
    public String getGameState() { return gameState; }
    public Instant getFinishedAt() { return finishedAt; }

    public void setCurrentRound(int currentRound) { this.currentRound = currentRound; }
    public void setGameState(String gameState) { this.gameState = gameState; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
}
