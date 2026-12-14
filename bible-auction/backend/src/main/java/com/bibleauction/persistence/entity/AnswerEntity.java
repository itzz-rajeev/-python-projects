package com.bibleauction.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "answer")
public class AnswerEntity {
    @Id
    private UUID id;
    @Column(name = "round_id", nullable = false)
    private UUID roundId;
    @Column(name = "player_id", nullable = false)
    private UUID playerId;
    @Column(name = "submitted_answer")
    private String submittedAnswer;
    @Column(name = "is_correct", nullable = false)
    private boolean correct;
    @Column(name = "coin_delta", nullable = false)
    private int coinDelta;
    @Column(name = "via_steal", nullable = false)
    private boolean viaSteal;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    protected AnswerEntity() {
    }

    public AnswerEntity(UUID id, UUID roundId, UUID playerId, String submittedAnswer, boolean correct,
                        int coinDelta, boolean viaSteal, Instant submittedAt) {
        this.id = id;
        this.roundId = roundId;
        this.playerId = playerId;
        this.submittedAnswer = submittedAnswer;
        this.correct = correct;
        this.coinDelta = coinDelta;
        this.viaSteal = viaSteal;
        this.submittedAt = submittedAt;
    }

    public UUID getPlayerId() { return playerId; }
    public boolean isCorrect() { return correct; }
    public int getCoinDelta() { return coinDelta; }
}
