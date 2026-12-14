package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "power_usage")
public class PowerUsageEntity {
    @Id
    private UUID id;
    @Column(name = "round_id", nullable = false)
    private UUID roundId;
    @Column(name = "player_id", nullable = false)
    private UUID playerId;
    @Column(name = "power_type", nullable = false)
    private String powerType;
    @Column(name = "used_at", nullable = false)
    private Instant usedAt;

    protected PowerUsageEntity() {
    }

    public PowerUsageEntity(UUID id, UUID roundId, UUID playerId, String powerType, Instant usedAt) {
        this.id = id;
        this.roundId = roundId;
        this.playerId = playerId;
        this.powerType = powerType;
        this.usedAt = usedAt;
    }

    public String getPowerType() { return powerType; }
}
