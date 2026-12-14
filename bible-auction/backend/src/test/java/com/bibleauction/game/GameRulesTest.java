package com.bibleauction.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.AnswerAttempt;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.engine.GameRules;

class GameRulesTest {
    private final GameRules rules = new GameRules();

    private Player player(int coins) {
        return new Player("p1", "Ana", "lion", null, Instant.EPOCH, coins);
    }

    @ParameterizedTest(name = "bid {0}: correct {1}, double down {2}")
    @CsvSource({"200,100,200", "10,5,10", "1000,500,1000", "333,166,332"})
    void correctBonusIsHalfTheStakeOrDoubleWithDoubleDown(int stake, int bonus, int doubled) {
        assertThat(rules.correctBonus(stake, false)).isEqualTo(bonus);
        assertThat(rules.correctBonus(stake, true)).isEqualTo(doubled);
    }

    @ParameterizedTest(name = "bid {0}: loss {1}, with shield {2}")
    @CsvSource({"200,200,100", "301,301,151", "10,10,5"})
    void wrongAnswerLosesStakeOrHalfWithShield(int stake, int loss, int shielded) {
        assertThat(rules.wrongLoss(stake, false)).isEqualTo(loss);
        assertThat(rules.wrongLoss(stake, true)).isEqualTo(shielded);
    }

    @Test
    void settleBidAppliesDeltaToBalance() {
        Player p = player(1000);
        AnswerAttempt win = rules.settleBid(p, 200, "David", true, false, false, false);
        assertThat(win.coinDelta()).isEqualTo(100);
        assertThat(p.coins()).isEqualTo(1100);
        AnswerAttempt loss = rules.settleBid(p, 500, "Saul", false, false, false, false);
        assertThat(loss.coinDelta()).isEqualTo(-500);
        assertThat(p.coins()).isEqualTo(600);
    }

    @Test
    void stealPaysHalfTheDisplacedBidWithAFloor() {
        assertThat(rules.stealBonus(400)).isEqualTo(200);
        assertThat(rules.stealBonus(20)).isEqualTo(GameRules.MIN_STEAL_BONUS);
        Player p = player(500);
        assertThat(rules.settleSteal(p, 400, "x", false, false).coinDelta()).isEqualTo(-GameRules.STEAL_FEE);
        assertThat(p.coins()).isEqualTo(400);
    }

    @Test
    void bidValidationUsesTheServerBalance() {
        Player p = player(150);
        assertThat(rules.validateBid(p, 150)).isEqualTo(150);
        assertThatThrownBy(() -> rules.validateBid(p, 151)).isInstanceOf(GameException.class).hasMessageContaining("150");
        assertThatThrownBy(() -> rules.validateBid(p, 9)).isInstanceOf(GameException.class);
        assertThatThrownBy(() -> rules.validateBid(p, null)).isInstanceOf(GameException.class);
    }

    @Test
    void balancesNeverGoNegative() {
        Player p = player(50);
        p.applyDelta(-80);
        assertThat(p.coins()).isZero();
    }
}
