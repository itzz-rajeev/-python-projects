package com.bibleauction.room;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.RoomSettings;

/** Live rooms, keyed by their six-character code. */
@Component
public class RoomRegistry {
    /** No 0/O or 1/I so codes are easy to read aloud and type. */
    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    static final int CODE_LENGTH = 6;

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public GameRoom create(RoomSettings settings, Instant now) {
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = randomCode();
            GameRoom room = new GameRoom(code, settings, now);
            if (rooms.putIfAbsent(code, room) == null) {
                return room;
            }
        }
        throw new IllegalStateException("Could not allocate a unique room code");
    }

    public Optional<GameRoom> find(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(rooms.get(code.trim().toUpperCase(Locale.ROOT)));
    }

    public GameRoom require(String code) {
        return find(code).filter(r -> !r.closed())
                .orElseThrow(() -> GameException.notFound("ROOM_NOT_FOUND", "No room found with that code"));
    }

    public void remove(GameRoom room) {
        rooms.remove(room.code(), room);
    }

    public Collection<GameRoom> all() {
        return rooms.values();
    }

    public static boolean isValidCodeFormat(String code) {
        if (code == null || code.length() != CODE_LENGTH) {
            return false;
        }
        String upper = code.toUpperCase(Locale.ROOT);
        return upper.chars().allMatch(c -> ALPHABET.indexOf(c) >= 0);
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
