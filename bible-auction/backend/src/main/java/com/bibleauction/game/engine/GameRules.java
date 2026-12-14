package com.bibleauction.game.engine;

import org.springframework.stereotype.Component;

import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.Player;

/**
 * The single authority for coin arithmetic. No other class (and never the client) computes balances.
 *
 * <ul>
 *   <li>Bids are not deducted when placed; the stake is settled only when the bidder answers.</li>
 *   <li>Correct answer: stake is returned and a bonus of 50% of the stake is paid (100% with Double Down).</li>
 *   <li>Wrong answer or timeout: the stake is lost (only half of it with Shield, rounded up).</li>
 *   <li>Steal: the stake is a fixed fee. Correct pays a bonus of half the displaced bidder's bid (at least 50);
 *       wrong loses the fee.</li>
 * </ul>
 */
@Component
public class GameRules {
    public static final int MIN_BID = 10;
    public static final int STEAL_FEE = 100;
    public static final int MIN_STEAL_BONUS = 50;
    public static final int POWERS_PER_TYPE = 1;

    /** Validates a sealed bid against the server-side balance and returns the amount. */
    public int validateBid(Player player, Integer amount) {
        if (amount == null) {
            throw GameException.badRequest("INVALID_BID", "Bid amount is required");
        }
        if (amount < MIN_BID) {
            throw GameException.badRequest("BID_TOO_LOW", "Minimum bid is " + MIN_BID + " coins");
        }
        if (amount > player.coins()) {
            throw GameException.badRequest("BID_TOO_HIGH", "You only have " + player.coins() + " coins");
        }
        return amount;
    }

    public boolean canAffordMinimumBid(Player player) {
        return player.coins() >= MIN_BID;
    }

    public int correctBonus(int stake, boolean doubleDown) {
        int bonus = stake / 2;
        return doubleDown ? bonus * 2 : bonus;
    }

    public int wrongLoss(int stake, boolean shield) {
        return shield ? stake - stake / 2 : stake;
    }

    public int stealBonus(int displacedBid) {
        return Math.max(MIN_STEAL_BONUS, displacedBid / 2);
    }

    /** Settles a bidder's attempt and applies the delta to their balance. */
    public AnswerAttempt settleBid(Player player, int stake, String answer, boolean correct, boolean timedOut,
                                   boolean doubleDown, boolean shield) {
        int delta = correct ? correctBonus(stake, doubleDown) : -wrongLoss(stake, shield);
        player.applyDelta(delta);
        return new AnswerAttempt(player.id(), answer, correct, timedOut, false, stake, delta);
    }

    /** Settles a steal attempt and applies the delta to the stealer's balance. */
    public AnswerAttempt settleSteal(Player stealer, int displacedBid, String answer, boolean correct, boolean timedOut) {
        int delta = correct ? stealBonus(displacedBid) : -STEAL_FEE;
        stealer.applyDelta(delta);
        return new AnswerAttempt(stealer.id(), answer, correct, timedOut, true, STEAL_FEE, delta);
    }
}
