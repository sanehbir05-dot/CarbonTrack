package com.carbontrack.ai;

import com.carbontrack.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Caps assistant questions per user so a public demo cannot use up the provider's free quota. */
@Component
public class AssistantRateLimiter {

    static final int MAX_QUESTIONS = 20;
    static final Duration WINDOW = Duration.ofHours(1);

    private final Map<Long, Deque<Instant>> asked = new ConcurrentHashMap<>();
    private final Clock clock;

    public AssistantRateLimiter() {
        this(Clock.systemUTC());
    }

    AssistantRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void check(Long userId) {
        Instant now = clock.instant();
        Deque<Instant> times = asked.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= MAX_QUESTIONS) {
                throw new TooManyRequestsException("You can ask " + MAX_QUESTIONS
                        + " questions per hour. Please try again later.");
            }
            times.addLast(now);
        }
    }
}
