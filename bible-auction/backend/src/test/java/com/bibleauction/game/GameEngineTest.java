package com.bibleauction.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.events.GameEventType;
import com.bibleauction.support.GameFixture;

class GameEngineTest {

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOf(GameException.class)
                .satisfies(e -> assertThat(((GameException) e).getCode()).isEqualTo(code));
    }

    @Nested
    class StartingAGame {
        @Test
        void hostStartsWhenEveryoneIsReady() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.player("Ben").setReady(true);
            f.engine.startGame(f.room, f.id("Ana"));
            assertThat(f.room.phase()).isEqualTo(GamePhase.QUESTION_REVEAL);
            assertThat(f.room.roundNumber()).isEqualTo(1);
            assertThat(f.notifier.types()).containsSubsequence(GameEventType.GAME_STARTED, GameEventType.QUESTION_REVEALED);
        }

        @Test
        void onlyTheHostCanStart() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.player("Ben").setReady(true);
            assertCode(() -> f.engine.startGame(f.room, f.id("Ben")), "HOST_ONLY");
        }

        @Test
        void playersMustBeReady() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            assertCode(() -> f.engine.startGame(f.room, f.id("Ana")), "PLAYERS_NOT_READY");
        }

        @Test
        void minimumConnectedPlayersRequired() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.player("Ben").setReady(true);
            f.player("Ben").markDisconnected(Instant.now());
            assertCode(() -> f.engine.startGame(f.room, f.id("Ana")), "NOT_ENOUGH_PLAYERS");
        }

        @Test
        void strangersCannotAct() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            assertCode(() -> f.engine.startGame(f.room, "not-a-player"), "NOT_A_MEMBER");
        }

        @Test
        void cannotStartTwice() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            assertCode(() -> f.engine.startGame(f.room, f.id("Ana")), "WRONG_PHASE");
        }
    }

    @Nested
    class Bidding {
        @Test
        void rejectsBidsBelowMinimum() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            assertCode(() -> f.bid("Ana", 5), "BID_TOO_LOW");
        }

        @Test
        void rejectsBidsAboveBalance() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            assertCode(() -> f.bid("Ana", 1001), "BID_TOO_HIGH");
        }

        @Test
        void rejectsDuplicateBids() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            assertCode(() -> f.bid("Ana", 200), "DUPLICATE_BID");
            assertThat(f.room.round().bids().get(f.id("Ana")).amount()).isEqualTo(100);
        }

        @Test
        void rejectsBidsOutsideBiddingPhase() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.player("Ben").setReady(true);
            f.engine.startGame(f.room, f.id("Ana"));
            assertCode(() -> f.bid("Ana", 100), "WRONG_PHASE");
        }

        @Test
        void bidSubmittedEventNeverCarriesTheAmount() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 300);
            var event = f.notifier.events.stream().filter(e -> e.type() == GameEventType.BID_SUBMITTED).findFirst().orElseThrow();
            assertThat(event.payload()).containsOnlyKeys("playerId");
        }

        @Test
        void closesEarlyWhenEveryoneHasBid() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            assertThat(f.room.phase()).isEqualTo(GamePhase.BIDDING);
            f.bid("Ben", 200);
            assertThat(f.room.phase()).isEqualTo(GamePhase.AUCTION_REVEAL);
        }

        @Test
        void timerClosesBiddingAndMissingBidsBecomePasses() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            f.scheduler.fireLatest();
            assertThat(f.room.phase()).isEqualTo(GamePhase.AUCTION_REVEAL);
            assertThat(f.room.round().bids().get(f.id("Ben")).isPass()).isTrue();
            assertThat(f.room.round().auctionOrder()).containsExactly(f.id("Ana"));
        }

        @Test
        void highestBidderAnswersFirstThenNextHighest() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            f.bid("Ben", 400);
            f.bid("Cy", 250);
            assertThat(f.room.round().auctionOrder()).containsExactly(f.id("Ben"), f.id("Cy"), f.id("Ana"));
            f.toAnswering();
            assertThat(f.room.round().currentAnswererId()).isEqualTo(f.id("Ben"));
        }

        @Test
        void everyonePassingEndsTheRoundWithNoWinner() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.pass("Ana");
            f.pass("Ben");
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
            assertThat(f.room.round().winnerId()).isNull();
            assertThat(f.coins("Ana")).isEqualTo(1000);
        }

        @Test
        void staleTimerDoesNotResolveAPhaseTwice() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            f.bid("Ben", 200); // closes early; the bidding timer is still queued
            long seq = f.room.phaseSeq();
            f.scheduler.fireAll(); // stale bidding timer + auction reveal timer
            assertThat(f.room.phase()).isEqualTo(GamePhase.ANSWERING);
            assertThat(f.room.phaseSeq()).isEqualTo(seq + 1);
            assertThat(f.notifier.count(GameEventType.AUCTION_RESULTS)).isEqualTo(1);
        }
    }

    @Nested
    class TieBreak {
        @Test
        void tiedTopBidsTriggerSuddenDeath() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 300);
            f.bid("Ben", 300);
            f.bid("Cy", 100);
            assertThat(f.room.phase()).isEqualTo(GamePhase.TIE_BREAK);
            assertThat(f.room.round().tiedPlayerIds()).containsExactlyInAnyOrder(f.id("Ana"), f.id("Ben"));
        }

        @Test
        void higherRaiseWins() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 300);
            f.bid("Ben", 300);
            f.bid("Ben", 450);
            f.pass("Ana");
            assertThat(f.room.phase()).isEqualTo(GamePhase.AUCTION_REVEAL);
            assertThat(f.room.round().auctionOrder()).containsExactly(f.id("Ben"), f.id("Ana"));
            assertThat(f.room.round().effectiveBid(f.id("Ben"))).isEqualTo(450);
        }

        @Test
        void equalRaisesGoToWhoeverRaisedFirst() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 300);
            f.bid("Ben", 300);
            f.bid("Ben", 500);
            f.bid("Ana", 500);
            assertThat(f.room.round().auctionOrder()).containsExactly(f.id("Ben"), f.id("Ana"));
        }

        @Test
        void ifNobodyRaisesTheEarlierSealedBidWins() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ben", 300);
            f.bid("Ana", 300);
            f.scheduler.fireLatest(); // sudden-death timer expires
            assertThat(f.room.round().auctionOrder()).containsExactly(f.id("Ben"), f.id("Ana"));
        }

        @Test
        void raiseMustMatchTheTiedAmountAndOnlyTiedPlayersMayBid() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 300);
            f.bid("Ben", 300);
            f.bid("Cy", 100);
            assertCode(() -> f.bid("Ana", 200), "BID_TOO_LOW");
            assertCode(() -> f.bid("Cy", 600), "NOT_IN_TIE_BREAK");
        }
    }

    @Nested
    class Answering {
        @Test
        void correctAnswerRefundsBidAndPaysHalfAsBonus() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.bid("Ben", 100);
            f.toAnswering();
            f.answer("Ana", "  king DAVID!! ");
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
            assertThat(f.coins("Ana")).isEqualTo(1100);
            assertThat(f.coins("Ben")).isEqualTo(1000);
            assertThat(f.room.round().winnerId()).isEqualTo(f.id("Ana"));
        }

        @Test
        void wrongAnswerLosesBidAndPassesToNextBidder() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.bid("Ben", 100);
            f.toAnswering();
            f.answer("Ana", "Goliath");
            assertThat(f.coins("Ana")).isEqualTo(800);
            assertThat(f.room.phase()).isEqualTo(GamePhase.ANSWERING);
            assertThat(f.room.round().currentAnswererId()).isEqualTo(f.id("Ben"));
            f.answer("Ben", "David");
            assertThat(f.coins("Ben")).isEqualTo(1050);
        }

        @Test
        void timeoutCountsAsWrong() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.pass("Ben");
            f.toAnswering();
            f.scheduler.fireLatest();
            assertThat(f.coins("Ana")).isEqualTo(800);
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
            assertThat(f.room.round().attempts().get(0).timedOut()).isTrue();
        }

        @Test
        void onlyTheCurrentAnswererMayAnswer() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.bid("Ben", 100);
            f.toAnswering();
            assertCode(() -> f.answer("Ben", "David"), "NOT_YOUR_TURN");
        }

        @Test
        void noPlayerAnswersTwiceAndEveryoneFailingRevealsTheAnswer() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.bid("Ben", 100);
            f.toAnswering();
            f.answer("Ana", "Saul");
            f.answer("Ben", "Samson");
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
            assertThat(f.room.round().winnerId()).isNull();
            assertThat(f.room.round().attempts()).hasSize(2);
            assertCode(() -> f.answer("Ana", "David"), "WRONG_PHASE");
            assertThat(f.room.round().coinChanges()).containsEntry(f.id("Ana"), -200).containsEntry(f.id("Ben"), -100);
        }

        @Test
        void playersWhoPassedNeverGetToAnswer() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.pass("Ben");
            f.toAnswering();
            f.answer("Ana", "Saul");
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
        }

        @Test
        void emptyAnswersAreRejected() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.pass("Ben");
            f.toAnswering();
            assertCode(() -> f.answer("Ana", "   "), "EMPTY_ANSWER");
        }
    }

    @Nested
    class Powers {
        @Test
        void doubleDownDoublesTheBonus() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.engine.usePower(f.room, f.id("Ana"), PowerType.DOUBLE_DOWN);
            f.pass("Ben");
            f.pass("Cy");
            f.toAnswering();
            f.answer("Ana", "David");
            assertThat(f.coins("Ana")).isEqualTo(1200);
            assertThat(f.player("Ana").powersLeft(PowerType.DOUBLE_DOWN)).isZero();
        }

        @Test
        void shieldHalvesTheLoss() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 301);
            f.engine.usePower(f.room, f.id("Ana"), PowerType.SHIELD);
            f.pass("Ben");
            f.pass("Cy");
            f.toAnswering();
            f.answer("Ana", "Moses");
            assertThat(f.coins("Ana")).isEqualTo(1000 - 151);
        }

        @Test
        void stakePowersNeedABidAndCannotBeCombined() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            assertCode(() -> f.engine.usePower(f.room, f.id("Ana"), PowerType.SHIELD), "POWER_NEEDS_BID");
            f.bid("Ana", 100);
            f.engine.usePower(f.room, f.id("Ana"), PowerType.SHIELD);
            assertCode(() -> f.engine.usePower(f.room, f.id("Ana"), PowerType.DOUBLE_DOWN), "POWER_CONFLICT");
        }

        @Test
        void eachPowerCanOnlyBeUsedOncePerGame() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.engine.usePower(f.room, f.id("Ana"), PowerType.HINT);
            assertCode(() -> f.engine.usePower(f.room, f.id("Ana"), PowerType.HINT), "POWER_EXHAUSTED");
        }

        @Test
        void hintIsRecordedForThePlayer() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.engine.usePower(f.room, f.id("Ana"), PowerType.HINT);
            assertThat(f.room.round().hasUsedPower(f.id("Ana"), PowerType.HINT)).isTrue();
            assertThat(f.room.round().hasUsedPower(f.id("Ben"), PowerType.HINT)).isFalse();
        }

        @Test
        void correctStealPaysBonusAndEndsTheRound() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 400);
            f.pass("Ben");
            f.toAnswering();
            f.engine.usePower(f.room, f.id("Ben"), PowerType.STEAL);
            assertThat(f.room.round().currentAnswererId()).isEqualTo(f.id("Ben"));
            assertThat(f.room.round().currentIsSteal()).isTrue();
            f.answer("Ben", "David");
            assertThat(f.coins("Ben")).isEqualTo(1200); // half of Ana's 400 bid
            assertThat(f.coins("Ana")).isEqualTo(1000); // Ana never answered, loses nothing
            assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
        }

        @Test
        void wrongStealLosesFeeAndTheDisplacedPlayerContinues() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 400);
            f.pass("Ben");
            f.toAnswering();
            f.engine.usePower(f.room, f.id("Ben"), PowerType.STEAL);
            f.answer("Ben", "Goliath");
            assertThat(f.coins("Ben")).isEqualTo(900);
            assertThat(f.room.round().currentAnswererId()).isEqualTo(f.id("Ana"));
            assertThat(f.room.round().currentIsSteal()).isFalse();
            f.answer("Ana", "David");
            assertThat(f.coins("Ana")).isEqualTo(1200);
        }

        @Test
        void stealRules() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            assertCode(() -> f.engine.usePower(f.room, f.id("Ben"), PowerType.STEAL), "POWER_NOT_ALLOWED");
            f.bid("Ana", 400);
            f.pass("Ben");
            f.pass("Cy");
            f.toAnswering();
            assertCode(() -> f.engine.usePower(f.room, f.id("Ana"), PowerType.STEAL), "CANNOT_STEAL_SELF");
            f.engine.usePower(f.room, f.id("Ben"), PowerType.STEAL);
            assertCode(() -> f.engine.usePower(f.room, f.id("Cy"), PowerType.STEAL), "STEAL_TAKEN");
        }
    }

    @Nested
    class RoundsAndCompletion {
        @Test
        void hostAdvancesRoundsAndGameFinishesWithStandings() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            for (int round = 1; round <= 3; round++) {
                assertThat(f.room.roundNumber()).isEqualTo(round);
                f.bid("Ana", 100);
                f.pass("Ben");
                f.toAnswering();
                f.answer("Ana", "David");
                assertThat(f.room.phase()).isEqualTo(GamePhase.ROUND_RESULT);
                assertCode(() -> f.engine.nextRound(f.room, f.id("Ben")), "HOST_ONLY");
                f.engine.nextRound(f.room, f.id("Ana"));
                if (round < 3) {
                    f.openBidding();
                }
            }
            assertThat(f.room.phase()).isEqualTo(GamePhase.GAME_FINISHED);
            var standings = f.room.finalResults().standings();
            assertThat(standings.get(0).username()).isEqualTo("Ana");
            assertThat(standings.get(0).coins()).isEqualTo(1150);
            assertThat(f.room.finalResults().awards()).extracting("key").contains("CHAMPION", "ACCURATE", "CONSERVATIVE");
            assertThat(f.notifier.types()).contains(GameEventType.GAME_COMPLETED);
        }

        @Test
        void resultTimerAutoAdvances() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.pass("Ana");
            f.pass("Ben");
            f.scheduler.fireLatest();
            assertThat(f.room.phase()).isEqualTo(GamePhase.QUESTION_REVEAL);
            assertThat(f.room.roundNumber()).isEqualTo(2);
        }

        @Test
        void questionsAreNotRepeatedWithinAGame() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.pass("Ana");
            f.pass("Ben");
            String first = f.room.round().question().id();
            f.scheduler.fireLatest();
            assertThat(f.room.usedQuestionIds()).contains(first);
            assertThat(f.room.round().question().id()).isNotEqualTo(first);
        }

        @Test
        void playAgainResetsCoinsAndReturnsToLobby() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            for (int round = 1; round <= 3; round++) {
                f.bid("Ana", 100);
                f.pass("Ben");
                f.toAnswering();
                f.answer("Ana", "Saul");
                f.engine.nextRound(f.room, f.id("Ana"));
                if (round < 3) {
                    f.openBidding();
                }
            }
            assertThat(f.coins("Ana")).isEqualTo(700);
            assertCode(() -> f.engine.playAgain(f.room, f.id("Ben")), "HOST_ONLY");
            f.engine.playAgain(f.room, f.id("Ana"));
            assertThat(f.room.phase()).isEqualTo(GamePhase.WAITING);
            assertThat(f.coins("Ana")).isEqualTo(1000);
            assertThat(f.player("Ben").ready()).isFalse();
            f.startAndOpenBidding();
            assertThat(f.room.roundNumber()).isEqualTo(1);
        }

        @Test
        void disconnectedPlayersAreNotWaitedOnDuringBidding() {
            GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
            f.startAndOpenBidding();
            f.bid("Ana", 100);
            f.bid("Ben", 100);
            f.player("Cy").markDisconnected(Instant.now());
            f.engine.onPlayerUnavailable(f.room, f.player("Cy"));
            assertThat(f.room.phase()).isEqualTo(GamePhase.TIE_BREAK);
        }

        @Test
        void playerWhoLeavesWhileAnsweringForfeitsTheirTurn() {
            GameFixture f = new GameFixture(3, "Ana", "Ben");
            f.startAndOpenBidding();
            f.bid("Ana", 200);
            f.bid("Ben", 100);
            f.toAnswering();
            f.player("Ana").markLeft(Instant.now());
            f.engine.onPlayerUnavailable(f.room, f.player("Ana"));
            assertThat(f.room.round().currentAnswererId()).isEqualTo(f.id("Ben"));
            assertCode(() -> f.bid("Ana", 100), "NOT_A_MEMBER");
        }
    }
}
