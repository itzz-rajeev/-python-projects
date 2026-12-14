package com.bibleauction.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.events.GameStateMapper;
import com.bibleauction.support.GameFixture;

/** The mapper is where secrecy is enforced, so test it directly. */
class GameStateMapperTest {
    private final GameStateMapper mapper = new GameStateMapper();

    @Test
    void sealedBidsAndAnswerAreHiddenDuringBidding() {
        GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
        f.startAndOpenBidding();
        f.bid("Ana", 300);
        var state = mapper.toPublic(f.room, 1, 0);
        assertThat(state.round().bids()).isEmpty();
        assertThat(state.round().submittedPlayerIds()).containsExactly(f.id("Ana"));
        assertThat(state.round().resolution()).isNull();
        assertThat(state.round().question().text()).isEqualTo("Who defeated Goliath?");
    }

    @Test
    void privateStateShowsOnlyYourOwnBid() {
        GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
        f.startAndOpenBidding();
        f.bid("Ana", 300);
        assertThat(mapper.toPrivate(f.room, f.player("Ana"), 1).myBid()).isEqualTo(300);
        assertThat(mapper.toPrivate(f.room, f.player("Ben"), 1).myBid()).isNull();
    }

    @Test
    void bidsAreRevealedTogetherAfterBiddingCloses() {
        GameFixture f = new GameFixture(3, "Ana", "Ben");
        f.startAndOpenBidding();
        f.bid("Ana", 300);
        f.bid("Ben", 100);
        var state = mapper.toPublic(f.room, 1, 0);
        assertThat(state.round().bids()).hasSize(2);
        assertThat(state.round().answerOrder()).containsExactly(f.id("Ana"), f.id("Ben"));
        assertThat(state.round().resolution()).isNull();
    }

    @Test
    void answerIsRevealedOnlyOnceTheRoundIsResolved() {
        GameFixture f = new GameFixture(3, "Ana", "Ben");
        f.startAndOpenBidding();
        f.bid("Ana", 300);
        f.pass("Ben");
        f.toAnswering();
        assertThat(mapper.toPublic(f.room, 1, 0).round().resolution()).isNull();
        f.answer("Ana", "Saul");
        var resolution = mapper.toPublic(f.room, 2, 0).round().resolution();
        assertThat(resolution.correctAnswer()).isEqualTo("David");
        assertThat(resolution.coinChanges()).containsEntry(f.id("Ana"), -300);
    }

    @Test
    void hintGoesOnlyToThePlayerWhoUsedIt() {
        GameFixture f = new GameFixture(3, "Ana", "Ben");
        f.startAndOpenBidding();
        f.engine.usePower(f.room, f.id("Ana"), PowerType.HINT);
        assertThat(mapper.toPrivate(f.room, f.player("Ana"), 1).hint()).isEqualTo("Son of Jesse");
        assertThat(mapper.toPrivate(f.room, f.player("Ben"), 1).hint()).isNull();
        assertThat(mapper.toPublic(f.room, 1, 0).round().powersUsed()).extracting("power").containsExactly("HINT");
    }

    @Test
    void tieBreakRaisesStayHiddenUntilTheAuctionCloses() {
        GameFixture f = new GameFixture(3, "Ana", "Ben", "Cy");
        f.startAndOpenBidding();
        f.bid("Ana", 300);
        f.bid("Ben", 300);
        f.bid("Cy", 50);
        f.bid("Ana", 700);
        var state = mapper.toPublic(f.room, 1, 0);
        assertThat(state.round().tiedAmount()).isEqualTo(300);
        assertThat(state.round().bids()).allSatisfy(b -> assertThat(b.tieBreakAmount()).isNull());
        assertThat(state.round().tieBreakSubmittedIds()).containsExactly(f.id("Ana"));
    }
}
