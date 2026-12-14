package com.bibleauction.game.domain;

/** A sealed bid. amount == 0 means PASS. sequence orders submissions for tie-breaking. */
public record Bid(String playerId, int amount, long sequence) {

    public boolean isPass() {
        return amount == 0;
    }
}
