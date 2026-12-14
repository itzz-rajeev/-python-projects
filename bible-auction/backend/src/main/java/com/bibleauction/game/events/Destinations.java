package com.bibleauction.game.events;

public final class Destinations {
    public static final String ROOM_TOPIC_PREFIX = "/topic/rooms/";
    public static final String PRIVATE_QUEUE = "/queue/private";
    public static final String SYNC_QUEUE = "/queue/sync";
    public static final String ERROR_QUEUE = "/queue/errors";
    public static final String CHAT_HISTORY_QUEUE = "/queue/chat-history";

    private Destinations() {
    }

    public static String roomTopic(String code) {
        return ROOM_TOPIC_PREFIX + code;
    }

    public static String chatTopic(String code) {
        return ROOM_TOPIC_PREFIX + code + "/chat";
    }
}
