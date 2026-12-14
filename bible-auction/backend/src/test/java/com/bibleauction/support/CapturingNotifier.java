package com.bibleauction.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.bibleauction.game.domain.GameRoom;
import com.bibleauction.game.domain.Player;
import com.bibleauction.game.engine.GameNotifier;
import com.bibleauction.game.events.GameEventType;

public class CapturingNotifier implements GameNotifier {
    public record Event(GameEventType type, Map<String, Object> payload) {
    }

    public final List<Event> events = new ArrayList<>();
    public final List<String> synced = new ArrayList<>();

    @Override
    public void publish(GameRoom room, GameEventType type, Map<String, Object> payload) {
        room.nextStateVersion();
        events.add(new Event(type, payload));
    }

    @Override
    public void syncPlayer(GameRoom room, Player player) {
        synced.add(player.id());
    }

    public List<GameEventType> types() {
        return events.stream().map(Event::type).toList();
    }

    public long count(GameEventType type) {
        return events.stream().filter(e -> e.type() == type).count();
    }
}
