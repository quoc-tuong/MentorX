package com.mentorx.api.feature.feed.controller;

import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.RateLimitGuard;
import com.mentorx.api.common.config.PaginationProperties;
import com.mentorx.api.common.config.RateLimitProperties;
import com.mentorx.api.feature.feed.service.CourseRecommendationService;
import com.mentorx.api.feature.feed.service.JobRecommendationService;
import com.mentorx.api.feature.feed.service.MentorRecommendationService;
import com.mentorx.api.feature.system.config.FileStorageProperties;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FeedController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({FileStorageProperties.class, PaginationProperties.class, RateLimitProperties.class})
@TestPropertySource(properties = "app.file.upload-dir=target/test-uploads")
class FeedControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MentorRecommendationService mentorRecommendationService;

    @MockBean
    private CourseRecommendationService courseRecommendationService;

    @MockBean
    private JobRecommendationService jobRecommendationService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private RateLimitGuard rateLimitGuard;

    @Test
    void anonymousMentorRecommendationRequestReturnsHonestEmptyResult() throws Exception {
        mockMvc.perform(get("/api/v1/feed/mentors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());

        verify(mentorRecommendationService, never()).getRecommendedMentors(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void mentorRecommendationLimitOutsideContractReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/feed/mentors").param("limit", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("One or more request parameters are outside the allowed range."));
    }
}
