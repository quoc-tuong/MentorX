package com.mentorx.api.common.web;

import com.mentorx.api.common.config.PaginationProperties;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class PaginationLimitInterceptor implements HandlerInterceptor {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final PaginationProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        validatePage(request.getParameter("page"));
        validateSize(request.getRequestURI(), request.getParameter("size"));
        return true;
    }

    private void validatePage(String rawPage) {
        if (rawPage == null) {
            return;
        }

        int page = parseInteger(rawPage, "page");
        if (page < 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Page must be zero or greater");
        }
    }

    private void validateSize(String requestPath, String rawSize) {
        if (rawSize == null) {
            return;
        }

        int size = parseInteger(rawSize, "size");
        int maxSize = isPublicPath(requestPath)
                ? properties.getPublicMaxPageSize()
                : properties.getMaxPageSize();
        if (size < 1 || size > maxSize) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "Page size must be between 1 and " + maxSize
            );
        }
    }

    private int parseInteger(String value, String parameterName) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "Query parameter '" + parameterName + "' must be an integer",
                    ex
            );
        }
    }

    private boolean isPublicPath(String requestPath) {
        return properties.getPublicPathPatterns().stream()
                .anyMatch(pattern -> PATH_MATCHER.match(pattern, requestPath));
    }
}
