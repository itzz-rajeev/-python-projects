package com.bibleauction.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.bibleauction.game.domain.QuestionData;
import com.bibleauction.game.engine.AnswerMatcher;

class AnswerMatcherTest {
    private final AnswerMatcher matcher = new AnswerMatcher();

    private QuestionData q(String answer, String... alternatives) {
        return new QuestionData("X", "c", "EASY", "q", answer, List.of(alternatives), "e", "r", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"David", "david", "  DAVID  ", "David!", "King David", "the david", "Dávid"})
    void normalisesCaseSpacingPunctuationAndTitles(String input) {
        assertThat(matcher.matches(input, q("David"))).isTrue();
    }

    @Test
    void acceptsAlternativeAnswers() {
        QuestionData q = q("Mount Sinai", "Horeb");
        assertThat(matcher.matches("sinai", q)).isTrue();
        assertThat(matcher.matches("Mt. Horeb", q)).isTrue();
    }

    @Test
    void forgivesSmallTyposOnLongerAnswers() {
        assertThat(matcher.matches("Nebuchadnezer", q("Nebuchadnezzar"))).isTrue();
        assertThat(matcher.matches("Methusela", q("Methuselah"))).isTrue();
    }

    @Test
    void doesNotForgiveTyposOnShortOrNumericAnswers() {
        assertThat(matcher.matches("Paul", q("Saul"))).isFalse();
        assertThat(matcher.matches("Elisha", q("Elijah"))).isFalse();
        assertThat(matcher.matches("431", q("430"))).isFalse();
    }

    @Test
    void doesNotUseSubstringMatching() {
        assertThat(matcher.matches("David and Goliath", q("David"))).isFalse();
        assertThat(matcher.matches("Dav", q("David"))).isFalse();
        assertThat(matcher.matches("Peter Paul and Mary", q("Paul"))).isFalse();
    }

    @Test
    void emptyAnswersNeverMatch() {
        assertThat(matcher.matches("", q("David"))).isFalse();
        assertThat(matcher.matches(null, q("David"))).isFalse();
        assertThat(matcher.matches("!!!", q("David"))).isFalse();
    }

    @Test
    void ignoresSpacesInsideWords() {
        assertThat(matcher.matches("Tent maker", q("Tentmaker"))).isTrue();
    }
}
