package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "bid")
public class BidEntity {
    @Id
    private UUID id;
    @Column(name = "round_id", nullable = false)
    private UUID roundId;
    @Column(name = "player_id", nullable = false)
    private UUID playerId;
    @Column(nullable = false)
    private int amount;
    /** PLACED or PASSED. */
    @Column(nullable = false)
    private String status;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    protected BidEntity() {
    }

    public BidEntity(UUID id, UUID roundId, UUID playerId, int amount, String status, Instant submittedAt) {
        this.id = id;
        this.roundId = roundId;
        this.playerId = playerId;
        this.amount = amount;
        this.status = status;
        this.submittedAt = submittedAt;
    }

    public UUID getRoundId() { return roundId; }
    public UUID getPlayerId() { return playerId; }
    public int getAmount() { return amount; }
    public String getStatus() { return status; }
}
