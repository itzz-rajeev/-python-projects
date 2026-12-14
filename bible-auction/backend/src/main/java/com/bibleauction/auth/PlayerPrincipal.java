package com.bibleauction.auth;

import java.security.Principal;

/** The authenticated identity of a WebSocket session: one seat in one room. getName() is the player id. */
public record PlayerPrincipal(String playerId, String roomCode, String username) implements Principal {

    @Override
    public String getName() {
        return playerId;
    }
}
