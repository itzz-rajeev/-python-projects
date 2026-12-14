package com.bibleauction.game.domain;

public enum PowerType {
    /** Doubles the bonus on a correct answer this round. Activated while bidding. */
    DOUBLE_DOWN,
    /** Halves the loss on a wrong answer this round. Activated while bidding. */
    SHIELD,
    /** Privately reveals the question's hint. */
    HINT,
    /** Pay a fee to jump in front of the current answerer. */
    STEAL
}
