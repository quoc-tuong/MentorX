package com.mentorx.api.common.web;

import com.mentorx.api.common.config.RateLimitProperties;
import com.mentorx.api.common.security.RateLimitGuard;
import com.mentorx.api.common.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimitProperties properties;
    private final RateLimitGuard guard;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        String path = request.getRequestURI();

        for (Map.Entry<String, RateLimitProperties.Policy> entry : properties.getPolicies().entrySet()) {
            RateLimitProperties.Policy policy = entry.getValue();
            if (!policy.isEnabled() || policy.getPath() == null || policy.getPath().isBlank()) {
                continue;
            }
            if (!policy.getMethods().isEmpty() && !policy.getMethods().contains(method)) {
                continue;
            }
            if (!pathMatcher.match(policy.getPath(), path)) {
                continue;
            }
            guard.consume(entry.getKey(), resolveIdentity(policy.getKeyType(), request));
        }
        return true;
    }

    private String resolveIdentity(RateLimitProperties.KeyType keyType, HttpServletRequest request) {
        UUID userId = SecurityUtils.getCurrentUserIdOrNull();
        if (keyType != RateLimitProperties.KeyType.IP && userId != null) {
            return "user:" + userId;
        }
        return "ip:" + request.getRemoteAddr();
    }
}
