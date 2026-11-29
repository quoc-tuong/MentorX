package com.mentorx.api.feature.feed.service.impl;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.SupportedLanguage;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationConfidence;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationReason;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationResponse;
import com.mentorx.api.feature.matching.entity.UserInterestProfile;
import com.mentorx.api.feature.matching.repository.UserInterestProfileRepository;
import com.mentorx.api.feature.mentor.repository.MentorAvailabilityRepository;
import com.mentorx.api.feature.system.entity.Category;
import com.mentorx.api.feature.system.entity.Skill;
import com.mentorx.api.feature.system.entity.UserSkill;
import com.mentorx.api.feature.system.repository.CategoryRepository;
import com.mentorx.api.feature.system.repository.UserSkillRepository;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MentorRecommendationServiceImplTest {

    private static final UUID LEARNER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MENTOR_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID MENTOR_PROFILE_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000003");

    private MentorProfileRepository mentorProfileRepository;
    private UserRepository userRepository;
    private UserInterestProfileRepository interestRepository;
    private UserSkillRepository userSkillRepository;
    private CategoryRepository categoryRepository;
    private MentorAvailabilityRepository availabilityRepository;
    private MentorRecommendationServiceImpl service;
    private User learner;

    @BeforeEach
    void setUp() {
        mentorProfileRepository = mock(MentorProfileRepository.class);
        userRepository = mock(UserRepository.class);
        interestRepository = mock(UserInterestProfileRepository.class);
        userSkillRepository = mock(UserSkillRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        availabilityRepository = mock(MentorAvailabilityRepository.class);
        service = new MentorRecommendationServiceImpl(
                mentorProfileRepository,
                userRepository,
                interestRepository,
                userSkillRepository,
                categoryRepository,
                availabilityRepository);

        learner = user(LEARNER_ID, MentorStatus.NONE, UserStatus.ACTIVE, SupportedLanguage.en);
        when(userRepository.findById(LEARNER_ID)).thenReturn(Optional.of(learner));
        when(interestRepository.findByUserIdOrderByInterestScoreDesc(LEARNER_ID))
                .thenReturn(List.of());
        when(userSkillRepository.findByUserId(LEARNER_ID)).thenReturn(List.of());
    }

    @Test
    void ranksEligibleMentorUsingLearnerLanguageAndActualMatchingSkills() {
        Category category = Category.builder()
                .id(11)
                .slug("backend")
                .labelEn("Backend")
                .labelVi("Backend")
                .build();
        UserInterestProfile interest = new UserInterestProfile();
        interest.setCategory(category);
        Skill springBoot = Skill.builder()
                .id(21)
                .slug("spring-boot")
                .labelEn("Spring Boot")
                .labelVi("Spring Boot")
                .build();
        UserSkill learnerSkill = UserSkill.builder()
                .userId(LEARNER_ID)
                .skillId(springBoot.getId())
                .skill(springBoot)
                .build();
        MentorProfile mentor = mentorProfile(
                List.of("Spring Boot", "Docker"),
                List.of("English"),
                "Backend");

        when(interestRepository.findByUserIdOrderByInterestScoreDesc(LEARNER_ID))
                .thenReturn(List.of(interest));
        when(categoryRepository.findAllById(List.of(category.getId())))
                .thenReturn(List.of(category));
        when(userSkillRepository.findByUserId(LEARNER_ID)).thenReturn(List.of(learnerSkill));
        when(mentorProfileRepository.findRecommendationCandidates(
                eq(MentorStatus.APPROVED),
                eq(UserStatus.ACTIVE),
                eq(LEARNER_ID),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mentor)));
        when(availabilityRepository.findActiveMentorProfileIds(List.of(MENTOR_PROFILE_ID)))
                .thenReturn(List.of(MENTOR_PROFILE_ID));

        MentorRecommendationResponse result =
                service.getRecommendedMentors(LEARNER_ID, 10).getFirst();

        assertTrue(result.getPersonalized());
        assertEquals(MentorRecommendationConfidence.HIGH, result.getConfidence());
        assertEquals(List.of("spring boot"), result.getMatchingSkills());
        assertTrue(result.getReasonCodes().contains(MentorRecommendationReason.SKILL_MATCH));
        assertTrue(result.getReasonCodes().contains(MentorRecommendationReason.DOMAIN_MATCH));
        assertTrue(result.getReasonCodes().contains(MentorRecommendationReason.LANGUAGE_MATCH));
        assertTrue(result.getReasonCodes().contains(MentorRecommendationReason.AVAILABLE_SCHEDULE));
        assertEquals(new BigDecimal("10.00"), result.getScoreBreakdown().language());
        assertEquals(MentorRecommendationServiceImpl.ALGORITHM_VERSION, result.getAlgorithmVersion());
        verify(userSkillRepository, never()).findByUserIdIn(any());
    }

    @Test
    void profileFallbackIsExplicitlyNotPersonalized() {
        MentorProfile mentor = mentorProfile(List.of("Docker"), List.of("Vietnamese"), "DevOps");
        when(mentorProfileRepository.findRecommendationCandidates(
                eq(MentorStatus.APPROVED),
                eq(UserStatus.ACTIVE),
                eq(LEARNER_ID),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mentor)));
        when(availabilityRepository.findActiveMentorProfileIds(List.of(MENTOR_PROFILE_ID)))
                .thenReturn(List.of());

        MentorRecommendationResponse result =
                service.getRecommendedMentors(LEARNER_ID, 10).getFirst();

        assertFalse(result.getPersonalized());
        assertEquals(MentorRecommendationConfidence.LOW, result.getConfidence());
        assertTrue(result.getMatchingSkills().isEmpty());
        assertFalse(result.getReasonCodes().contains(MentorRecommendationReason.SKILL_MATCH));
    }

    @Test
    void calculateMatchRejectsInactiveMentorBeforeReadingAvailability() {
        MentorProfile mentor = mentorProfile(List.of("Spring Boot"), List.of("English"), "Backend");
        mentor.getUser().setStatus(UserStatus.SUSPENDED);
        when(mentorProfileRepository.findById(MENTOR_PROFILE_ID)).thenReturn(Optional.of(mentor));

        MentorRecommendationResponse result =
                service.calculateMentorMatch(LEARNER_ID, MENTOR_PROFILE_ID);

        assertNull(result);
        verify(availabilityRepository, never())
                .existsByMentorProfileIdAndIsActiveTrue(MENTOR_PROFILE_ID);
    }

    private MentorProfile mentorProfile(
            List<String> skills,
            List<String> languages,
            String primaryDomain
    ) {
        User mentorUser = user(
                MENTOR_USER_ID,
                MentorStatus.APPROVED,
                UserStatus.ACTIVE,
                SupportedLanguage.vi);
        mentorUser.setProfileIsPublic(true);
        MentorProfile mentor = MentorProfile.builder()
                .user(mentorUser)
                .headline("Backend mentor")
                .hourlyRateMxc(new BigDecimal("50"))
                .yearsOfExperience((short) 8)
                .skills(skills)
                .languages(languages)
                .primaryDomain(primaryDomain)
                .averageRating(new BigDecimal("4.80"))
                .totalReviews(10)
                .totalJobsDone(12)
                .successRate(new BigDecimal("95"))
                .isFeatured(false)
                .build();
        mentor.setId(MENTOR_PROFILE_ID);
        return mentor;
    }

    private User user(
            UUID id,
            MentorStatus mentorStatus,
            UserStatus status,
            SupportedLanguage language
    ) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test user");
        user.setMentorStatus(mentorStatus);
        user.setStatus(status);
        user.setPreferredLanguage(language);
        user.setProfileIsPublic(true);
        return user;
    }
}
