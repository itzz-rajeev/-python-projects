package com.bibleauction.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "leaderboard_entry")
public class LeaderboardEntryEntity {
    @Id
    private UUID id;
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;
    @Column(name = "player_id", nullable = false)
    private UUID playerId;
    @Column(name = "final_coins", nullable = false)
    private int finalCoins;
    @Column(nullable = false)
    private int rank;

    protected LeaderboardEntryEntity() {
    }

    public LeaderboardEntryEntity(UUID id, UUID sessionId, UUID playerId, int finalCoins, int rank) {
        this.id = id;
        this.sessionId = sessionId;
        this.playerId = playerId;
        this.finalCoins = finalCoins;
        this.rank = rank;
    }

    public UUID getPlayerId() { return playerId; }
    public int getFinalCoins() { return finalCoins; }
    public int getRank() { return rank; }
}
