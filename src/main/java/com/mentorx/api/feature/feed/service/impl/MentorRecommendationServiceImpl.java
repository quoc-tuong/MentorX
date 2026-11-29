package com.mentorx.api.feature.feed.service.impl;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.SupportedLanguage;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.feed.dto.response.MentorMatchScoreBreakdownResponse;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationConfidence;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationReason;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationResponse;
import com.mentorx.api.feature.feed.service.MentorRecommendationService;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MentorRecommendationServiceImpl implements MentorRecommendationService {

    static final String ALGORITHM_VERSION = "mentor-profile-v1";
    static final int MAX_LIMIT = 50;

    private static final int DEFAULT_LIMIT = 10;
    private static final int CANDIDATE_LIMIT = 100;
    private static final BigDecimal MIN_PERSONALIZED_SCORE = new BigDecimal("30.00");
    private static final BigDecimal DOMAIN_MAX = new BigDecimal("30");
    private static final BigDecimal SKILLS_MAX = new BigDecimal("35");
    private static final BigDecimal LANGUAGE_MAX = new BigDecimal("10");
    private static final BigDecimal AVAILABILITY_MAX = new BigDecimal("10");
    private static final BigDecimal QUALITY_MAX = new BigDecimal("15");

    private final MentorProfileRepository mentorProfileRepository;
    private final UserRepository userRepository;
    private final UserInterestProfileRepository userInterestProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final CategoryRepository categoryRepository;
    private final MentorAvailabilityRepository mentorAvailabilityRepository;

    @Override
    public List<MentorRecommendationResponse> getRecommendedMentors(UUID userId, int limit) {
        User learner = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        int normalizedLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        RecommendationContext context = buildContext(learner);

        Pageable candidatePage = PageRequest.of(
                0,
                CANDIDATE_LIMIT,
                Sort.by(Sort.Order.desc("averageRating"), Sort.Order.desc("totalReviews")));
        List<MentorProfile> candidates = mentorProfileRepository.findRecommendationCandidates(
                        MentorStatus.APPROVED,
                        UserStatus.ACTIVE,
                        userId,
                        candidatePage)
                .getContent();

        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<UUID> availableMentorIds = new HashSet<>(
                mentorAvailabilityRepository.findActiveMentorProfileIds(
                        candidates.stream().map(MentorProfile::getId).toList()));
        Map<UUID, Set<String>> fallbackSkills = loadFallbackSkills(candidates);

        List<MentorRecommendationResponse> ranked = candidates.stream()
                .map(mentor -> scoreMentor(
                        mentor,
                        context,
                        availableMentorIds.contains(mentor.getId()),
                        fallbackSkills.getOrDefault(mentor.getUser().getId(), Collections.emptySet())))
                .sorted(recommendationComparator())
                .toList();

        List<MentorRecommendationResponse> personalized = ranked.stream()
                .filter(item -> Boolean.TRUE.equals(item.getPersonalized()))
                .filter(item -> item.getMatchScore().compareTo(MIN_PERSONALIZED_SCORE) >= 0)
                .limit(normalizedLimit)
                .toList();

        if (!personalized.isEmpty()) {
            return personalized;
        }

        return ranked.stream()
                .map(this::asProfileSuggestion)
                .sorted(profileSuggestionComparator())
                .limit(normalizedLimit)
                .toList();
    }

    @Override
    public List<MentorRecommendationResponse> getRecommendedMentors(UUID userId) {
        return getRecommendedMentors(userId, DEFAULT_LIMIT);
    }

    @Override
    public MentorRecommendationResponse calculateMentorMatch(UUID userId, UUID mentorId) {
        User learner = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        MentorProfile mentor = mentorProfileRepository.findById(mentorId).orElse(null);
        if (!isEligible(mentor, userId)) {
            return null;
        }

        Set<String> fallbackSkills = loadFallbackSkills(List.of(mentor))
                .getOrDefault(mentor.getUser().getId(), Collections.emptySet());
        boolean hasActiveAvailability =
                mentorAvailabilityRepository.existsByMentorProfileIdAndIsActiveTrue(mentor.getId());
        return scoreMentor(mentor, buildContext(learner), hasActiveAvailability, fallbackSkills);
    }

    private RecommendationContext buildContext(User learner) {
        Set<String> interestedDomains = getInterestedDomainNames(learner.getId());
        Set<String> learnerSkills = getUserSkills(learner.getId());
        MentorRecommendationConfidence confidence;
        if (!interestedDomains.isEmpty() && !learnerSkills.isEmpty()) {
            confidence = MentorRecommendationConfidence.HIGH;
        } else if (!interestedDomains.isEmpty() || !learnerSkills.isEmpty()) {
            confidence = MentorRecommendationConfidence.MEDIUM;
        } else {
            confidence = MentorRecommendationConfidence.LOW;
        }
        return new RecommendationContext(
                interestedDomains,
                learnerSkills,
                learner.getPreferredLanguage(),
                confidence);
    }

    private MentorRecommendationResponse scoreMentor(
            MentorProfile mentor,
            RecommendationContext context,
            boolean hasActiveAvailability,
            Set<String> fallbackSkills
    ) {
        User mentorUser = mentor.getUser();
        Set<String> mentorSkills = normalizeValues(mentor.getSkills());
        if (mentorSkills.isEmpty()) {
            mentorSkills = fallbackSkills;
        }

        List<String> matchingSkills = mentorSkills.stream()
                .filter(context.skills()::contains)
                .sorted()
                .toList();
        boolean domainMatch = matchesDomain(mentor.getPrimaryDomain(), context.domains());
        boolean languageMatch = matchesLanguage(mentor.getLanguages(), context.preferredLanguage());

        BigDecimal domainScore = domainMatch ? DOMAIN_MAX : BigDecimal.ZERO;
        BigDecimal skillScore = calculateSkillScore(context.skills(), matchingSkills.size());
        BigDecimal languageScore = languageMatch ? LANGUAGE_MAX : BigDecimal.ZERO;
        BigDecimal availabilityScore = hasActiveAvailability ? AVAILABILITY_MAX : BigDecimal.ZERO;
        BigDecimal qualityScore = calculateQualityScore(mentor);
        BigDecimal totalScore = domainScore
                .add(skillScore)
                .add(languageScore)
                .add(availabilityScore)
                .add(qualityScore)
                .min(new BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_UP);

        boolean personalized = domainMatch || !matchingSkills.isEmpty();
        List<MentorRecommendationReason> reasons = buildReasons(
                mentor,
                domainMatch,
                matchingSkills,
                languageMatch,
                hasActiveAvailability);
        String primaryDomain = normalizeValue(mentor.getPrimaryDomain());

        return MentorRecommendationResponse.builder()
                .mentorId(mentor.getId())
                .userId(mentorUser.getId())
                .fullName(mentorUser.getFullName())
                .displayName(mentorUser.getDisplayName())
                .avatarUrl(mentorUser.getAvatarUrl())
                .headline(mentor.getHeadline())
                .hourlyRateMxc(mentor.getHourlyRateMxc())
                .yearsOfExperience(mentor.getYearsOfExperience())
                .averageRating(defaultDecimal(mentor.getAverageRating()))
                .totalReviews(defaultInteger(mentor.getTotalReviews()))
                .totalJobsDone(defaultInteger(mentor.getTotalJobsDone()))
                .successRate(defaultDecimal(mentor.getSuccessRate()))
                .availability(mentor.getAvailability())
                .responseTimeHours(mentor.getResponseTimeHours() == null
                        ? null
                        : mentor.getResponseTimeHours().intValue())
                .skills(new ArrayList<>(mentorSkills.stream().sorted().toList()))
                .matchingSkills(matchingSkills)
                .categories(primaryDomain.isBlank()
                        ? Collections.emptyList()
                        : List.of(mentor.getPrimaryDomain()))
                .matchScore(totalScore)
                .scoreBreakdown(MentorMatchScoreBreakdownResponse.builder()
                        .domain(domainScore.setScale(2))
                        .skills(skillScore.setScale(2))
                        .language(languageScore.setScale(2))
                        .availability(availabilityScore.setScale(2))
                        .quality(qualityScore.setScale(2))
                        .build())
                .reasonCodes(reasons)
                .confidence(personalized
                        ? context.confidence()
                        : MentorRecommendationConfidence.LOW)
                .algorithmVersion(ALGORITHM_VERSION)
                .personalized(personalized)
                .isFeatured(Boolean.TRUE.equals(mentor.getIsFeatured()))
                .isAvailable(hasActiveAvailability)
                .build();
    }

    private MentorRecommendationResponse asProfileSuggestion(MentorRecommendationResponse item) {
        item.setPersonalized(false);
        item.setConfidence(MentorRecommendationConfidence.LOW);
        if (item.getReasonCodes().stream().noneMatch(this::isQualityReason)) {
            item.setReasonCodes(List.of(MentorRecommendationReason.PROFILE_QUALITY));
        }
        return item;
    }

    private boolean isQualityReason(MentorRecommendationReason reason) {
        return reason == MentorRecommendationReason.STRONG_RATING
                || reason == MentorRecommendationReason.PROVEN_TRACK_RECORD
                || reason == MentorRecommendationReason.AVAILABLE_SCHEDULE;
    }

    private List<MentorRecommendationReason> buildReasons(
            MentorProfile mentor,
            boolean domainMatch,
            Collection<String> matchingSkills,
            boolean languageMatch,
            boolean hasActiveAvailability
    ) {
        Set<MentorRecommendationReason> reasons = new LinkedHashSet<>();
        if (!matchingSkills.isEmpty()) {
            reasons.add(MentorRecommendationReason.SKILL_MATCH);
        }
        if (domainMatch) {
            reasons.add(MentorRecommendationReason.DOMAIN_MATCH);
        }
        if (languageMatch) {
            reasons.add(MentorRecommendationReason.LANGUAGE_MATCH);
        }
        if (hasActiveAvailability) {
            reasons.add(MentorRecommendationReason.AVAILABLE_SCHEDULE);
        }
        if (defaultInteger(mentor.getTotalReviews()) >= 3
                && defaultDecimal(mentor.getAverageRating()).compareTo(new BigDecimal("4.0")) >= 0) {
            reasons.add(MentorRecommendationReason.STRONG_RATING);
        }
        if (defaultInteger(mentor.getTotalJobsDone()) >= 5) {
            reasons.add(MentorRecommendationReason.PROVEN_TRACK_RECORD);
        }
        if (reasons.isEmpty()) {
            reasons.add(MentorRecommendationReason.PROFILE_QUALITY);
        }
        return List.copyOf(reasons);
    }

    private BigDecimal calculateSkillScore(Set<String> learnerSkills, int matchingSkillCount) {
        if (learnerSkills.isEmpty() || matchingSkillCount == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(matchingSkillCount)
                .divide(BigDecimal.valueOf(learnerSkills.size()), 6, RoundingMode.HALF_UP)
                .multiply(SKILLS_MAX)
                .min(SKILLS_MAX)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateQualityScore(MentorProfile mentor) {
        BigDecimal rating = defaultDecimal(mentor.getAverageRating())
                .max(BigDecimal.ZERO)
                .min(new BigDecimal("5"));
        int reviews = Math.max(0, defaultInteger(mentor.getTotalReviews()));
        int completedJobs = Math.max(0, defaultInteger(mentor.getTotalJobsDone()));

        BigDecimal evidenceFactor = BigDecimal.valueOf(Math.min(reviews, 20))
                .divide(new BigDecimal("40"), 6, RoundingMode.HALF_UP)
                .add(new BigDecimal("0.5"));
        BigDecimal ratingScore = rating
                .divide(new BigDecimal("5"), 6, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("10"))
                .multiply(evidenceFactor);
        BigDecimal completionScore = BigDecimal.valueOf(Math.min(completedJobs, 20))
                .divide(new BigDecimal("20"), 6, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("5"));
        return ratingScore.add(completionScore)
                .min(QUALITY_MAX)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Map<UUID, Set<String>> loadFallbackSkills(List<MentorProfile> mentors) {
        Set<UUID> mentorUserIds = mentors.stream()
                .filter(mentor -> normalizeValues(mentor.getSkills()).isEmpty())
                .map(MentorProfile::getUser)
                .filter(Objects::nonNull)
                .map(User::getId)
                .collect(Collectors.toSet());
        if (mentorUserIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<UUID, Set<String>> skillsByUser = new HashMap<>();
        for (UserSkill userSkill : userSkillRepository.findByUserIdIn(mentorUserIds)) {
            String skill = userSkill.getSkill() == null
                    ? ""
                    : normalizeValue(userSkill.getSkill().getLabelEn());
            if (!skill.isBlank()) {
                skillsByUser.computeIfAbsent(userSkill.getUserId(), ignored -> new HashSet<>())
                        .add(skill);
            }
        }
        return skillsByUser;
    }

    private Set<String> getInterestedDomainNames(UUID userId) {
        List<Integer> interestedIds = userInterestProfileRepository
                .findByUserIdOrderByInterestScoreDesc(userId)
                .stream()
                .map(item -> item.getCategory().getId())
                .distinct()
                .toList();
        if (interestedIds.isEmpty()) {
            return Collections.emptySet();
        }

        return categoryRepository.findAllById(interestedIds).stream()
                .flatMap(category -> Stream.of(
                        category.getLabelEn(),
                        category.getLabelVi(),
                        category.getSlug()))
                .map(this::normalizeValue)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());
    }

    private Set<String> getUserSkills(UUID userId) {
        return userSkillRepository.findByUserId(userId).stream()
                .map(UserSkill::getSkill)
                .filter(Objects::nonNull)
                .map(Skill::getLabelEn)
                .map(this::normalizeValue)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());
    }

    private boolean matchesDomain(String mentorDomain, Set<String> interestedDomains) {
        String normalizedDomain = normalizeValue(mentorDomain);
        return !normalizedDomain.isBlank() && interestedDomains.stream()
                .anyMatch(domain -> domain.equals(normalizedDomain)
                        || domain.contains(normalizedDomain)
                        || normalizedDomain.contains(domain));
    }

    private boolean matchesLanguage(List<String> mentorLanguages, SupportedLanguage preferredLanguage) {
        if (mentorLanguages == null || preferredLanguage == null) {
            return false;
        }
        String preferredCode = preferredLanguage.name().toLowerCase(Locale.ROOT);
        return mentorLanguages.stream()
                .map(this::normalizeLanguageCode)
                .anyMatch(preferredCode::equals);
    }

    private String normalizeLanguageCode(String value) {
        return switch (normalizeValue(value)) {
            case "en", "english" -> "en";
            case "vi", "vietnamese" -> "vi";
            case "zh", "chinese", "simplified chinese" -> "zh";
            case "ja", "japanese" -> "ja";
            default -> "";
        };
    }

    private Set<String> normalizeValues(List<String> values) {
        if (values == null) {
            return Collections.emptySet();
        }
        return values.stream()
                .map(this::normalizeValue)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());
    }

    private String normalizeValue(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isEligible(MentorProfile mentor, UUID excludedUserId) {
        if (mentor == null || mentor.getUser() == null) {
            return false;
        }
        User mentorUser = mentor.getUser();
        return mentorUser.getMentorStatus() == MentorStatus.APPROVED
                && mentorUser.getStatus() == UserStatus.ACTIVE
                && mentorUser.getDeletedAt() == null
                && Boolean.TRUE.equals(mentorUser.getProfileIsPublic())
                && !mentorUser.getId().equals(excludedUserId);
    }

    private Comparator<MentorRecommendationResponse> recommendationComparator() {
        return Comparator.comparing(
                        MentorRecommendationResponse::getMatchScore,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(
                        MentorRecommendationResponse::getAverageRating,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MentorRecommendationResponse::getUserId);
    }

    private Comparator<MentorRecommendationResponse> profileSuggestionComparator() {
        return Comparator.comparing(
                        (MentorRecommendationResponse item) -> item.getScoreBreakdown().quality(),
                        Comparator.reverseOrder())
                .thenComparing(
                        MentorRecommendationResponse::getIsAvailable,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MentorRecommendationResponse::getUserId);
    }

    private BigDecimal defaultDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int defaultInteger(Integer value) {
        return value == null ? 0 : value;
    }

    private record RecommendationContext(
            Set<String> domains,
            Set<String> skills,
            SupportedLanguage preferredLanguage,
            MentorRecommendationConfidence confidence
    ) {
    }
}
