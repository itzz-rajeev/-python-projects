package com.bibleauction.common;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sliding-window limiter keyed by an arbitrary string (player id, IP address...). */
public class RateLimiter {
    private final int maxEvents;
    private final long windowMillis;
    private final Clock clock;
    private final Map<String, Deque<Long>> events = new ConcurrentHashMap<>();

    public RateLimiter(int maxEvents, long windowMillis, Clock clock) {
        this.maxEvents = maxEvents;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    public boolean tryAcquire(String key) {
        long now = clock.millis();
        Deque<Long> window = events.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= windowMillis) {
                window.pollFirst();
            }
            if (window.size() >= maxEvents) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }

    public void check(String key, String message) {
        if (!tryAcquire(key)) {
            throw GameException.rateLimited(message);
        }
    }

    /** Drops keys with no recent events so the map does not grow forever. */
    public void evictIdle() {
        long now = clock.millis();
        events.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Long last = e.getValue().peekLast();
                return last == null || now - last >= windowMillis;
            }
        });
    }
}
