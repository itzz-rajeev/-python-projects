package com.bibleauction.game.domain;

/** Per-game statistics used for end-of-game awards. */
public class PlayerStats {
    int bidsPlaced;
    int passes;
    long totalBid;
    int biggestBid;
    int attempts;
    int correct;
    int coinsWon;
    int coinsLost;

    public void recordBid(int amount) {
        if (amount == 0) {
            passes++;
            return;
        }
        bidsPlaced++;
        totalBid += amount;
        biggestBid = Math.max(biggestBid, amount);
    }

    public void recordAttempt(boolean wasCorrect, int delta) {
        attempts++;
        if (wasCorrect) {
            correct++;
        }
        if (delta > 0) {
            coinsWon += delta;
        } else {
            coinsLost += -delta;
        }
    }

    public void recordFee(int fee) {
        coinsLost += fee;
    }

    public int bidsPlaced() { return bidsPlaced; }
    public int passes() { return passes; }
    public long totalBid() { return totalBid; }
    public int biggestBid() { return biggestBid; }
    public int attempts() { return attempts; }
    public int correct() { return correct; }
    public int coinsWon() { return coinsWon; }
    public int coinsLost() { return coinsLost; }

    public double accuracy() {
        return attempts == 0 ? 0 : (double) correct / attempts;
    }

    public double averageBid() {
        return bidsPlaced == 0 ? 0 : (double) totalBid / bidsPlaced;
    }
}
