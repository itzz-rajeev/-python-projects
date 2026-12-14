package com.bibleauction.game.ws;

import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.bibleauction.auth.BearerTokens;
import com.bibleauction.auth.JwtService;
import com.bibleauction.auth.PlayerPrincipal;
import com.bibleauction.game.events.Destinations;
import com.bibleauction.room.RoomService;

/**
 * Authenticates every STOMP session with a player token on CONNECT and restricts subscriptions to the
 * player's own room topic and own user queues.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {
    private final JwtService jwtService;
    private final RoomService roomService;

    public StompAuthInterceptor(JwtService jwtService, @Lazy RoomService roomService) {
        this.jwtService = jwtService;
        this.roomService = roomService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            String token = BearerTokens.strip(accessor.getFirstNativeHeader("Authorization"));
            PlayerPrincipal principal = jwtService.parsePlayerToken(token)
                    .orElseThrow(() -> new MessageDeliveryException("UNAUTHORIZED: invalid or expired session"));
            if (!roomService.isActiveMember(principal.roomCode(), principal.playerId())) {
                throw new MessageDeliveryException("ROOM_GONE: this room or seat no longer exists");
            }
            accessor.setUser(principal);
            return message;
        }
        if (command == StompCommand.SUBSCRIBE || command == StompCommand.SEND) {
            if (!(accessor.getUser() instanceof PlayerPrincipal principal)) {
                throw new MessageDeliveryException("UNAUTHORIZED");
            }
            String destination = accessor.getDestination();
            if (command == StompCommand.SUBSCRIBE && !maySubscribe(principal, destination)) {
                throw new MessageDeliveryException("FORBIDDEN: cannot subscribe to " + destination);
            }
        }
        return message;
    }

    private boolean maySubscribe(PlayerPrincipal principal, String destination) {
        if (destination == null) {
            return false;
        }
        if (destination.startsWith("/user/queue/")) {
            return true;
        }
        String room = Destinations.roomTopic(principal.roomCode());
        return destination.equals(room) || destination.equals(Destinations.chatTopic(principal.roomCode()));
    }
}
