package com.bibleauction.game.domain;

import com.bibleauction.common.GameException;

/** Host-chosen configuration for a room. Validated once, then immutable. */
public record RoomSettings(
        GameMode mode,
        int totalRounds,
        int startingCoins,
        int minPlayers,
        int maxPlayers,
        boolean chatEnabled,
        int bidSeconds,
        int answerSeconds) {

    public static final int DEFAULT_ROUNDS = 10;
    public static final int DEFAULT_STARTING_COINS = 1000;
    public static final int DEFAULT_BID_SECONDS = 20;
    public static final int DEFAULT_ANSWER_SECONDS = 15;

    public static RoomSettings defaults() {
        return new RoomSettings(GameMode.CLASSIC, DEFAULT_ROUNDS, DEFAULT_STARTING_COINS, 2, 10, true,
                DEFAULT_BID_SECONDS, DEFAULT_ANSWER_SECONDS);
    }

    public RoomSettings validated() {
        if (mode == null) {
            throw GameException.badRequest("INVALID_SETTINGS", "Game mode is required");
        }
        if (!mode.playable()) {
            throw GameException.badRequest("MODE_UNAVAILABLE", mode.displayName() + " is coming soon");
        }
        require(totalRounds >= 3 && totalRounds <= 20, "Rounds must be between 3 and 20");
        require(startingCoins >= 100 && startingCoins <= 10_000, "Starting coins must be between 100 and 10,000");
        require(minPlayers >= mode.minPlayersAllowed(), "Minimum players for this mode is " + mode.minPlayersAllowed());
        require(maxPlayers <= mode.maxPlayersAllowed(), "Maximum players for this mode is " + mode.maxPlayersAllowed());
        require(minPlayers <= maxPlayers, "Minimum players cannot exceed maximum players");
        require(bidSeconds >= 10 && bidSeconds <= 60, "Bidding timer must be between 10 and 60 seconds");
        require(answerSeconds >= 8 && answerSeconds <= 45, "Answer timer must be between 8 and 45 seconds");
        return new RoomSettings(mode, totalRounds, startingCoins, minPlayers, maxPlayers, chatEnabled,
                mode.bidSeconds(bidSeconds), mode.answerSeconds(answerSeconds));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw GameException.badRequest("INVALID_SETTINGS", message);
        }
    }
}
