package com.bibleauction.room;

import java.time.Clock;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bibleauction.auth.BearerTokens;
import com.bibleauction.auth.JwtService;
import com.bibleauction.auth.UserPrincipal;
import com.bibleauction.common.RateLimiter;
import com.bibleauction.game.domain.GameMode;
import com.bibleauction.room.RoomDtos.CreateRoomRequest;
import com.bibleauction.room.RoomDtos.JoinResponse;
import com.bibleauction.room.RoomDtos.JoinRoomRequest;
import com.bibleauction.room.RoomDtos.MetaResponse;
import com.bibleauction.room.RoomDtos.ModeInfo;
import com.bibleauction.room.RoomDtos.RoomPreview;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
public class RoomController {
    private final RoomService roomService;
    private final JwtService jwtService;
    private final RateLimiter limiter;

    public RoomController(RoomService roomService, JwtService jwtService, Clock clock) {
        this.roomService = roomService;
        this.jwtService = jwtService;
        this.limiter = new RateLimiter(20, 60_000, clock);
    }

    @PostMapping("/api/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    public JoinResponse create(@Valid @RequestBody CreateRoomRequest request,
                               @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
                               HttpServletRequest http) {
        limiter.check(http.getRemoteAddr(), "Too many rooms created. Try again in a minute.");
        return roomService.createRoom(request, userId(auth));
    }

    @PostMapping("/api/rooms/{code}/join")
    public JoinResponse join(@PathVariable String code, @Valid @RequestBody JoinRoomRequest request,
                             @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
                             HttpServletRequest http) {
        limiter.check(http.getRemoteAddr(), "Too many join attempts. Try again in a minute.");
        return roomService.joinRoom(code, request, userId(auth));
    }

    @GetMapping("/api/rooms/{code}")
    public RoomPreview preview(@PathVariable String code) {
        return roomService.preview(code);
    }

    @GetMapping("/api/meta")
    public MetaResponse meta() {
        var modes = Arrays.stream(GameMode.values())
                .map(m -> new ModeInfo(m.name(), m.displayName(), m.playable(), m.minPlayersAllowed(),
                        m.maxPlayersAllowed()))
                .toList();
        return new MetaResponse(Avatars.ALL, modes);
    }

    private UUID userId(String authorization) {
        return jwtService.parseUserToken(BearerTokens.strip(authorization)).map(UserPrincipal::userId).orElse(null);
    }
}
