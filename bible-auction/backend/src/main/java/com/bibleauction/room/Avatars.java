package com.bibleauction.room;

import java.util.List;

/** Avatar ids the client can pick. The frontend maps each id to artwork. */
public final class Avatars {
    public static final List<String> ALL = List.of(
            "lion", "lamb", "dove", "fish", "crown", "scroll", "harp", "ark",
            "star", "olive", "shepherd", "flame", "whale", "sling", "bread", "trumpet");

    private Avatars() {
    }

    public static boolean isValid(String avatar) {
        return avatar != null && ALL.contains(avatar);
    }
}
