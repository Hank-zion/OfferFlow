package com.offerflow.api.ai;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AiRateLimiterTest {

    @Test
    void limitsEachUserIndependentlyWithinTheWindow() {
        AiRateLimiter limiter = new AiRateLimiter(new AiProperties("mock", "", "", "", 20, 2));

        assertDoesNotThrow(() -> limiter.check(1L));
        assertDoesNotThrow(() -> limiter.check(1L));
        assertThrows(AiRateLimitException.class, () -> limiter.check(1L));

        // A different user has their own window.
        assertDoesNotThrow(() -> limiter.check(2L));
    }
}
