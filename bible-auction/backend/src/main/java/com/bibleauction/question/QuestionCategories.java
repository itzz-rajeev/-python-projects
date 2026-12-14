package com.bibleauction.question;

import java.util.List;

public final class QuestionCategories {
    public static final List<String> CATEGORIES = List.of(
            "Bible Characters", "Miracles", "Old Testament", "New Testament", "Jesus' Life and Teachings",
            "Bible Locations", "Women in the Bible", "Kings and Prophets", "Bible Events", "Difficult Bible Questions");
    public static final List<String> DIFFICULTIES = List.of("EASY", "MEDIUM", "HARD", "EXPERT");

    private QuestionCategories() {
    }
}
