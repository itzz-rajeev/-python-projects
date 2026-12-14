package com.bibleauction.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bibleauction.config.AppProperties;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Issues and verifies two kinds of HMAC-signed token:
 * <ul>
 *   <li>player tokens: bind one seat (player id) to one room code; used for every game action and the WebSocket.</li>
 *   <li>user tokens: identify a registered account; optional, links seats to the account.</li>
 * </ul>
 */
@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String TYPE = "typ";
    private static final String ROOM = "room";
    private static final String NAME = "name";

    private final SecretKey key;
    private final Duration playerTtl;
    private final Duration userTtl;
    private final Clock clock;

    public JwtService(AppProperties props, Clock clock) {
        byte[] secret = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least 32 bytes");
        }
        if (props.jwt().secret().startsWith("local-dev-only")) {
            log.warn("Using the built-in development JWT secret. Set JWT_SECRET before deploying.");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.playerTtl = Duration.ofHours(props.jwt().playerTokenHours());
        this.userTtl = Duration.ofHours(props.jwt().userTokenHours());
        this.clock = clock;
    }

    public String issuePlayerToken(String playerId, String roomCode, String username) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(playerId)
                .claim(TYPE, "player")
                .claim(ROOM, roomCode)
                .claim(NAME, username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(playerTtl)))
                .signWith(key)
                .compact();
    }

    public String issueUserToken(UUID userId, String username) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(userId.toString())
                .claim(TYPE, "user")
                .claim(NAME, username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(userTtl)))
                .signWith(key)
                .compact();
    }

    public Optional<PlayerPrincipal> parsePlayerToken(String token) {
        return parse(token)
                .filter(c -> "player".equals(c.get(TYPE, String.class)))
                .map(c -> new PlayerPrincipal(c.getSubject(), c.get(ROOM, String.class), c.get(NAME, String.class)));
    }

    public Optional<UserPrincipal> parseUserToken(String token) {
        return parse(token)
                .filter(c -> "user".equals(c.get(TYPE, String.class)))
                .map(c -> new UserPrincipal(UUID.fromString(c.getSubject()), c.get(NAME, String.class)));
    }

    private Optional<Claims> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
