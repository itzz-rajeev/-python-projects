package com.bibleauction.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bibleauction.auth.JwtService;
import com.bibleauction.auth.PlayerPrincipal;
import com.bibleauction.chat.ChatService;
import com.bibleauction.common.GameException;
import com.bibleauction.config.AppProperties;
import com.bibleauction.game.domain.GameMode;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.engine.GameEngine;
import com.bibleauction.game.engine.GameNotifier;
import com.bibleauction.game.engine.GameRecorder;
import com.bibleauction.game.engine.GameTimings;
import com.bibleauction.game.events.GameEventType;
import com.bibleauction.room.RoomDtos.CreateRoomRequest;
import com.bibleauction.room.RoomDtos.JoinResponse;
import com.bibleauction.room.RoomDtos.JoinRoomRequest;
import com.bibleauction.support.ManualScheduler;
import com.bibleauction.support.MutableClock;

class RoomServiceTest {
    private final MutableClock clock = new MutableClock();
    private final RoomRegistry registry = new RoomRegistry();
    private final GameEngine engine = mock(GameEngine.class);
    private final GameNotifier notifier = mock(GameNotifier.class);
    private final GameRecorder recorder = mock(GameRecorder.class);
    private final ChatService chat = mock(ChatService.class);
    private final ManualScheduler scheduler = new ManualScheduler();
    private JwtService jwt;
    private RoomService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(List.of("http://localhost:5173"),
                new AppProperties.Jwt("test-secret-that-is-long-enough-for-hmac-sha", 12, 24));
        jwt = new JwtService(props, clock);
        service = new RoomService(registry, engine, notifier, recorder, scheduler, jwt, GameTimings.defaults(), chat, clock);
    }

    private JoinResponse create(String name) {
        return service.createRoom(new CreateRoomRequest(name, "lion", null, null, null, null, null, null, null, null), null);
    }

    private JoinResponse join(String code, String name) {
        return service.joinRoom(code, new JoinRoomRequest(name, "dove"), null);
    }

    private GameRoom room(String code) {
        return registry.require(code);
    }

    @Test
    void createRoomMakesTheCreatorHostAndIssuesARoomScopedToken() {
        JoinResponse res = create("Rajeev");
        assertThat(res.roomCode()).matches("[A-HJ-NP-Z2-9]{6}");
        GameRoom room = room(res.roomCode());
        assertThat(room.hostId()).isEqualTo(res.playerId());
        PlayerPrincipal principal = jwt.parsePlayerToken(res.token()).orElseThrow();
        assertThat(principal.playerId()).isEqualTo(res.playerId());
        assertThat(principal.roomCode()).isEqualTo(res.roomCode());
        verify(recorder).roomCreated(room);
    }

    @Test
    void roomCodesAreUnique() {
        var codes = new java.util.HashSet<String>();
        for (int i = 0; i < 200; i++) {
            codes.add(create("Host" + i).roomCode());
        }
        assertThat(codes).hasSize(200);
    }

    @Test
    void settingsAreValidated() {
        assertThatThrownBy(() -> service.createRoom(new CreateRoomRequest("Ana", "lion", GameMode.CLASSIC, 50, null, null, null, null, null, null), null))
                .isInstanceOf(GameException.class).hasMessageContaining("Rounds");
        assertThatThrownBy(() -> service.createRoom(new CreateRoomRequest("Ana", "lion", GameMode.TEAM, null, null, 4, 12, null, null, null), null))
                .isInstanceOf(GameException.class).hasMessageContaining("coming soon");
    }

    @Test
    void speedModeForcesFastTimers() {
        JoinResponse res = service.createRoom(new CreateRoomRequest("Ana", "lion", GameMode.SPEED, null, null, null, null, null, 40, 30), null);
        assertThat(room(res.roomCode()).settings().bidSeconds()).isEqualTo(15);
        assertThat(room(res.roomCode()).settings().answerSeconds()).isEqualTo(10);
    }

    @Test
    void joiningAddsThePlayerAndBroadcasts() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode().toLowerCase(), "Grace");
        assertThat(room(host.roomCode()).players()).extracting(Player::username).containsExactly("Rajeev", "Grace");
        verify(notifier).publish(any(), eq(GameEventType.PLAYER_JOINED), anyMap());
        assertThat(jwt.parsePlayerToken(guest.token()).orElseThrow().roomCode()).isEqualTo(host.roomCode());
    }

    @Test
    void invalidRoomCodesAreRejected() {
        assertThatThrownBy(() -> join("ABC", "Grace")).isInstanceOf(GameException.class)
                .satisfies(e -> assertThat(((GameException) e).getCode()).isEqualTo("INVALID_ROOM_CODE"));
        assertThatThrownBy(() -> join("ZZZZZZ", "Grace")).isInstanceOf(GameException.class)
                .satisfies(e -> assertThat(((GameException) e).getCode()).isEqualTo("ROOM_NOT_FOUND"));
    }

    @Test
    void duplicateUsernamesAreRejectedCaseInsensitively() {
        JoinResponse host = create("Rajeev");
        assertThatThrownBy(() -> join(host.roomCode(), "  RAJEEV ")).isInstanceOf(GameException.class)
                .satisfies(e -> assertThat(((GameException) e).getCode()).isEqualTo("USERNAME_TAKEN"));
    }

    @Test
    void usernamesAndAvatarsAreValidated() {
        JoinResponse host = create("Rajeev");
        assertThatThrownBy(() -> join(host.roomCode(), "<script>")).isInstanceOf(GameException.class);
        assertThatThrownBy(() -> service.joinRoom(host.roomCode(), new JoinRoomRequest("Grace", "dragon"), null))
                .isInstanceOf(GameException.class).hasMessageContaining("avatar");
    }

    @Test
    void fullRoomsAndStartedGamesCannotBeJoined() {
        JoinResponse host = service.createRoom(new CreateRoomRequest("Host", "lion", null, null, null, 2, 2, null, null, null), null);
        join(host.roomCode(), "Grace");
        assertThatThrownBy(() -> join(host.roomCode(), "Late")).hasMessageContaining("full");
        GameRoom room = room(host.roomCode());
        room.transitionTo(com.bibleauction.game.domain.GamePhase.QUESTION_REVEAL, null);
        assertThatThrownBy(() -> join(host.roomCode(), "Later")).hasMessageContaining("already started");
    }

    @Test
    void readyStatusOnlyChangesForMembers() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode(), "Grace");
        service.setReady(host.roomCode(), guest.playerId(), true);
        assertThat(room(host.roomCode()).player(guest.playerId()).orElseThrow().ready()).isTrue();
        assertThatThrownBy(() -> service.setReady(host.roomCode(), "intruder", true)).isInstanceOf(GameException.class);
    }

    @Test
    void hostLeavingTheLobbyHandsOverHost() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode(), "Grace");
        service.sessionConnected("s2", jwt.parsePlayerToken(guest.token()).orElseThrow());
        service.leave(host.roomCode(), host.playerId());
        GameRoom room = room(host.roomCode());
        assertThat(room.hostId()).isEqualTo(guest.playerId());
        assertThat(room.players()).hasSize(1);
        verify(notifier).publish(any(), eq(GameEventType.HOST_CHANGED), anyMap());
    }

    @Test
    void lastPlayerLeavingClosesTheRoom() {
        JoinResponse host = create("Rajeev");
        service.leave(host.roomCode(), host.playerId());
        assertThat(registry.find(host.roomCode())).isEmpty();
        verify(recorder).roomClosed(any());
    }

    @Test
    void disconnectedHostIsReplacedAfterAGracePeriodUnlessTheyReconnect() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode(), "Grace");
        PlayerPrincipal hostPrincipal = jwt.parsePlayerToken(host.token()).orElseThrow();
        service.sessionConnected("s1", hostPrincipal);
        service.sessionConnected("s2", jwt.parsePlayerToken(guest.token()).orElseThrow());

        service.sessionDisconnected("s1");
        assertThat(room(host.roomCode()).hostId()).isEqualTo(host.playerId());
        scheduler.fireAll();
        assertThat(room(host.roomCode()).hostId()).isEqualTo(guest.playerId());
    }

    @Test
    void reconnectingWithinTheGracePeriodKeepsHost() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode(), "Grace");
        PlayerPrincipal hostPrincipal = jwt.parsePlayerToken(host.token()).orElseThrow();
        service.sessionConnected("s1", hostPrincipal);
        service.sessionConnected("s2", jwt.parsePlayerToken(guest.token()).orElseThrow());
        service.sessionDisconnected("s1");
        service.sessionConnected("s3", hostPrincipal);
        scheduler.fireAll();
        GameRoom room = room(host.roomCode());
        assertThat(room.hostId()).isEqualTo(host.playerId());
        assertThat(room.player(host.playerId()).orElseThrow().connected()).isTrue();
    }

    @Test
    void aPlayerWithTwoTabsStaysConnectedUntilBothClose() {
        JoinResponse host = create("Rajeev");
        PlayerPrincipal p = jwt.parsePlayerToken(host.token()).orElseThrow();
        service.sessionConnected("a", p);
        service.sessionConnected("b", p);
        service.sessionDisconnected("a");
        assertThat(room(host.roomCode()).player(host.playerId()).orElseThrow().connected()).isTrue();
        service.sessionDisconnected("b");
        assertThat(room(host.roomCode()).player(host.playerId()).orElseThrow().connected()).isFalse();
    }

    @Test
    void leavingMidGameMarksThePlayerLeftAndTellsTheEngine() {
        JoinResponse host = create("Rajeev");
        JoinResponse guest = join(host.roomCode(), "Grace");
        GameRoom room = room(host.roomCode());
        room.transitionTo(com.bibleauction.game.domain.GamePhase.QUESTION_REVEAL, null);
        service.leave(host.roomCode(), guest.playerId());
        Player grace = room.player(guest.playerId()).orElseThrow();
        assertThat(grace.left()).isTrue();
        verify(engine).onPlayerUnavailable(room, grace);
        assertThat(service.isActiveMember(host.roomCode(), guest.playerId())).isFalse();
        verify(engine, never()).startGame(any(), any());
    }

    @Test
    void tokensForOneRoomAreNotPlayerTokensForAnother() {
        assertThat(jwt.parsePlayerToken("garbage")).isEmpty();
        String userToken = jwt.issueUserToken(java.util.UUID.randomUUID(), "Ana");
        assertThat(jwt.parsePlayerToken(userToken)).isEmpty();
        assertThat(jwt.parseUserToken(userToken)).isPresent();
    }
}
