package com.bibleauction.game.events;

import java.util.Map;

public record GameEventEnvelope(String type, Map<String, Object> payload, PublicGameState state) {
}
