package com.mentorx.api.feature.ai.service;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.ai.config.OpenRouterConfig;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiRateLimitServiceTest {

    @Test
    void rejectsRequestsAboveConfiguredPerUserLimit() {
        OpenRouterConfig config = new OpenRouterConfig(
                "test-key",
                "test-model",
                "https://openrouter.ai/api/v1/chat/completions",
                Duration.ofSeconds(5),
                Duration.ofSeconds(20),
                2,
                256
        );
        Clock clock = Clock.fixed(Instant.parse("2026-07-26T10:00:00Z"), ZoneOffset.UTC);
        AiRateLimitService service = new AiRateLimitService(config, clock);
        UUID userId = UUID.randomUUID();

        service.requireAllowance(userId);
        service.requireAllowance(userId);
        AppException exception = assertThrows(AppException.class, () -> service.requireAllowance(userId));

        assertEquals(ErrorCode.RATE_LIMITED, exception.getErrorCode());
    }
}
