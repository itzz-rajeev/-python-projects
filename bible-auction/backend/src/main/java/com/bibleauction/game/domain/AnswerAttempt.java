package com.bibleauction.game.domain;

/** One player's attempt at the round's question, with the coin change the rules service decided. */
public record AnswerAttempt(String playerId, String answer, boolean correct, boolean timedOut,
                            boolean viaSteal, int stake, int coinDelta) {
}
