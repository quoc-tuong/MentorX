package com.mentorx.api.common.util;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class IdempotencyKeyUtil {

    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9._:-]{8,128}");

    private IdempotencyKeyUtil() {
    }

    public static String hashKeyOrNull(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String normalized = rawKey.trim();
        if (!VALID_KEY.matcher(normalized).matches()) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "Idempotency-Key must contain 8-128 letters, digits, '.', '_', ':' or '-'."
            );
        }
        return HashUtil.generateSHA256Hash(normalized);
    }

    public static String requestHash(Object... parts) {
        String canonical = Arrays.stream(parts)
                .map(part -> part == null ? "" : part.toString().trim())
                .collect(Collectors.joining("\u001f"));
        return HashUtil.generateSHA256Hash(canonical);
    }
}
