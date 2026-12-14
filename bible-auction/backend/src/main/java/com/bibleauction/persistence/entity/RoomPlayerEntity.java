package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "room_player")
public class RoomPlayerEntity {
    @Id
    private UUID id;
    @Column(name = "room_id", nullable = false)
    private UUID roomId;
    @Column(name = "user_id")
    private UUID userId;
    @Column(nullable = false)
    private String username;
    @Column(nullable = false)
    private String avatar;
    @Column(nullable = false)
    private int coins;
    @Column(name = "is_ready", nullable = false)
    private boolean ready;
    @Column(name = "is_connected", nullable = false)
    private boolean connected;
    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;
    @Column(name = "left_at")
    private Instant leftAt;

    protected RoomPlayerEntity() {
    }

    public RoomPlayerEntity(UUID id, UUID roomId, UUID userId, String username, String avatar, int coins,
                            Instant joinedAt) {
        this.id = id;
        this.roomId = roomId;
        this.userId = userId;
        this.username = username;
        this.avatar = avatar;
        this.coins = coins;
        this.joinedAt = joinedAt;
        this.connected = false;
    }

    public UUID getId() { return id; }
    public UUID getRoomId() { return roomId; }
    public String getUsername() { return username; }
    public int getCoins() { return coins; }
    public Instant getLeftAt() { return leftAt; }

    public void setCoins(int coins) { this.coins = coins; }
    public void setLeftAt(Instant leftAt) { this.leftAt = leftAt; }
}
