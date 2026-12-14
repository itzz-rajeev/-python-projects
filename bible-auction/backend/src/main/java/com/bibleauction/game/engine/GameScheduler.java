package com.bibleauction.game.engine;

import java.time.Duration;

/** Runs a task after a delay. Abstracted so tests can drive timers by hand. */
public interface GameScheduler {
    void schedule(Duration delay, Runnable task);
}
