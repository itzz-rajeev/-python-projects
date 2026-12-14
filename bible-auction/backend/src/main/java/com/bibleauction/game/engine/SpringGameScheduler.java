package com.bibleauction.game.engine;

import java.time.Clock;
import java.time.Duration;

import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Component
public class SpringGameScheduler implements GameScheduler {
    private final TaskScheduler taskScheduler;
    private final Clock clock;

    public SpringGameScheduler(TaskScheduler gameTaskScheduler, Clock clock) {
        this.taskScheduler = gameTaskScheduler;
        this.clock = clock;
    }

    @Override
    public void schedule(Duration delay, Runnable task) {
        taskScheduler.schedule(task, clock.instant().plus(delay));
    }
}
