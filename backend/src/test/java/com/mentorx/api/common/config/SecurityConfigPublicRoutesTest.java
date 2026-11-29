package com.mentorx.api.common.config;

import com.mentorx.api.common.security.JwtAuthFilter;
import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.RateLimitGuard;
import com.mentorx.api.feature.system.config.FileStorageProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigPublicRoutesTest.RouteProbeController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        PaginationProperties.class,
        RateLimitProperties.class,
        FileStorageProperties.class,
        SecurityConfigPublicRoutesTest.RouteProbeController.class
})
@TestPropertySource(properties = {
        "app.cors.allowed-origins=http://localhost:5173",
        "app.cors.allowed-methods=GET,POST,PUT,PATCH,DELETE,OPTIONS",
        "app.cors.allowed-headers=Authorization,Content-Type",
        "app.cors.allow-credentials=true",
        "app.file.upload-dir=target/test-uploads"
})
class SecurityConfigPublicRoutesTest {

    private static final String UUID_VALUE = "00000000-0000-0000-0000-000000000001";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private RateLimitGuard rateLimitGuard;

    @MockBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void permitsOnlyExplicitPublicMarketplaceReads() throws Exception {
        mockMvc.perform(get("/api/jobs")).andExpect(status().isOk());
        mockMvc.perform(get("/api/jobs/" + UUID_VALUE)).andExpect(status().isOk());
        mockMvc.perform(get("/api/courses/published")).andExpect(status().isOk());
        mockMvc.perform(get("/api/courses/" + UUID_VALUE)).andExpect(status().isOk());
        mockMvc.perform(get("/api/mentors/" + UUID_VALUE + "/profile")).andExpect(status().isOk());
        mockMvc.perform(get("/api/mentors/statistics/approved")).andExpect(status().isOk());
        mockMvc.perform(get("/api/reviews/target/MENTOR/" + UUID_VALUE)).andExpect(status().isOk());
        mockMvc.perform(get("/api/reviews/target/MENTOR/" + UUID_VALUE + "/summary")).andExpect(status().isOk());
        mockMvc.perform(get("/api/system/categories/active")).andExpect(status().isOk());
        mockMvc.perform(get("/api/system/platform-settings/public/mentor-badges")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/course-sections/course/" + UUID_VALUE + "/published")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/course-lessons/course/" + UUID_VALUE + "/free-preview")).andExpect(status().isOk());
    }

    @Test
    void rejectsAnonymousMarketplaceMutationsAndPrivateReads() throws Exception {
        mockMvc.perform(post("/api/jobs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/jobs/client/" + UUID_VALUE)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/courses")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/courses/admin/all")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/mentors/apply")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mentors/saved")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reviews/" + UUID_VALUE)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reviews/reviewer/" + UUID_VALUE)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reviews/eligibility/mentor/" + UUID_VALUE)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/system/platform-settings/list")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/course-lessons/course/" + UUID_VALUE)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/course-enrollments/course/" + UUID_VALUE + "/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void authMatcherDoesNotExposeSensitiveFutureOrAccountRoutes() throws Exception {
        mockMvc.perform(post("/api/auth/login")).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/change-password")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/2fa/disable")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/future-endpoint")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyPayosPaymentCallbacksRemainPublic() throws Exception {
        mockMvc.perform(get("/api/v1/payment/payos/return")).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/payment/payos/webhook")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/payment/vnpay/return")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/payment/momo/callback")).andExpect(status().isUnauthorized());
    }

    @RestController
    public static class RouteProbeController {

        @GetMapping({
                "/api/jobs",
                "/api/jobs/{id}",
                "/api/jobs/client/{id}",
                "/api/courses/published",
                "/api/courses/{id}",
                "/api/courses/admin/all",
                "/api/v1/payment/payos/return",
                "/api/mentors/{id}/profile",
                "/api/mentors/statistics/approved",
                "/api/mentors/saved",
                "/api/reviews/{id}",
                "/api/reviews/target/{targetType}/{id}",
                "/api/reviews/target/{targetType}/{id}/summary",
                "/api/reviews/reviewer/{id}",
                "/api/reviews/eligibility/mentor/{id}",
                "/api/system/categories/active",
                "/api/system/platform-settings/public/mentor-badges",
                "/api/system/platform-settings/list",
                "/api/v1/course-sections/course/{id}/published",
                "/api/v1/course-lessons/course/{id}",
                "/api/v1/course-lessons/course/{id}/free-preview",
                "/api/v1/course-enrollments/course/{id}/stats"
        })
        String readProbe() {
            return "ok";
        }

        @PostMapping({
                "/api/jobs",
                "/api/courses",
                "/api/mentors/apply",
                "/api/v1/payment/payos/webhook",
                "/api/auth/login",
                "/api/auth/change-password",
                "/api/auth/2fa/disable",
                "/api/auth/future-endpoint"
        })
        String writeProbe() {
            return "ok";
        }
    }
}
