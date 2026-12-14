package com.bibleauction.game.ws;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.bibleauction.auth.PlayerPrincipal;
import com.bibleauction.room.RoomService;

/** Tracks STOMP session lifecycle so presence, reconnection and host hand-over work. */
@Component
public class WebSocketEventListener {
    private final RoomService roomService;

    public WebSocketEventListener(RoomService roomService) {
        this.roomService = roomService;
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        if (event.getUser() instanceof PlayerPrincipal principal && accessor.getSessionId() != null) {
            roomService.sessionConnected(accessor.getSessionId(), principal);
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        roomService.sessionDisconnected(event.getSessionId());
    }
}
