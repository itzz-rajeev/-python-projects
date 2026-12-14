package com.bibleauction.question;

import java.util.List;

/** Shape of an entry in resources/questions/questions.json. */
public record QuestionSeed(
        String id,
        String category,
        String difficulty,
        String question,
        String answer,
        List<String> acceptedAnswers,
        String explanation,
        String reference,
        String hint,
        Boolean active) {
}
