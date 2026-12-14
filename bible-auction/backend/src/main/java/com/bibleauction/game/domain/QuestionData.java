package com.bibleauction.game.domain;

import java.util.List;

/** Immutable question as used by the engine. The answer fields never leave the server before resolution. */
public record QuestionData(
        String id,
        String category,
        String difficulty,
        String text,
        String answer,
        List<String> acceptedAnswers,
        String explanation,
        String reference,
        String hint) {

    public boolean hasHint() {
        return hint != null && !hint.isBlank();
    }
}
