package com.bibleauction.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.bibleauction.persistence.JpaGameRecorder;
import com.bibleauction.persistence.repository.BidRepository;
import com.bibleauction.persistence.repository.GameRoomRepository;
import com.bibleauction.persistence.repository.UserAccountRepository;

import tools.jackson.databind.ObjectMapper;

/**
 * Boots the whole application against the PostgreSQL test database and talks to it exactly like the
 * browser does: REST to create/join, then authenticated STOMP over a real WebSocket.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MultiplayerIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper json;
    @Autowired
    GameRoomRepository rooms;
    @Autowired
    BidRepository bids;
    @Autowired
    UserAccountRepository users;
    @Autowired
    JpaGameRecorder recorder;

    private final HttpClient http = HttpClient.newHttpClient();
    private final List<StompSession> sessions = new java.util.ArrayList<>();

    @AfterEach
    void closeSessions() {
        sessions.forEach(s -> {
            if (s.isConnected()) {
                s.disconnect();
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> post(String path, Object body, int expectedStatus) throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(res.statusCode()).as(res.body()).isEqualTo(expectedStatus);
        return json.readValue(res.body(), Map.class);
    }

    private int get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    /** A connected test client that records every message it receives. */
    private final class Client {
        final StompSession session;
        final BlockingQueue<Map<String, Object>> events = new LinkedBlockingQueue<>();
        final BlockingQueue<Map<String, Object>> privates = new LinkedBlockingQueue<>();
        final BlockingQueue<Map<String, Object>> errors = new LinkedBlockingQueue<>();
        final String code;

        Client(String token, String code) throws Exception {
            this.code = code;
            WebSocketStompClient stomp = new WebSocketStompClient(new StandardWebSocketClient());
            stomp.setMessageConverter(new JacksonJsonMessageConverter());
            StompHeaders connect = new StompHeaders();
            connect.add("Authorization", "Bearer " + token);
            session = stomp.connectAsync(URI.create("ws://localhost:" + port + "/ws"), new WebSocketHttpHeaders(),
                    connect, new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
            sessions.add(session);
            subscribe("/topic/rooms/" + code, events);
            subscribe("/user/queue/sync", events);
            subscribe("/user/queue/private", privates);
            subscribe("/user/queue/errors", errors);
            send("sync", Map.of());
        }

        void subscribe(String destination, BlockingQueue<Map<String, Object>> sink) {
            session.subscribe(destination, new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return Map.class;
                }

                @Override
                @SuppressWarnings("unchecked")
                public void handleFrame(StompHeaders headers, Object payload) {
                    sink.add((Map<String, Object>) payload);
                }
            });
        }

        void send(String action, Map<String, Object> body) {
            session.send("/app/rooms/" + code + "/" + action, body);
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> awaitState(Predicate<Map<String, Object>> condition) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 10_000;
            while (System.currentTimeMillis() < deadline) {
                Map<String, Object> event = events.poll(200, TimeUnit.MILLISECONDS);
                if (event != null && condition.test((Map<String, Object>) event.get("state"))) {
                    return (Map<String, Object>) event.get("state");
                }
            }
            throw new AssertionError("State condition not reached");
        }

        Map<String, Object> awaitError() throws InterruptedException {
            Map<String, Object> error = errors.poll(5, TimeUnit.SECONDS);
            assertThat(error).as("expected an error message").isNotNull();
            return error;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> round(Map<String, Object> state) {
        return (Map<String, Object>) state.get("round");
    }

    @Test
    void twoPlayersPlayARoundOverRealWebSockets() throws Exception {
        Map<String, Object> host = post("/api/rooms", Map.of("username", "Rajeev", "avatar", "lion", "totalRounds", 3), 201);
        String code = (String) host.get("roomCode");
        Map<String, Object> guest = post("/api/rooms/" + code + "/join", Map.of("username", "Grace", "avatar", "dove"), 200);
        post("/api/rooms/" + code + "/join", Map.of("username", "grace", "avatar", "dove"), 409);
        assertThat(get("/api/rooms/" + code)).isEqualTo(200);
        assertThat(get("/api/rooms/ABCDEF")).isEqualTo(404);

        Client a = new Client((String) host.get("token"), code);
        Client b = new Client((String) guest.get("token"), code);
        a.awaitState(s -> ((List<Map<String, Object>>) s.get("players")).stream().allMatch(p -> (Boolean) p.get("connected")));

        b.send("start", Map.of());
        assertThat(b.awaitError().get("code")).isEqualTo("HOST_ONLY");

        b.send("ready", Map.of("ready", true));
        a.awaitState(s -> ((List<Map<String, Object>>) s.get("players")).stream().allMatch(p -> (Boolean) p.get("ready") || p.get("id").equals(host.get("playerId"))));
        a.send("start", Map.of());
        Map<String, Object> bidding = a.awaitState(s -> "BIDDING".equals(s.get("phase")));
        assertThat(((Map<String, Object>) round(bidding).get("question"))).doesNotContainKeys("answer", "acceptedAnswers");

        a.send("bid", Map.of("amount", 150, "pass", false));
        Map<String, Object> afterOneBid = b.awaitState(s -> round(s) != null && ((List<?>) round(s).get("submittedPlayerIds")).size() == 1);
        assertThat((List<?>) round(afterOneBid).get("bids")).isEmpty();

        b.send("bid", Map.of("amount", 2000, "pass", false));
        assertThat(b.awaitError().get("code")).isEqualTo("BID_TOO_HIGH");
        b.send("bid", Map.of("pass", true));

        Map<String, Object> reveal = b.awaitState(s -> "AUCTION_REVEAL".equals(s.get("phase")));
        assertThat((List<?>) round(reveal).get("bids")).hasSize(2);
        assertThat((List<Object>) round(reveal).get("answerOrder")).containsExactly(host.get("playerId"));

        Map<String, Object> answering = a.awaitState(s -> "ANSWERING".equals(s.get("phase")));
        assertThat(round(answering).get("currentAnswererId")).isEqualTo(host.get("playerId"));
        a.send("answer", Map.of("answer", "definitely not the answer"));
        Map<String, Object> result = b.awaitState(s -> "ROUND_RESULT".equals(s.get("phase")));
        Map<String, Object> resolution = (Map<String, Object>) round(result).get("resolution");
        assertThat(resolution.get("correctAnswer")).isNotNull();
        assertThat(((Map<String, Object>) resolution.get("coinChanges")).get(host.get("playerId"))).isEqualTo(-150);

        recorder.flush();
        assertThat(rooms.findAll()).anyMatch(r -> r.getRoomCode().equals(code) && "IN_GAME".equals(r.getStatus()));
        assertThat(bids.findAll()).anyMatch(bid -> bid.getAmount() == 150);
    }

    @Test
    void webSocketRejectsMissingOrForgedTokens() {
        WebSocketStompClient stomp = new WebSocketStompClient(new StandardWebSocketClient());
        StompHeaders forged = new StompHeaders();
        forged.add("Authorization", "Bearer not-a-real-token");
        assertThatThrownBy(() -> {
            StompSession s = stomp.connectAsync(URI.create("ws://localhost:" + port + "/ws"), new WebSocketHttpHeaders(),
                    forged, new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
            sessions.add(s);
        }).isNotNull();
    }

    @Test
    void playersCannotSubscribeToAnotherRoom() throws Exception {
        Map<String, Object> one = post("/api/rooms", Map.of("username", "Ana", "avatar", "lion"), 201);
        Map<String, Object> two = post("/api/rooms", Map.of("username", "Ben", "avatar", "lion"), 201);
        Client spy = new Client((String) one.get("token"), (String) one.get("roomCode"));
        BlockingQueue<Map<String, Object>> stolen = new LinkedBlockingQueue<>();
        spy.subscribe("/topic/rooms/" + two.get("roomCode"), stolen);
        Thread.sleep(500);
        assertThat(spy.session.isConnected()).isFalse();
        assertThat(stolen).isEmpty();
    }

    @Test
    void sendingToAnotherRoomIsRejected() throws Exception {
        Map<String, Object> one = post("/api/rooms", Map.of("username", "Ana", "avatar", "lion"), 201);
        Map<String, Object> two = post("/api/rooms", Map.of("username", "Ben", "avatar", "lion"), 201);
        Client ana = new Client((String) one.get("token"), (String) one.get("roomCode"));
        ana.session.send("/app/rooms/" + two.get("roomCode") + "/start", Map.of());
        assertThat(ana.awaitError().get("code")).isEqualTo("NOT_A_MEMBER");
    }

    @Test
    void registeredPasswordsAreHashed() throws Exception {
        Map<String, Object> res = post("/api/auth/register",
                Map.of("username", "Lydia" + (System.nanoTime() % 100000), "password", "purple-cloth-1", "avatar", "dove"), 201);
        assertThat(res.get("token")).isNotNull();
        var account = users.findByUsernameIgnoreCase((String) res.get("username")).orElseThrow();
        assertThat(account.getPasswordHash()).doesNotContain("purple-cloth-1").startsWith("$2");
        post("/api/auth/login", Map.of("username", res.get("username"), "password", "wrong-password"), 403);
        post("/api/auth/login", Map.of("username", res.get("username"), "password", "purple-cloth-1"), 200);
    }
}
