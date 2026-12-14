package com.bibleauction.game.engine;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.bibleauction.game.domain.QuestionData;

/**
 * Decides whether a typed answer is correct.
 *
 * <p>Both sides are normalised (case, accents, punctuation, spacing, leading articles and titles such as
 * "King" or "the"), then compared for equality against the answer and every accepted alternative.
 * A small edit distance is tolerated for longer answers to forgive typos ("Nebuchadnezer").
 * Substring matching is deliberately not used: "Paul" must not match "Saul of Tarsus is not Paul".
 */
@Component
public class AnswerMatcher {
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9 ]");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final List<String> PREFIXES = List.of(
            "the ", "a ", "an ", "king ", "queen ", "prophet ", "prophetess ", "saint ", "st ", "apostle ",
            "mount ", "mt ", "lord ", "book of ", "city of ", "land of ");
    public static final int MAX_ANSWER_LENGTH = 100;

    public boolean matches(String submitted, QuestionData question) {
        String given = normalize(submitted);
        if (given.isEmpty()) {
            return false;
        }
        List<String> candidates = new ArrayList<>();
        candidates.add(question.answer());
        candidates.addAll(question.acceptedAnswers());
        for (String candidate : candidates) {
            String expected = normalize(candidate);
            if (expected.isEmpty()) {
                continue;
            }
            if (given.equals(expected) || given.replace(" ", "").equals(expected.replace(" ", ""))) {
                return true;
            }
            if (withinTypoTolerance(given, expected)) {
                return true;
            }
        }
        return false;
    }

    public String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKD);
        s = DIACRITICS.matcher(s).replaceAll("");
        s = s.toLowerCase(Locale.ROOT).replace("&", " and ").replace("'s ", "s ").replace("-", " ");
        s = NON_ALNUM.matcher(s).replaceAll("");
        s = SPACES.matcher(s).replaceAll(" ").trim();
        boolean stripped = true;
        while (stripped) {
            stripped = false;
            for (String prefix : PREFIXES) {
                if (s.startsWith(prefix) && s.length() > prefix.length()) {
                    s = s.substring(prefix.length());
                    stripped = true;
                }
            }
        }
        return s;
    }

    private boolean withinTypoTolerance(String given, String expected) {
        if (expected.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        int allowed = expected.length() >= 10 ? 2 : expected.length() >= 6 ? 1 : 0;
        if (allowed == 0 || Math.abs(given.length() - expected.length()) > allowed) {
            return false;
        }
        return levenshtein(given, expected) <= allowed;
    }

    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[b.length()];
    }
}
