package com.bibleauction.game.engine;

import java.util.Map;

import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.events.GameEventType;

/**
 * Outbound port for game events. Implementations must only ever expose sanitised state publicly and
 * send private state (own bid, hints) to the owning player.
 */
public interface GameNotifier {
    /** Broadcasts an event with the sanitised public state, then refreshes every player's private state. */
    void publish(GameRoom room, GameEventType type, Map<String, Object> payload);

    /** Sends the public and private state to a single player (used on (re)connect). */
    void syncPlayer(GameRoom room, Player player);
}
