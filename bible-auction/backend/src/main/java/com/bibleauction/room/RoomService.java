package com.bibleauction.room;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.bibleauction.auth.JwtService;
import com.bibleauction.auth.PlayerPrincipal;
import com.bibleauction.chat.ChatService;
import com.bibleauction.common.GameException;
import com.bibleauction.game.domain.GameMode;
import com.bibleauction.game.domain.GamePhase;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.domain.RoomSettings;
import com.bibleauction.game.engine.GameEngine;
import com.bibleauction.game.engine.GameNotifier;
import com.bibleauction.game.engine.GameRecorder;
import com.bibleauction.game.engine.GameRules;
import com.bibleauction.game.engine.GameScheduler;
import com.bibleauction.game.engine.GameTimings;
import com.bibleauction.game.events.GameEventType;
import com.bibleauction.room.RoomDtos.CreateRoomRequest;
import com.bibleauction.room.RoomDtos.JoinResponse;
import com.bibleauction.room.RoomDtos.JoinRoomRequest;
import com.bibleauction.room.RoomDtos.RoomPreview;

/**
 * Room membership: create, join, ready, leave, connect/disconnect, host hand-over and clean-up.
 * Gameplay itself lives in {@link GameEngine}.
 */
@Service
public class RoomService {
    private static final Logger log = LoggerFactory.getLogger(RoomService.class);
    private static final Pattern USERNAME = Pattern.compile("^[\\p{L}\\p{N} _.'-]{2,16}$");

    private final RoomRegistry registry;
    private final GameEngine engine;
    private final GameNotifier notifier;
    private final GameRecorder recorder;
    private final GameScheduler scheduler;
    private final JwtService jwtService;
    private final GameTimings timings;
    private final ChatService chatService;
    private final Clock clock;

    /** STOMP session id -> who it belongs to. A player may briefly have two sessions while reconnecting. */
    private final Map<String, PlayerPrincipal> sessions = new ConcurrentHashMap<>();

    public RoomService(RoomRegistry registry, GameEngine engine, GameNotifier notifier, GameRecorder recorder,
                       GameScheduler scheduler, JwtService jwtService, GameTimings timings, ChatService chatService,
                       Clock clock) {
        this.registry = registry;
        this.engine = engine;
        this.notifier = notifier;
        this.recorder = recorder;
        this.scheduler = scheduler;
        this.jwtService = jwtService;
        this.timings = timings;
        this.chatService = chatService;
        this.clock = clock;
    }

    public JoinResponse createRoom(CreateRoomRequest req, UUID userId) {
        RoomSettings defaults = RoomSettings.defaults();
        GameMode mode = req.mode() == null ? defaults.mode() : req.mode();
        RoomSettings settings = new RoomSettings(
                mode,
                orDefault(req.totalRounds(), defaults.totalRounds()),
                orDefault(req.startingCoins(), defaults.startingCoins()),
                orDefault(req.minPlayers(), defaults.minPlayers()),
                orDefault(req.maxPlayers(), Math.min(defaults.maxPlayers(), mode.maxPlayersAllowed())),
                req.chatEnabled() == null || req.chatEnabled(),
                orDefault(req.bidSeconds(), defaults.bidSeconds()),
                orDefault(req.answerSeconds(), defaults.answerSeconds())).validated();
        String username = validUsername(req.username());
        String avatar = validAvatar(req.avatar());

        GameRoom room = registry.create(settings, now());
        synchronized (room) {
            Player host = newPlayer(room, username, avatar, userId);
            room.addPlayer(host);
            recorder.roomCreated(room);
            recorder.playerJoined(room, host);
            log.info("Room {} created by {}", room.code(), username);
            return new JoinResponse(room.code(), host.id(), host.username(),
                    jwtService.issuePlayerToken(host.id(), room.code(), host.username()));
        }
    }

    public JoinResponse joinRoom(String code, JoinRoomRequest req, UUID userId) {
        if (!RoomRegistry.isValidCodeFormat(code)) {
            throw GameException.badRequest("INVALID_ROOM_CODE", "Room codes are 6 letters or digits");
        }
        String username = validUsername(req.username());
        String avatar = validAvatar(req.avatar());
        GameRoom room = registry.require(code);
        synchronized (room) {
            if (room.phase() != GamePhase.WAITING) {
                throw GameException.conflict("GAME_IN_PROGRESS", "This game has already started");
            }
            long seated = room.players().stream().filter(Player::active).count();
            if (seated >= room.settings().maxPlayers()) {
                throw GameException.conflict("ROOM_FULL", "This room is full");
            }
            if (room.nameTaken(username)) {
                throw GameException.conflict("USERNAME_TAKEN", "Someone in this room is already called " + username);
            }
            Player player = newPlayer(room, username, avatar, userId);
            room.addPlayer(player);
            room.touch(now());
            recorder.playerJoined(room, player);
            notifier.publish(room, GameEventType.PLAYER_JOINED, Map.of("playerId", player.id()));
            return new JoinResponse(room.code(), player.id(), player.username(),
                    jwtService.issuePlayerToken(player.id(), room.code(), player.username()));
        }
    }

    public RoomPreview preview(String code) {
        if (!RoomRegistry.isValidCodeFormat(code)) {
            throw GameException.badRequest("INVALID_ROOM_CODE", "Room codes are 6 letters or digits");
        }
        GameRoom room = registry.require(code);
        synchronized (room) {
            long seated = room.players().stream().filter(Player::active).count();
            String hostName = room.player(room.hostId()).map(Player::username).orElse("");
            boolean joinable = room.phase() == GamePhase.WAITING && seated < room.settings().maxPlayers();
            return new RoomPreview(room.code(), room.settings().mode().name(), (int) seated,
                    room.settings().maxPlayers(), room.phase().name(), joinable, hostName);
        }
    }

    public void setReady(String code, String playerId, boolean ready) {
        GameRoom room = registry.require(code);
        synchronized (room) {
            Player player = member(room, playerId);
            if (room.phase() != GamePhase.WAITING) {
                throw GameException.conflict("WRONG_PHASE", "Ready status can only change in the lobby");
            }
            player.setReady(ready);
            room.touch(now());
            notifier.publish(room, GameEventType.PLAYER_READY, Map.of("playerId", playerId, "ready", ready));
        }
    }

    public void leave(String code, String playerId) {
        GameRoom room = registry.require(code);
        synchronized (room) {
            Player player = member(room, playerId);
            boolean wasHost = room.isHost(playerId);
            if (room.phase().inGame()) {
                player.markLeft(now());
                if (wasHost) {
                    room.reassignHost();
                }
            } else {
                room.removePlayer(playerId);
            }
            recorder.playerLeft(room, player);
            if (room.players().stream().noneMatch(Player::active)) {
                closeRoom(room);
                return;
            }
            notifier.publish(room, GameEventType.PLAYER_LEFT, Map.of("playerId", playerId));
            if (wasHost && !room.isHost(playerId)) {
                notifier.publish(room, GameEventType.HOST_CHANGED, Map.of("hostId", room.hostId()));
            }
            if (room.phase().inGame()) {
                engine.onPlayerUnavailable(room, player);
            }
        }
    }

    /** Sends the full current state to a (re)connecting player. */
    public void sync(String code, String playerId) {
        GameRoom room = registry.require(code);
        synchronized (room) {
            notifier.syncPlayer(room, member(room, playerId));
        }
    }

    public boolean isActiveMember(String code, String playerId) {
        return registry.find(code).filter(r -> !r.closed()).map(room -> {
            synchronized (room) {
                return room.player(playerId).map(Player::active).orElse(false);
            }
        }).orElse(false);
    }

    public void sessionConnected(String sessionId, PlayerPrincipal principal) {
        sessions.put(sessionId, principal);
        registry.find(principal.roomCode()).ifPresent(room -> {
            synchronized (room) {
                room.player(principal.playerId()).filter(Player::active).ifPresent(player -> {
                    boolean wasConnected = player.connected();
                    player.markConnected();
                    room.touch(now());
                    if (!wasConnected) {
                        notifier.publish(room, GameEventType.PLAYER_CONNECTION_CHANGED,
                                Map.of("playerId", player.id(), "connected", true));
                    }
                });
            }
        });
    }

    public void sessionDisconnected(String sessionId) {
        PlayerPrincipal principal = sessions.remove(sessionId);
        if (principal == null) {
            return;
        }
        boolean stillConnected = sessions.values().stream().anyMatch(p -> p.playerId().equals(principal.playerId()));
        if (stillConnected) {
            return;
        }
        registry.find(principal.roomCode()).ifPresent(room -> {
            synchronized (room) {
                room.player(principal.playerId()).filter(Player::active).ifPresent(player -> {
                    player.markDisconnected(now());
                    notifier.publish(room, GameEventType.PLAYER_CONNECTION_CHANGED,
                            Map.of("playerId", player.id(), "connected", false));
                    if (room.phase().inGame()) {
                        engine.onPlayerUnavailable(room, player);
                    }
                    if (room.isHost(player.id())) {
                        scheduleHostHandover(room, player.id());
                    }
                });
            }
        });
    }

    /** Gives a disconnected host a few seconds to come back (e.g. a page refresh) before handing over. */
    private void scheduleHostHandover(GameRoom room, String hostId) {
        scheduler.schedule(Duration.ofSeconds(timings.hostGraceSeconds()), () -> {
            synchronized (room) {
                if (room.closed() || !room.isHost(hostId)) {
                    return;
                }
                boolean hostBack = room.player(hostId).map(Player::connected).orElse(false);
                if (!hostBack && room.reassignHost() && !room.isHost(hostId)) {
                    notifier.publish(room, GameEventType.HOST_CHANGED, Map.of("hostId", room.hostId()));
                }
            }
        });
    }

    /** Removes rooms nobody has been connected to for a while. */
    @Scheduled(fixedDelay = 60_000)
    public void sweepIdleRooms() {
        Instant cutoff = now().minus(Duration.ofMinutes(timings.idleRoomMinutes()));
        for (GameRoom room : registry.all()) {
            synchronized (room) {
                boolean anyoneHere = room.players().stream().anyMatch(Player::connected);
                if (!anyoneHere && room.lastActivity().isBefore(cutoff)) {
                    closeRoom(room);
                }
            }
        }
    }

    private void closeRoom(GameRoom room) {
        room.close();
        registry.remove(room);
        recorder.roomClosed(room);
        chatService.forgetRoom(room.code());
        log.info("Room {} closed", room.code());
    }

    private Player newPlayer(GameRoom room, String username, String avatar, UUID userId) {
        Player player = new Player(UUID.randomUUID().toString(), username, avatar, userId, now(),
                room.settings().startingCoins());
        player.resetForNewGame(room.settings().startingCoins(), GameRules.POWERS_PER_TYPE);
        return player;
    }

    private Player member(GameRoom room, String playerId) {
        return room.player(playerId).filter(Player::active)
                .orElseThrow(() -> GameException.forbidden("NOT_A_MEMBER", "You are not a member of this room"));
    }

    static String validUsername(String raw) {
        String name = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        if (!USERNAME.matcher(name).matches()) {
            throw GameException.badRequest("INVALID_USERNAME",
                    "Usernames are 2-16 letters, numbers, spaces, dots, dashes or underscores");
        }
        return name;
    }

    private static String validAvatar(String avatar) {
        if (!Avatars.isValid(avatar)) {
            throw GameException.badRequest("INVALID_AVATAR", "Pick one of the available avatars");
        }
        return avatar;
    }

    private static int orDefault(Integer value, int fallback) {
        return Objects.requireNonNullElse(value, fallback);
    }

    private Instant now() {
        return clock.instant();
    }
}
