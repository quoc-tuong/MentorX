package com.mentorx.api.common.config;

import org.springframework.context.annotation.Configuration;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.messaging.simp.config.ChannelRegistration;
import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.CustomUserDetails;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseRepository;
import java.util.UUID;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins.split(","))
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authorization = accessor.getFirstNativeHeader("Authorization");
                    if (authorization == null || !authorization.startsWith("Bearer ")) {
                        throw new org.springframework.security.access.AccessDeniedException("WebSocket authentication required");
                    }
                    String token = authorization.substring(7);
                    UserDetails details = userDetailsService.loadUserByUsername(jwtUtil.extractUsername(token));
                    if (!jwtUtil.validateAccessToken(token, details)) {
                        throw new org.springframework.security.access.AccessDeniedException("Invalid WebSocket access token");
                    }
                    accessor.setUser(new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
                }
                if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    authorizeCourseSubscription(accessor);
                }
                return message;
            }
        });
    }

    private void authorizeCourseSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null || !destination.startsWith("/topic/course-qa/")) {
            throw new org.springframework.security.access.AccessDeniedException("Subscription destination is not allowed");
        }
        if (!(accessor.getUser() instanceof UsernamePasswordAuthenticationToken authentication)
                || !(authentication.getPrincipal() instanceof CustomUserDetails details)) {
            throw new org.springframework.security.access.AccessDeniedException("WebSocket authentication required");
        }
        UUID courseId;
        try {
            courseId = UUID.fromString(destination.substring("/topic/course-qa/".length()));
        } catch (IllegalArgumentException e) {
            throw new org.springframework.security.access.AccessDeniedException("Invalid course destination");
        }
        boolean admin = details.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean instructor = courseRepository.findById(courseId)
                .map(course -> course.getInstructor().getId().equals(details.getUserId()))
                .orElse(false);
        boolean enrolled = enrollmentRepository.existsByCourseIdAndStudentId(courseId, details.getUserId());
        if (!admin && !instructor && !enrolled) {
            throw new org.springframework.security.access.AccessDeniedException("Course access is required");
        }
    }
}
