package com.bibleauction.game.engine;

import java.util.Set;

import com.bibleauction.game.domain.QuestionData;

public interface QuestionProvider {
    /** Picks a question not in {@code excludeIds}, suited to how far through the game we are. */
    QuestionData pick(Set<String> excludeIds, int roundNumber, int totalRounds, String previousCategory);
}
