package com.mentorx.api.common.security;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private static final long WINDOW_SECONDS = 15 * 60;
    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public void checkAllowed(String email) {
        String key = normalize(email);
        Attempt attempt = attempts.get(key);
        if (attempt != null && !attempt.expired() && attempt.failures >= MAX_FAILURES) {
            throw new AppException(ErrorCode.RATE_LIMITED);
        }
        if (attempt != null && attempt.expired()) attempts.remove(key, attempt);
    }

    public void recordFailure(String email) {
        attempts.compute(normalize(email), (key, old) -> old == null || old.expired()
                ? new Attempt(1, Instant.now().plusSeconds(WINDOW_SECONDS))
                : new Attempt(old.failures + 1, old.expiresAt));
    }

    public void reset(String email) {
        attempts.remove(normalize(email));
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempt(int failures, Instant expiresAt) {
        boolean expired() { return Instant.now().isAfter(expiresAt); }
    }
}
