package com.bibleauction.game.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Room lifecycle. {@link #canTransitionTo} is the single source of legal transitions. */
public enum GamePhase {
    WAITING,
    QUESTION_REVEAL,
    BIDDING,
    TIE_BREAK,
    AUCTION_REVEAL,
    ANSWERING,
    ROUND_RESULT,
    GAME_FINISHED;

    private static final Map<GamePhase, Set<GamePhase>> ALLOWED = Map.of(
            WAITING, EnumSet.of(QUESTION_REVEAL),
            QUESTION_REVEAL, EnumSet.of(BIDDING),
            BIDDING, EnumSet.of(TIE_BREAK, AUCTION_REVEAL, ROUND_RESULT),
            TIE_BREAK, EnumSet.of(AUCTION_REVEAL),
            AUCTION_REVEAL, EnumSet.of(ANSWERING, ROUND_RESULT),
            ANSWERING, EnumSet.of(ANSWERING, ROUND_RESULT),
            ROUND_RESULT, EnumSet.of(QUESTION_REVEAL, GAME_FINISHED),
            GAME_FINISHED, EnumSet.of(WAITING));

    public boolean canTransitionTo(GamePhase next) {
        return ALLOWED.get(this).contains(next);
    }

    public boolean inGame() {
        return this != WAITING && this != GAME_FINISHED;
    }
}
