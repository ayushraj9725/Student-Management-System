package com.student.management.students.security;

import com.student.management.exception.RateLimitException;
import com.student.management.shared.context.CallerContext.Caller;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public final class ReportDownloadLimit {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    private static final int LIMIT = 5;
    private final LongSupplier clock;
    private final Map<Caller, ArrayDeque<Long>> attempts = new HashMap<>();
    private long lastSweep;

    public ReportDownloadLimit(LongSupplier clock) {
        this.clock = clock;
        lastSweep = clock.getAsLong();
    }

    public synchronized void acquire(Caller caller) {
        long now = clock.getAsLong();
        if (now - lastSweep >= WINDOW) {
            attempts.values().removeIf(times -> now - times.getLast() >= WINDOW);
            lastSweep = now;
        }
        var times = attempts.computeIfAbsent(caller, key -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.getFirst() >= WINDOW) times.removeFirst();
        if (times.size() >= LIMIT) {
            throw new RateLimitException(Math.ceilDiv(WINDOW - (now - times.getFirst()), TimeUnit.SECONDS.toNanos(1)));
        }
        times.addLast(now);
    }
}
