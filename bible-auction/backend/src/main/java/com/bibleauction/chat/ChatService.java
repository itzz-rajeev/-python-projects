package com.bibleauction.chat;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.bibleauction.common.GameException;
import com.bibleauction.common.RateLimiter;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.engine.GameRecorder;
import com.bibleauction.game.events.Destinations;

/** Room chat and quick emoji reactions. Rate limited, length limited, never part of game state. */
@Service
public class ChatService {
    public static final Set<String> REACTIONS = Set.of("😂", "🔥", "😱", "👀", "🙌", "💀", "👏", "🙏");
    public static final int MAX_LENGTH = 200;
    private static final int HISTORY_SIZE = 50;
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n]]");

    private final SimpMessagingTemplate messaging;
    private final GameRecorder recorder;
    private final Clock clock;
    private final RateLimiter chatLimiter;
    private final RateLimiter reactionLimiter;
    private final Map<String, Deque<ChatEvent>> history = new ConcurrentHashMap<>();

    public record ChatEvent(String type, String id, String playerId, String username, String avatar,
                            String message, String emoji, String targetPlayerId, long at) {
    }

    public ChatService(SimpMessagingTemplate messaging, GameRecorder recorder, Clock clock) {
        this.messaging = messaging;
        this.recorder = recorder;
        this.clock = clock;
        this.chatLimiter = new RateLimiter(5, 10_000, clock);
        this.reactionLimiter = new RateLimiter(6, 3_000, clock);
    }

    public void send(GameRoom room, String playerId, String raw) {
        ChatEvent event;
        synchronized (room) {
            Player player = activeMember(room, playerId);
            if (!room.settings().chatEnabled()) {
                throw GameException.forbidden("CHAT_DISABLED", "The host turned chat off for this room");
            }
            String message = clean(raw);
            chatLimiter.check(playerId, "You're sending messages too quickly");
            event = new ChatEvent("CHAT_MESSAGE", UUID.randomUUID().toString(), player.id(), player.username(),
                    player.avatar(), message, null, null, clock.millis());
            recorder.chatMessage(room, player, message);
            Deque<ChatEvent> log = history.computeIfAbsent(room.code(), k -> new ArrayDeque<>());
            synchronized (log) {
                log.addLast(event);
                while (log.size() > HISTORY_SIZE) {
                    log.pollFirst();
                }
            }
        }
        messaging.convertAndSend(Destinations.chatTopic(room.code()), event);
    }

    public void react(GameRoom room, String playerId, String emoji, String targetPlayerId) {
        ChatEvent event;
        synchronized (room) {
            Player player = activeMember(room, playerId);
            if (emoji == null || !REACTIONS.contains(emoji)) {
                throw GameException.badRequest("INVALID_REACTION", "Unknown reaction");
            }
            String target = targetPlayerId != null && room.player(targetPlayerId).isPresent() ? targetPlayerId : null;
            reactionLimiter.check(playerId, "Easy on the reactions!");
            event = new ChatEvent("REACTION", UUID.randomUUID().toString(), player.id(), player.username(),
                    player.avatar(), null, emoji, target, clock.millis());
        }
        messaging.convertAndSend(Destinations.chatTopic(room.code()), event);
    }

    public void sendHistory(GameRoom room, String playerId) {
        Deque<ChatEvent> log = history.get(room.code());
        List<ChatEvent> copy;
        if (log == null) {
            copy = List.of();
        } else {
            synchronized (log) {
                copy = List.copyOf(log);
            }
        }
        messaging.convertAndSendToUser(playerId, Destinations.CHAT_HISTORY_QUEUE, copy);
    }

    @Scheduled(fixedDelay = 300_000)
    public void housekeeping() {
        chatLimiter.evictIdle();
        reactionLimiter.evictIdle();
    }

    public void forgetRoom(String code) {
        history.remove(code);
    }

    static String clean(String raw) {
        String message = raw == null ? "" : CONTROL.matcher(raw).replaceAll("").strip();
        if (message.isEmpty()) {
            throw GameException.badRequest("EMPTY_MESSAGE", "Message is empty");
        }
        if (message.length() > MAX_LENGTH) {
            throw GameException.badRequest("MESSAGE_TOO_LONG", "Messages are limited to " + MAX_LENGTH + " characters");
        }
        return message;
    }

    private Player activeMember(GameRoom room, String playerId) {
        return room.player(playerId).filter(Player::active)
                .orElseThrow(() -> GameException.forbidden("NOT_A_MEMBER", "You are not a member of this room"));
    }
}
