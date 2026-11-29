package com.mentorx.api.common.exception;

import lombok.Getter;

@Getter
public class RateLimitExceededException extends RuntimeException {

    private final String policyId;
    private final long retryAfterSeconds;

    public RateLimitExceededException(String policyId, long retryAfterSeconds) {
        super("Too many requests. Please try again later.");
        this.policyId = policyId;
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
}
