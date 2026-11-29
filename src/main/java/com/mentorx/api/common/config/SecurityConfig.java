package com.mentorx.api.common.config;

import com.mentorx.api.common.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${app.cors.allowed-methods}")
    private String allowedMethods;

    @Value("${app.cors.allowed-headers}")
    private String allowedHeaders;

    @Value("${app.cors.allow-credentials}")
    private boolean allowCredentials;

    @Value("${app.security.csp-connect-src:'self' https: wss:}")
    private String cspConnectSrc;

    @Value("${app.security.csp-img-src:'self' data: blob: https:}")
    private String cspImgSrc;

    @Value("${app.security.csp-media-src:'self' blob: https:}")
    private String cspMediaSrc;

    private static final String[] PUBLIC_URLS = {
        "/api/v1/payment/payos/return",
        "/api/v1/payment/payos/webhook",
        "/oauth2/**",
        "/swagger-ui/**",
        "/v3/api-docs/**",
        "/swagger-ui.html",
        "/api-docs/**",
        "/actuator/health",
        "/error",
        "/ws/**",
        "/uploads/public/**",
        "/api/v1/legal/**"
    };

    private static final String[] PUBLIC_POST_URLS = {
        "/api/auth/register",
        "/api/auth/login",
        "/api/auth/google",
        "/api/auth/github",
        "/api/auth/refresh",
        "/api/auth/logout",
        "/api/auth/forgot-password",
        "/api/auth/reset-password",
        "/api/auth/send-verification",
        "/api/auth/verify-email",
        "/api/v1/analytics/views"
    };

    private static final String[] PUBLIC_GET_URLS = {
        "/api/jobs",
        "/api/jobs/{jobId}",
        "/api/jobs/status/{status}",
        "/api/courses/{courseId}",
        "/api/courses/published",
        "/api/mentors",
        "/api/mentors/{userId}/profile",
        "/api/mentors/search",
        "/api/mentors/search/text",
        "/api/mentors/featured",
        "/api/mentors/top-rated",
        "/api/mentors/statistics/approved",
        "/api/mentors/{userId}/packages/active",
        "/api/mentors/{userId}/courses/published",
        "/api/mentors/{userId}/availability/week",
        "/api/mentors/{userId}/blocked-dates",
        "/api/mentors/{userId}/profile-assets",
        "/api/reviews/target/{targetType}/{targetId}",
        "/api/reviews/target/{targetType}/{targetId}/summary",
        "/api/system/categories/active",
        "/api/system/skills/active",
        "/api/system/platform-settings/public/mentor-badges",
        "/api/blogs/**",
        "/api/v1/blogs/**",
        "/api/v1/feed/**",
        "/api/v1/course-sections/course/{courseId}/published",
        "/api/v1/course-lessons/course/{courseId}/free-preview",
        "/api/v1/course-lessons/course/{courseId}/outline",
        "/api/v1/analytics/views/count",
        "/api/v1/course-documents/lessons/{lessonId}/preview",
        "/api/v1/course-quizzes/lessons/{lessonId}/questions"
    };

    @Bean
    public RoleHierarchy roleHierarchy() {
        RoleHierarchyImpl roleHierarchy = new RoleHierarchyImpl();
        String hierarchy = "ROLE_SUPER_ADMIN > ROLE_ADMIN \n ROLE_ADMIN > ROLE_MODERATOR";
        roleHierarchy.setHierarchy(hierarchy);
        return roleHierarchy;
    }

    @Bean
    static MethodSecurityExpressionHandler methodSecurityExpressionHandler(RoleHierarchy roleHierarchy) {
        DefaultMethodSecurityExpressionHandler expressionHandler = new DefaultMethodSecurityExpressionHandler();
        expressionHandler.setRoleHierarchy(roleHierarchy);
        return expressionHandler;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; " +
                    "img-src " + cspImgSrc + "; media-src " + cspMediaSrc + "; font-src 'self' data: https:; " +
                    "connect-src " + cspConnectSrc + "; frame-src https://accounts.google.com; " +
                    "object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'"))
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .permissionsPolicy(policy -> policy.policy("camera=(), microphone=(), geolocation=()")))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) -> 
                    response.sendError(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED, authException.getMessage())
                )
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(PUBLIC_URLS).permitAll()
                .requestMatchers(HttpMethod.POST, PUBLIC_POST_URLS).permitAll()
                .requestMatchers(HttpMethod.GET, PUBLIC_GET_URLS).permitAll()
                .requestMatchers("/api/moderator/**").hasAnyRole("MODERATOR", "ADMIN", "SUPER_ADMIN")
                .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        var origins = Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList();
        if (allowCredentials && origins.stream().anyMatch(origin -> "*".equals(origin))) {
            throw new IllegalStateException("Wildcard CORS origins cannot be used with credentials");
        }
        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(Arrays.asList(allowedMethods.split(",")));
        configuration.setAllowedHeaders(Arrays.stream(allowedHeaders.split(",")).map(String::trim).toList());
        configuration.setExposedHeaders(Arrays.asList(
            "Access-Control-Allow-Origin",
            "Access-Control-Allow-Credentials",
            "Content-Disposition"
        ));
        configuration.setAllowCredentials(allowCredentials);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
