package com.bibleauction.game.domain;

/**
 * Game modes. Each mode supplies its own player limits and timer rules so the engine
 * never branches on mode names. TEAM is modelled but not yet playable.
 */
public enum GameMode {
    CLASSIC("Classic Auction", 2, 10, null, null, true),
    SPEED("Speed Auction", 2, 10, 15, 10, true),
    TEAM("Team Auction", 4, 12, null, null, false);

    private final String displayName;
    private final int minPlayersAllowed;
    private final int maxPlayersAllowed;
    private final Integer fixedBidSeconds;
    private final Integer fixedAnswerSeconds;
    private final boolean playable;

    GameMode(String displayName, int minPlayersAllowed, int maxPlayersAllowed,
             Integer fixedBidSeconds, Integer fixedAnswerSeconds, boolean playable) {
        this.displayName = displayName;
        this.minPlayersAllowed = minPlayersAllowed;
        this.maxPlayersAllowed = maxPlayersAllowed;
        this.fixedBidSeconds = fixedBidSeconds;
        this.fixedAnswerSeconds = fixedAnswerSeconds;
        this.playable = playable;
    }

    public String displayName() {
        return displayName;
    }

    public int minPlayersAllowed() {
        return minPlayersAllowed;
    }

    public int maxPlayersAllowed() {
        return maxPlayersAllowed;
    }

    public boolean playable() {
        return playable;
    }

    public int bidSeconds(int requested) {
        return fixedBidSeconds != null ? fixedBidSeconds : requested;
    }

    public int answerSeconds(int requested) {
        return fixedAnswerSeconds != null ? fixedAnswerSeconds : requested;
    }
}
