package com.bibleauction.game.events;

import java.time.Clock;
import java.util.Map;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.engine.GameNotifier;

/**
 * Publishes events over STOMP. Public state goes to the room topic; private state goes to each
 * player's user queue, which only the session authenticated as that player receives.
 */
@Component
public class StompGameNotifier implements GameNotifier {
    private final SimpMessagingTemplate messaging;
    private final GameStateMapper mapper;
    private final Clock clock;

    public StompGameNotifier(SimpMessagingTemplate messaging, GameStateMapper mapper, Clock clock) {
        this.messaging = messaging;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public void publish(GameRoom room, GameEventType type, Map<String, Object> payload) {
        long version = room.nextStateVersion();
        PublicGameState state = mapper.toPublic(room, version, clock.millis());
        messaging.convertAndSend(Destinations.roomTopic(room.code()),
                new GameEventEnvelope(type.name(), payload, state));
        for (Player p : room.players()) {
            if (p.connected()) {
                messaging.convertAndSendToUser(p.id(), Destinations.PRIVATE_QUEUE,
                        new PrivateEnvelope(type.name(), mapper.toPrivate(room, p, version)));
            }
        }
    }

    @Override
    public void syncPlayer(GameRoom room, Player player) {
        long version = room.stateVersion();
        PublicGameState state = mapper.toPublic(room, version, clock.millis());
        messaging.convertAndSendToUser(player.id(), Destinations.SYNC_QUEUE,
                new GameEventEnvelope(GameEventType.STATE_SYNC.name(), Map.of(), state));
        messaging.convertAndSendToUser(player.id(), Destinations.PRIVATE_QUEUE,
                new PrivateEnvelope(GameEventType.STATE_SYNC.name(), mapper.toPrivate(room, player, version)));
    }
}
