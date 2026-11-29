package com.mentorx.api.common.web;

import com.mentorx.api.common.config.PaginationProperties;
import com.mentorx.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaginationLimitInterceptorTest {

    private PaginationLimitInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new PaginationLimitInterceptor(new PaginationProperties());
    }

    @Test
    void acceptsPublicPageAtConfiguredLimit() {
        MockHttpServletRequest request = request("/api/jobs", "0", "50");

        assertThatCode(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsOversizedPublicPage() {
        MockHttpServletRequest request = request("/api/mentors", "0", "51");

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getMessage()).contains("between 1 and 50"));
    }

    @Test
    void acceptsInternalPageUpToGlobalLimit() {
        MockHttpServletRequest request = request("/api/admin/users", "1", "100");

        assertThatCode(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsNegativePageAndNonNumericSize() {
        assertThatThrownBy(() -> interceptor.preHandle(
                request("/api/jobs", "-1", "20"),
                new MockHttpServletResponse(),
                new Object()
        )).isInstanceOf(AppException.class);

        assertThatThrownBy(() -> interceptor.preHandle(
                request("/api/jobs", "0", "all"),
                new MockHttpServletResponse(),
                new Object()
        )).isInstanceOf(AppException.class);
    }

    private MockHttpServletRequest request(String path, String page, String size) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setParameter("page", page);
        request.setParameter("size", size);
        return request;
    }
}
