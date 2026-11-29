package com.mentorx.api.common.security;

import com.mentorx.api.common.config.RateLimitProperties;
import com.mentorx.api.common.exception.RateLimitExceededException;
import com.mentorx.api.common.exception.GlobalExceptionHandler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimitGuardTest {

    @Test
    void blocksRequestsAbovePolicyCapacityAndRecordsMetric() {
        RateLimitProperties properties = propertiesWithPolicy("login", 2);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        RateLimitGuard guard = new RateLimitGuard(properties, registry, null);

        guard.consume("login", "ip:127.0.0.1");
        guard.consume("login", "ip:127.0.0.1");

        assertThatThrownBy(() -> guard.consume("login", "ip:127.0.0.1"))
                .isInstanceOf(RateLimitExceededException.class)
                .extracting("retryAfterSeconds")
                .isEqualTo(30L);
        assertThat(registry.counter("mentorx.rate_limit.blocked", "policy", "login").count())
                .isEqualTo(1);
    }

    @Test
    void hashesSensitiveIdentityWithoutExposingRawValue() {
        RateLimitGuard guard = new RateLimitGuard(new RateLimitProperties(), new SimpleMeterRegistry(), null);

        String first = guard.hashSensitiveIdentity(" User@Example.com ");
        String second = guard.hashSensitiveIdentity("user@example.com");

        assertThat(first)
                .isEqualTo(second)
                .hasSize(64)
                .doesNotContain("user@example.com");
    }

    @Test
    void rateLimitResponseUsesHttp429AndRetryAfterHeader() {
        var response = new GlobalExceptionHandler()
                .handleRateLimitExceeded(new RateLimitExceededException("login", 17));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("17");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getData().retryAfterSeconds()).isEqualTo(17);
    }

    private RateLimitProperties propertiesWithPolicy(String id, long capacity) {
        RateLimitProperties.Policy policy = new RateLimitProperties.Policy();
        policy.setCapacity(capacity);
        policy.setRefillTokens(capacity);
        policy.setRefillPeriod(Duration.ofMinutes(1));

        RateLimitProperties properties = new RateLimitProperties();
        properties.setPolicies(Map.of(id, policy));
        return properties;
    }
}
