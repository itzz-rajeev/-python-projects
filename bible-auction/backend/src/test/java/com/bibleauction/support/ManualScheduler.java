package com.bibleauction.support;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.bibleauction.game.engine.GameScheduler;

/** Captures scheduled tasks so tests decide exactly when timers fire. */
public class ManualScheduler implements GameScheduler {
    public record Scheduled(Duration delay, Runnable task) {
    }

    private final List<Scheduled> tasks = new ArrayList<>();

    @Override
    public synchronized void schedule(Duration delay, Runnable task) {
        tasks.add(new Scheduled(delay, task));
    }

    /** Runs every task scheduled so far (stale ones are no-ops thanks to the phase sequence guard). */
    public void fireAll() {
        List<Scheduled> due;
        synchronized (this) {
            due = new ArrayList<>(tasks);
            tasks.clear();
        }
        due.forEach(s -> s.task().run());
    }

    /** Runs only the most recently scheduled task, i.e. the timer of the current phase. */
    public void fireLatest() {
        Scheduled last;
        synchronized (this) {
            last = tasks.remove(tasks.size() - 1);
        }
        last.task().run();
    }

    public synchronized List<Scheduled> pending() {
        return List.copyOf(tasks);
    }

    public synchronized void clear() {
        tasks.clear();
    }
}
