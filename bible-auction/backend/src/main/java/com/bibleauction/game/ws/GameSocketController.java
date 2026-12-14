package com.bibleauction.game.ws;

import java.security.Principal;
import java.time.Clock;
import java.util.Locale;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import com.bibleauction.auth.PlayerPrincipal;
import com.bibleauction.chat.ChatService;
import com.bibleauction.common.ApiError;
import com.bibleauction.common.GameException;
import com.bibleauction.common.RateLimiter;
import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.PowerType;
import com.bibleauction.game.engine.GameEngine;
import com.bibleauction.game.events.Destinations;
import com.bibleauction.game.ws.GameMessages.AnswerMessage;
import com.bibleauction.game.ws.GameMessages.BidMessage;
import com.bibleauction.game.ws.GameMessages.ChatMessageIn;
import com.bibleauction.game.ws.GameMessages.PowerMessage;
import com.bibleauction.game.ws.GameMessages.ReactionMessage;
import com.bibleauction.game.ws.GameMessages.ReadyMessage;
import com.bibleauction.room.RoomRegistry;
import com.bibleauction.room.RoomService;

/**
 * STOMP entry points under /app/rooms/{code}/... . Each handler checks the session's player token
 * was issued for this room before delegating; services re-check membership and phase.
 */
@Controller
public class GameSocketController {
    private final RoomRegistry registry;
    private final RoomService roomService;
    private final GameEngine engine;
    private final ChatService chatService;
    private final RateLimiter actionLimiter;

    public GameSocketController(RoomRegistry registry, RoomService roomService, GameEngine engine,
                                ChatService chatService, Clock clock) {
        this.registry = registry;
        this.roomService = roomService;
        this.engine = engine;
        this.chatService = chatService;
        this.actionLimiter = new RateLimiter(15, 3_000, clock);
    }

    @MessageMapping("/rooms/{code}/sync")
    public void sync(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        roomService.sync(p.roomCode(), p.playerId());
        chatService.sendHistory(registry.require(p.roomCode()), p.playerId());
    }

    @MessageMapping("/rooms/{code}/ready")
    public void ready(@DestinationVariable String code, @Payload ReadyMessage msg, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        roomService.setReady(p.roomCode(), p.playerId(), msg.ready());
    }

    @MessageMapping("/rooms/{code}/leave")
    public void leave(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        roomService.leave(p.roomCode(), p.playerId());
    }

    @MessageMapping("/rooms/{code}/start")
    public void start(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.startGame(room(p), p.playerId());
    }

    @MessageMapping("/rooms/{code}/bid")
    public void bid(@DestinationVariable String code, @Payload BidMessage msg, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.submitBid(room(p), p.playerId(), msg.amount(), msg.pass());
    }

    @MessageMapping("/rooms/{code}/answer")
    public void answer(@DestinationVariable String code, @Payload AnswerMessage msg, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.submitAnswer(room(p), p.playerId(), msg.answer());
    }

    @MessageMapping("/rooms/{code}/power")
    public void power(@DestinationVariable String code, @Payload PowerMessage msg, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.usePower(room(p), p.playerId(), parsePower(msg.power()));
    }

    @MessageMapping("/rooms/{code}/next")
    public void next(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.nextRound(room(p), p.playerId());
    }

    @MessageMapping("/rooms/{code}/play-again")
    public void playAgain(@DestinationVariable String code, Principal principal) {
        PlayerPrincipal p = authorize(code, principal);
        engine.playAgain(room(p), p.playerId());
    }

    @MessageMapping("/rooms/{code}/chat")
    public void chat(@DestinationVariable String code, @Payload ChatMessageIn msg, Principal principal) {
        PlayerPrincipal p = player(code, principal);
        chatService.send(room(p), p.playerId(), msg.message());
    }

    @MessageMapping("/rooms/{code}/reaction")
    public void reaction(@DestinationVariable String code, @Payload ReactionMessage msg, Principal principal) {
        PlayerPrincipal p = player(code, principal);
        chatService.react(room(p), p.playerId(), msg.emoji(), msg.targetPlayerId());
    }

    @MessageExceptionHandler(GameException.class)
    @SendToUser(destinations = Destinations.ERROR_QUEUE, broadcast = false)
    public ApiError handleGameError(GameException ex) {
        return new ApiError(ex.getCode(), ex.getMessage());
    }

    @MessageExceptionHandler(Exception.class)
    @SendToUser(destinations = Destinations.ERROR_QUEUE, broadcast = false)
    public ApiError handleOther(Exception ex) {
        return new ApiError("BAD_MESSAGE", "That request could not be processed");
    }

    /** Membership check plus a generous per-player action rate limit. */
    private PlayerPrincipal authorize(String code, Principal principal) {
        PlayerPrincipal p = player(code, principal);
        actionLimiter.check(p.playerId(), "Slow down a little!");
        return p;
    }

    private PlayerPrincipal player(String code, Principal principal) {
        if (!(principal instanceof PlayerPrincipal p)) {
            throw GameException.forbidden("UNAUTHORIZED", "Not authenticated");
        }
        if (code == null || !p.roomCode().equalsIgnoreCase(code)) {
            throw GameException.forbidden("NOT_A_MEMBER", "You are not a member of this room");
        }
        return p;
    }

    private GameRoom room(PlayerPrincipal p) {
        return registry.require(p.roomCode());
    }

    private static PowerType parsePower(String raw) {
        try {
            return PowerType.valueOf(raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw GameException.badRequest("INVALID_POWER", "Unknown power");
        }
    }
}
