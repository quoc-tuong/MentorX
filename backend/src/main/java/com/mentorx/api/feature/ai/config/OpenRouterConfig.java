package com.mentorx.api.feature.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "ai.openrouter")
public record OpenRouterConfig(
    String apiKey,
    String model,
    String url,
    Duration connectTimeout,
    Duration readTimeout,
    int requestsPerMinute,
    int maxOutputTokens
) {}
