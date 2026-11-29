package com.mentorx.api.feature.matching.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.feed.dto.response.MentorMatchScoreBreakdownResponse;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationResponse;
import com.mentorx.api.feature.feed.service.MentorRecommendationService;
import com.mentorx.api.feature.matching.entity.MentorMatchScore;
import com.mentorx.api.feature.matching.mapper.MatchingMapper;
import com.mentorx.api.feature.matching.repository.MentorMatchScoreRepository;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MentorMatchScoreServiceImplSecurityTest {

    private MentorMatchScoreRepository scoreRepository;
    private UserRepository userRepository;
    private MentorProfileRepository mentorProfileRepository;
    private MatchingMapper matchingMapper;
    private MentorRecommendationService recommendationService;
    private MentorModeAccessService accessService;
    private MentorMatchScoreServiceImpl service;

    @BeforeEach
    void setUp() {
        scoreRepository = mock(MentorMatchScoreRepository.class);
        userRepository = mock(UserRepository.class);
        mentorProfileRepository = mock(MentorProfileRepository.class);
        matchingMapper = mock(MatchingMapper.class);
        recommendationService = mock(MentorRecommendationService.class);
        accessService = mock(MentorModeAccessService.class);
        service = new MentorMatchScoreServiceImpl(
                scoreRepository,
                userRepository,
                mentorProfileRepository,
                matchingMapper,
                recommendationService,
                accessService);
    }

    @Test
    void getByIdRejectsUnrelatedAuthenticatedUser() {
        UUID ownerId = UUID.randomUUID();
        UUID scoreId = UUID.randomUUID();
        MentorMatchScore score = score(ownerId, UUID.randomUUID());
        when(scoreRepository.findById(scoreId)).thenReturn(Optional.of(score));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception =
                assertThrows(AppException.class, () -> service.getById(scoreId));

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(matchingMapper, never()).toMentorMatchScoreResponse(any());
    }

    @Test
    void markAsShownRejectsUnrelatedUserWithoutMutation() {
        UUID ownerId = UUID.randomUUID();
        UUID scoreId = UUID.randomUUID();
        MentorMatchScore score = score(ownerId, UUID.randomUUID());
        when(scoreRepository.findById(scoreId)).thenReturn(Optional.of(score));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        assertThrows(AppException.class, () -> service.markAsShown(scoreId));

        verify(scoreRepository, never()).save(any());
    }

    @Test
    void computePersistsCanonicalRecommendationInsteadOfPlaceholder() {
        UUID userId = UUID.randomUUID();
        UUID mentorProfileId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        MentorProfile mentor = MentorProfile.builder().user(new User()).build();
        mentor.setId(mentorProfileId);
        MentorRecommendationResponse recommendation = MentorRecommendationResponse.builder()
                .matchScore(new BigDecimal("82.50"))
                .scoreBreakdown(MentorMatchScoreBreakdownResponse.builder()
                        .domain(new BigDecimal("30.00"))
                        .skills(new BigDecimal("17.50"))
                        .language(new BigDecimal("10.00"))
                        .availability(new BigDecimal("10.00"))
                        .quality(new BigDecimal("15.00"))
                        .build())
                .algorithmVersion("mentor-profile-v1")
                .build();

        when(accessService.isCurrentUserAdminOrModerator()).thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(mentorProfileRepository.findById(mentorProfileId)).thenReturn(Optional.of(mentor));
        when(recommendationService.calculateMentorMatch(userId, mentorProfileId))
                .thenReturn(recommendation);
        when(scoreRepository.findByUserIdAndMentorProfileId(userId, mentorProfileId))
                .thenReturn(Optional.empty());

        service.computeMatchScore(userId, mentorProfileId);

        verify(scoreRepository).save(any(MentorMatchScore.class));
        org.mockito.ArgumentCaptor<MentorMatchScore> captor =
                org.mockito.ArgumentCaptor.forClass(MentorMatchScore.class);
        verify(scoreRepository).save(captor.capture());
        assertEquals(new BigDecimal("0.8250"), captor.getValue().getMatchScore());
        assertEquals("mentor-profile-v1", captor.getValue().getAlgorithmVersion());
    }

    private MentorMatchScore score(UUID ownerId, UUID mentorProfileId) {
        User owner = new User();
        owner.setId(ownerId);
        MentorProfile mentor = MentorProfile.builder().user(new User()).build();
        mentor.setId(mentorProfileId);
        MentorMatchScore score = new MentorMatchScore();
        score.setUser(owner);
        score.setMentorProfile(mentor);
        score.setIsShown(false);
        score.setShowCount(0);
        return score;
    }
}
