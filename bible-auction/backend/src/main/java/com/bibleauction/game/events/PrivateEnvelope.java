package com.bibleauction.game.events;

public record PrivateEnvelope(String type, PrivatePlayerState state) {
}
