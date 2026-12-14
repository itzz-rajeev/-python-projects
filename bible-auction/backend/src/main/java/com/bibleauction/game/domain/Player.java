package com.bibleauction.game.domain;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** A seat in a room. Coins are only ever changed by the engine via the rules service. */
public class Player {
    private final String id;
    private final String username;
    private final String avatar;
    private final UUID userId;
    private final Instant joinedAt;
    private int coins;
    private boolean ready;
    private boolean connected;
    private boolean left;
    private Instant disconnectedAt;
    private final Map<PowerType, Integer> powers = new EnumMap<>(PowerType.class);
    private PlayerStats stats = new PlayerStats();

    public Player(String id, String username, String avatar, UUID userId, Instant joinedAt, int coins) {
        this.id = id;
        this.username = username;
        this.avatar = avatar;
        this.userId = userId;
        this.joinedAt = joinedAt;
        this.coins = coins;
    }

    public void resetForNewGame(int startingCoins, int powersPerType) {
        coins = startingCoins;
        stats = new PlayerStats();
        for (PowerType type : PowerType.values()) {
            powers.put(type, powersPerType);
        }
    }

    public int powersLeft(PowerType type) {
        return powers.getOrDefault(type, 0);
    }

    public void consumePower(PowerType type) {
        int left = powersLeft(type);
        if (left <= 0) {
            throw new IllegalStateException("No " + type + " left");
        }
        powers.put(type, left - 1);
    }

    public Map<PowerType, Integer> powers() {
        return Map.copyOf(powers);
    }

    /** Only {@code GameRules} should call this: it is the single place coin math happens. */
    public void applyDelta(int delta) {
        coins = Math.max(0, coins + delta);
    }

    public String id() { return id; }
    public String username() { return username; }
    public String avatar() { return avatar; }
    public UUID userId() { return userId; }
    public Instant joinedAt() { return joinedAt; }
    public int coins() { return coins; }
    public boolean ready() { return ready; }
    public boolean connected() { return connected; }
    public Instant disconnectedAt() { return disconnectedAt; }
    public PlayerStats stats() { return stats; }
    public boolean left() { return left; }

    /** A player still taking part: seated and not departed. Disconnected players stay active (they may reconnect). */
    public boolean active() { return !left; }

    public void markLeft(Instant at) {
        left = true;
        markDisconnected(at);
    }

    public void setReady(boolean ready) {
        this.ready = ready;
    }

    public void markConnected() {
        connected = true;
        disconnectedAt = null;
    }

    public void markDisconnected(Instant at) {
        connected = false;
        disconnectedAt = at;
    }
}
