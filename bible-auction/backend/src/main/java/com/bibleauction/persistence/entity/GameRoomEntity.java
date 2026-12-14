package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_room")
public class GameRoomEntity {
    @Id
    private UUID id;
    @Column(name = "room_code", nullable = false, length = 6)
    private String roomCode;
    @Column(name = "host_player_id")
    private UUID hostPlayerId;
    @Column(nullable = false)
    private String status;
    @Column(name = "game_mode", nullable = false)
    private String gameMode;
    @Column(name = "total_rounds", nullable = false)
    private int totalRounds;
    @Column(name = "starting_coins", nullable = false)
    private int startingCoins;
    @Column(name = "min_players", nullable = false)
    private int minPlayers;
    @Column(name = "max_players", nullable = false)
    private int maxPlayers;
    @Column(name = "chat_enabled", nullable = false)
    private boolean chatEnabled;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "closed_at")
    private Instant closedAt;

    protected GameRoomEntity() {
    }

    public GameRoomEntity(UUID id, String roomCode, String gameMode, int totalRounds, int startingCoins,
                          int minPlayers, int maxPlayers, boolean chatEnabled, Instant createdAt) {
        this.id = id;
        this.roomCode = roomCode;
        this.gameMode = gameMode;
        this.totalRounds = totalRounds;
        this.startingCoins = startingCoins;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.chatEnabled = chatEnabled;
        this.createdAt = createdAt;
        this.status = "WAITING";
    }

    public UUID getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public String getStatus() { return status; }
    public UUID getHostPlayerId() { return hostPlayerId; }
    public Instant getClosedAt() { return closedAt; }

    public void setStatus(String status) { this.status = status; }
    public void setHostPlayerId(UUID hostPlayerId) { this.hostPlayerId = hostPlayerId; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
}
