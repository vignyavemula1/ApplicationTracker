package com.vignya.tracker.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing: after 10 failed log-ins for one email
 * within 15 minutes, further attempts are refused until the window passes.
 * Kept in memory, which is enough for a single server.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant since) {}

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();

    public boolean isBlocked(String email) {
        Failures f = failures.get(email);
        if (f == null) return false;
        if (f.since().plus(WINDOW).isBefore(Instant.now())) {
            failures.remove(email);
            return false;
        }
        return f.count() >= MAX_FAILURES;
    }

    public void recordFailure(String email) {
        failures.merge(email, new Failures(1, Instant.now()), (old, n) ->
                old.since().plus(WINDOW).isBefore(Instant.now()) ? n : new Failures(old.count() + 1, old.since()));
    }

    public void reset(String email) {
        failures.remove(email);
    }
}
