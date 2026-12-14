package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_message")
public class ChatMessageEntity {
    @Id
    private UUID id;
    @Column(name = "room_id", nullable = false)
    private UUID roomId;
    @Column(name = "player_id", nullable = false)
    private UUID playerId;
    @Column(nullable = false)
    private String message;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ChatMessageEntity() {
    }

    public ChatMessageEntity(UUID id, UUID roomId, UUID playerId, String message, Instant createdAt) {
        this.id = id;
        this.roomId = roomId;
        this.playerId = playerId;
        this.message = message;
        this.createdAt = createdAt;
    }

    public String getMessage() { return message; }
}
