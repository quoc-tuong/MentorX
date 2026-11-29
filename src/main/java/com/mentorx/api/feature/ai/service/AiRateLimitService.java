package com.mentorx.api.feature.ai.service;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.ai.config.OpenRouterConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiRateLimitService {

    private static final int MAX_TRACKED_USERS = 20_000;

    private final ConcurrentHashMap<UUID, RateWindow> windows = new ConcurrentHashMap<>();
    private final int requestsPerMinute;
    private final Clock clock;

    @Autowired
    public AiRateLimitService(OpenRouterConfig config) {
        this(config, Clock.systemUTC());
    }

    AiRateLimitService(OpenRouterConfig config, Clock clock) {
        this.requestsPerMinute = Math.max(1, config.requestsPerMinute());
        this.clock = clock;
    }

    public void requireAllowance(UUID userId) {
        long currentMinute = clock.instant().getEpochSecond() / 60;
        RateWindow window = windows.compute(userId, (ignored, current) -> {
            if (current == null || current.minute() != currentMinute) {
                return new RateWindow(currentMinute, 1);
            }
            return new RateWindow(currentMinute, current.requestCount() + 1);
        });

        if (windows.size() > MAX_TRACKED_USERS) {
            windows.entrySet().removeIf(entry -> entry.getValue().minute() < currentMinute);
        }

        if (window.requestCount() > requestsPerMinute) {
            throw new AppException(ErrorCode.RATE_LIMITED, "AI request limit exceeded. Please try again in a minute.");
        }
    }

    private record RateWindow(long minute, int requestCount) {
    }
}
