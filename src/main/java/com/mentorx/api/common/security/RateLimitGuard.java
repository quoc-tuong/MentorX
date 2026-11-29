package com.mentorx.api.common.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mentorx.api.common.config.RateLimitProperties;
import com.mentorx.api.common.exception.RateLimitExceededException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HexFormat;

@Component
public class RateLimitGuard {

    private final RateLimitProperties properties;
    private final MeterRegistry meterRegistry;
    private final ProxyManager<String> proxyManager;
    private final Cache<String, Bucket> localBuckets;

    public RateLimitGuard(RateLimitProperties properties, MeterRegistry meterRegistry,
                          @Autowired(required = false) ProxyManager<String> proxyManager) {
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.proxyManager = proxyManager;
        
        if (proxyManager == null) {
            this.localBuckets = Caffeine.newBuilder()
                    .maximumSize(properties.getMaximumBuckets())
                    .expireAfterAccess(properties.getExpireAfterAccess())
                    .build();
        } else {
            this.localBuckets = null;
        }
    }

    public void consume(String policyId, String identity) {
        if (!properties.isEnabled()) {
            return;
        }
        RateLimitProperties.Policy policy = properties.getPolicies().get(policyId);
        if (policy == null || !policy.isEnabled()) {
            return;
        }

        String bucketKey = "rl:" + policyId + ':' + identity;
        ConsumptionProbe probe;
        
        if (proxyManager != null) {
            Bucket bucket = proxyManager.builder().build(bucketKey, () -> createBucketConfiguration(policy));
            probe = bucket.tryConsumeAndReturnRemaining(1);
        } else {
            Bucket bucket = localBuckets.get(bucketKey, ignored -> createBucket(policy));
            probe = bucket.tryConsumeAndReturnRemaining(1);
        }

        if (probe.isConsumed()) {
            return;
        }

        long retryAfterSeconds = ceilSeconds(probe.getNanosToWaitForRefill());
        meterRegistry.counter("mentorx.rate_limit.blocked", "policy", policyId).increment();
        throw new RateLimitExceededException(policyId, retryAfterSeconds);
    }

    public String hashSensitiveIdentity(String value) {
        byte[] digest = MessageDigestHolder.sha256(value);
        return HexFormat.of().formatHex(digest);
    }

    private Bucket createBucket(RateLimitProperties.Policy policy) {
        return Bucket.builder().addLimit(createBandwidth(policy)).build();
    }

    private BucketConfiguration createBucketConfiguration(RateLimitProperties.Policy policy) {
        return BucketConfiguration.builder().addLimit(createBandwidth(policy)).build();
    }

    private Bandwidth createBandwidth(RateLimitProperties.Policy policy) {
        return Bandwidth.builder()
                .capacity(policy.getCapacity())
                .refillGreedy(policy.getRefillTokens(), policy.getRefillPeriod())
                .build();
    }

    private long ceilSeconds(long nanos) {
        long oneSecond = Duration.ofSeconds(1).toNanos();
        return Math.max(1, (nanos + oneSecond - 1) / oneSecond);
    }

    private static final class MessageDigestHolder {
        private MessageDigestHolder() {
        }

        static byte[] sha256(String value) {
            try {
                return java.security.MessageDigest.getInstance("SHA-256")
                        .digest(value.trim().toLowerCase(java.util.Locale.ROOT)
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.security.NoSuchAlgorithmException exception) {
                throw new IllegalStateException("SHA-256 is unavailable", exception);
            }
        }
    }
}
