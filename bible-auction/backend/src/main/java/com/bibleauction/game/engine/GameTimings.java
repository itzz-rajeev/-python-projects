package com.bibleauction.game.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Durations of the server-controlled phases that are not part of room settings. */
@ConfigurationProperties(prefix = "app.game")
public record GameTimings(
        int questionRevealSeconds,
        int auctionRevealSeconds,
        int tieBreakSeconds,
        int roundResultSeconds,
        int hostGraceSeconds,
        int idleRoomMinutes) {

    public static GameTimings defaults() {
        return new GameTimings(4, 5, 10, 15, 6, 60);
    }
}
