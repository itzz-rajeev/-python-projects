package com.bibleauction.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.RoomSettings;

class GamePhaseTest {

    @Test
    void legalTransitionsFollowTheLifecycle() {
        assertThat(GamePhase.WAITING.canTransitionTo(GamePhase.QUESTION_REVEAL)).isTrue();
        assertThat(GamePhase.BIDDING.canTransitionTo(GamePhase.TIE_BREAK)).isTrue();
        assertThat(GamePhase.ANSWERING.canTransitionTo(GamePhase.ANSWERING)).isTrue();
        assertThat(GamePhase.ROUND_RESULT.canTransitionTo(GamePhase.GAME_FINISHED)).isTrue();
        assertThat(GamePhase.GAME_FINISHED.canTransitionTo(GamePhase.WAITING)).isTrue();
    }

    @Test
    void illegalTransitionsAreRejected() {
        assertThat(GamePhase.WAITING.canTransitionTo(GamePhase.ANSWERING)).isFalse();
        assertThat(GamePhase.BIDDING.canTransitionTo(GamePhase.ANSWERING)).isFalse();
        assertThat(GamePhase.GAME_FINISHED.canTransitionTo(GamePhase.BIDDING)).isFalse();
        GameRoom room = new GameRoom("ABC234", RoomSettings.defaults(), Instant.EPOCH);
        assertThatThrownBy(() -> room.transitionTo(GamePhase.ANSWERING, null)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void everyTransitionBumpsThePhaseSequence() {
        GameRoom room = new GameRoom("ABC234", RoomSettings.defaults(), Instant.EPOCH);
        long before = room.phaseSeq();
        room.transitionTo(GamePhase.QUESTION_REVEAL, null);
        assertThat(room.phaseSeq()).isEqualTo(before + 1);
    }
}
