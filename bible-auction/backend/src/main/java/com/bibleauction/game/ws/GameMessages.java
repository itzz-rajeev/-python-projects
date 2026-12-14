package com.bibleauction.game.ws;

/** Inbound STOMP payloads. */
public final class GameMessages {
    private GameMessages() {
    }

    public record ReadyMessage(boolean ready) {
    }

    public record BidMessage(Integer amount, boolean pass) {
    }

    public record AnswerMessage(String answer) {
    }

    public record PowerMessage(String power) {
    }

    public record ChatMessageIn(String message) {
    }

    public record ReactionMessage(String emoji, String targetPlayerId) {
    }
}
