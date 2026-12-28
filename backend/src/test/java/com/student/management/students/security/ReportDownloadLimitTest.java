package com.student.management.students.security;

import com.student.management.exception.RateLimitException;
import com.student.management.shared.context.CallerContext.Caller;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ReportDownloadLimitTest {
    @Test
    void concurrentRequestsShareARollingWindowBySchoolAndUser() {
        var nanos = new AtomicLong();
        var limit = new ReportDownloadLimit(nanos::get);
        var caller = new Caller(1L, 1L);
        limit.acquire(caller);
        nanos.set(TimeUnit.SECONDS.toNanos(1));
        long accepted = IntStream.range(0, 20).parallel().filter(i -> {
            try {
                limit.acquire(caller);
                return true;
            } catch (RateLimitException ex) {
                assertEquals(59, ex.getRetryAfterSeconds());
                return false;
            }
        }).count();
        assertEquals(4, accepted);
        limit.acquire(new Caller(2L, 1L));
        limit.acquire(new Caller(1L, 2L));
        nanos.set(TimeUnit.MINUTES.toNanos(1));
        limit.acquire(caller);
        assertEquals(1, assertThrows(RateLimitException.class, () -> limit.acquire(caller)).getRetryAfterSeconds());
        nanos.set(TimeUnit.MINUTES.toNanos(2));
        limit.acquire(caller);
    }
}
