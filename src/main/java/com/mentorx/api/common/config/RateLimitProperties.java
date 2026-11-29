package com.mentorx.api.common.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Configuration
@ConfigurationProperties(prefix = "app.rate-limit")
@Data
public class RateLimitProperties {

    private boolean enabled = true;
    private long maximumBuckets = 100_000;
    private Duration expireAfterAccess = Duration.ofMinutes(30);
    private Map<String, Policy> policies = new LinkedHashMap<>();

    @PostConstruct
    void validate() {
        if (maximumBuckets < 1 || expireAfterAccess.isNegative() || expireAfterAccess.isZero()) {
            throw new IllegalStateException("Rate-limit cache bounds must be positive");
        }
        policies.forEach((id, policy) -> policy.validate(id));
    }

    @Data
    public static class Policy {
        private boolean enabled = true;
        private String path;
        private Set<HttpMethod> methods = Set.of();
        private long capacity;
        private long refillTokens;
        private Duration refillPeriod;
        private KeyType keyType = KeyType.AUTO;

        void validate(String id) {
            if (capacity < 1 || refillTokens < 1 || refillPeriod == null
                    || refillPeriod.isNegative() || refillPeriod.isZero()) {
                throw new IllegalStateException("Invalid rate-limit policy: " + id);
            }
        }
    }

    public enum KeyType {
        IP,
        USER,
        AUTO
    }
}
