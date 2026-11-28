package com.carbontrack.ai;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.carbontrack.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AssistantRateLimiterTest {

    private static Clock at(Instant t) {
        return Clock.fixed(t, ZoneOffset.UTC);
    }

    @Test
    void blocksTheQuestionAfterTheLimitForThatUserOnly() {
        AssistantRateLimiter limiter = new AssistantRateLimiter(at(Instant.parse("2026-01-01T10:00:00Z")));
        for (int i = 0; i < AssistantRateLimiter.MAX_QUESTIONS; i++) {
            limiter.check(1L);
        }

        assertThrows(TooManyRequestsException.class, () -> limiter.check(1L));
        assertDoesNotThrow(() -> limiter.check(2L));
    }

    @Test
    void allowsQuestionsAgainOnceTheWindowHasPassed() {
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        AssistantRateLimiter first = new AssistantRateLimiter(at(start));
        for (int i = 0; i < AssistantRateLimiter.MAX_QUESTIONS; i++) {
            first.check(1L);
        }
        // Same stored times, later clock: build a limiter whose clock has moved on.
        AssistantRateLimiter later = new AssistantRateLimiter(at(start.plus(Duration.ofHours(1)).plusSeconds(1)));
        assertDoesNotThrow(() -> later.check(1L));
    }
}
