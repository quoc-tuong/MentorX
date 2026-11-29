package com.mentorx.api.feature.matching.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.feed.dto.response.MentorMatchScoreBreakdownResponse;
import com.mentorx.api.feature.feed.dto.response.MentorRecommendationResponse;
import com.mentorx.api.feature.feed.service.MentorRecommendationService;
import com.mentorx.api.feature.matching.dto.request.MentorMatchScoreRequest;
import com.mentorx.api.feature.matching.dto.response.MentorMatchScoreResponse;
import com.mentorx.api.feature.matching.entity.MentorMatchScore;
import com.mentorx.api.feature.matching.mapper.MatchingMapper;
import com.mentorx.api.feature.matching.repository.MentorMatchScoreRepository;
import com.mentorx.api.feature.matching.service.MentorMatchScoreService;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MentorMatchScoreServiceImpl implements MentorMatchScoreService {

    private final MentorMatchScoreRepository mentorMatchScoreRepository;
    private final UserRepository userRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final MatchingMapper matchingMapper;
    private final MentorRecommendationService mentorRecommendationService;
    private final MentorModeAccessService mentorModeAccessService;

    @Override
    @Transactional
    public MentorMatchScoreResponse create(MentorMatchScoreRequest request) {
        requireStaff();
        log.info("Creating mentor match score for user {} and mentor {}", request.userId(), request.mentorProfileId());

        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        MentorProfile mentorProfile = mentorProfileRepository.findById(request.mentorProfileId())
                .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));

        MentorMatchScore entity = matchingMapper.toMentorMatchScore(request);
        entity.setUser(user);
        entity.setMentorProfile(mentorProfile);
        entity.setComputedAt(LocalDateTime.now());
        entity.setExpiresAt(LocalDateTime.now().plusDays(7));

        MentorMatchScore saved = mentorMatchScoreRepository.save(entity);
        log.info("Created mentor match score with ID: {}", saved.getId());

        return matchingMapper.toMentorMatchScoreResponse(saved);
    }

    @Override
    public MentorMatchScoreResponse getById(UUID id) {
        log.debug("Fetching mentor match score with ID: {}", id);
        MentorMatchScore entity = mentorMatchScoreRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        requireOwnerOrStaff(entity.getUser().getId());
        return matchingMapper.toMentorMatchScoreResponse(entity);
    }

    @Override
    @Transactional
    public MentorMatchScoreResponse update(UUID id, MentorMatchScoreRequest request) {
        requireStaff();
        log.info("Updating mentor match score with ID: {}", id);

        MentorMatchScore entity = mentorMatchScoreRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));

        if (request.userId() != null && !entity.getUser().getId().equals(request.userId())) {
            User user = userRepository.findById(request.userId())
                    .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
            entity.setUser(user);
        }

        if (request.mentorProfileId() != null && !entity.getMentorProfile().getId().equals(request.mentorProfileId())) {
            MentorProfile mentorProfile = mentorProfileRepository.findById(request.mentorProfileId())
                    .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));
            entity.setMentorProfile(mentorProfile);
        }

        matchingMapper.updateMentorMatchScore(entity, request);
        entity.setComputedAt(LocalDateTime.now());
        entity.setExpiresAt(LocalDateTime.now().plusDays(7));

        MentorMatchScore updated = mentorMatchScoreRepository.save(entity);
        log.info("Updated mentor match score with ID: {}", id);

        return matchingMapper.toMentorMatchScoreResponse(updated);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        requireAdmin();
        log.info("Deleting mentor match score with ID: {}", id);
        if (!mentorMatchScoreRepository.existsById(id)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        mentorMatchScoreRepository.deleteById(id);
        log.info("Deleted mentor match score with ID: {}", id);
    }

    @Override
    public Page<MentorMatchScoreResponse> getAll(Pageable pageable) {
        requireStaff();
        log.debug("Fetching all mentor match scores with pagination");
        return mentorMatchScoreRepository.findAll(pageable)
                .map(matchingMapper::toMentorMatchScoreResponse);
    }

    @Override
    public Page<MentorMatchScoreResponse> getByUserId(UUID userId, Pageable pageable) {
        requireOwnerOrStaff(userId);
        log.debug("Fetching mentor match scores for user: {}", userId);
        return mentorMatchScoreRepository.findTopMatchesForUser(userId, LocalDateTime.now(), pageable)
                .map(matchingMapper::toMentorMatchScoreResponse);
    }

    @Override
    public Page<MentorMatchScoreResponse> getByMentorProfileId(UUID mentorProfileId, Pageable pageable) {
        MentorProfile mentorProfile = mentorProfileRepository.findById(mentorProfileId)
                .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));
        requireOwnerOrStaff(mentorProfile.getUser().getId());
        log.debug("Fetching mentor match scores for mentor profile: {}", mentorProfileId);
        return mentorMatchScoreRepository.findMatchesForMentor(mentorProfileId, LocalDateTime.now(), pageable)
                .map(matchingMapper::toMentorMatchScoreResponse);
    }

    @Override
    public List<MentorMatchScoreResponse> getTopMatchesForUser(UUID userId, int limit) {
        requireOwnerOrStaff(userId);
        int normalizedLimit = Math.max(1, Math.min(limit, 50));
        log.debug("Fetching top {} matches for user: {}", normalizedLimit, userId);
        Pageable pageable = PageRequest.of(0, normalizedLimit, Sort.by(Sort.Direction.DESC, "matchScore"));
        return mentorMatchScoreRepository.findTopMatchesForUser(userId, LocalDateTime.now(), pageable)
                .stream()
                .map(matchingMapper::toMentorMatchScoreResponse)
                .toList();
    }

    @Override
    @Transactional
    public void markAsShown(UUID id) {
        log.debug("Marking mentor match score as shown: {}", id);
        MentorMatchScore entity = mentorMatchScoreRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        requireOwnerOrStaff(entity.getUser().getId());

        if (!Boolean.TRUE.equals(entity.getIsShown())) {
            entity.setIsShown(true);
            entity.setShownAt(LocalDateTime.now());
        }
        entity.setShowCount((entity.getShowCount() == null ? 0 : entity.getShowCount()) + 1);
        mentorMatchScoreRepository.save(entity);
    }

    @Override
    @Transactional
    public void recomputeExpiredScores() {
        requireAdmin();
        log.info("Recomputing expired mentor match scores");
        LocalDateTime now = LocalDateTime.now();
        List<MentorMatchScore> expiredScores = mentorMatchScoreRepository.findExpiredMatches(now);

        log.info("Found {} expired scores to recompute", expiredScores.size());

        for (MentorMatchScore score : expiredScores) {
            MentorRecommendationResponse recommendation = mentorRecommendationService.calculateMentorMatch(
                    score.getUser().getId(),
                    score.getMentorProfile().getId());
            if (recommendation == null) {
                mentorMatchScoreRepository.delete(score);
                continue;
            }
            applyComputedRecommendation(score, recommendation, now);
        }

        log.info("Recomputed {} expired scores", expiredScores.size());
    }

    @Override
    @Transactional
    public void computeMatchScore(UUID userId, UUID mentorProfileId) {
        requireStaff();
        log.info("Computing match score for user {} and mentor {}", userId, mentorProfileId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        MentorProfile mentorProfile = mentorProfileRepository.findById(mentorProfileId)
                .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));

        MentorRecommendationResponse recommendation =
                mentorRecommendationService.calculateMentorMatch(userId, mentorProfileId);
        if (recommendation == null) {
            throw new AppException(ErrorCode.MENTOR_NOT_APPROVED);
        }

        MentorMatchScore score = mentorMatchScoreRepository
                .findByUserIdAndMentorProfileId(userId, mentorProfileId)
                .orElseGet(MentorMatchScore::new);
        score.setUser(user);
        score.setMentorProfile(mentorProfile);
        applyComputedRecommendation(score, recommendation, LocalDateTime.now());
        log.info("Computed match score for user {} and mentor {}", userId, mentorProfileId);
    }

    private void applyComputedRecommendation(
            MentorMatchScore score,
            MentorRecommendationResponse recommendation,
            LocalDateTime computedAt
    ) {
        MentorMatchScoreBreakdownResponse breakdown = recommendation.getScoreBreakdown();
        score.setMatchScore(toFraction(recommendation.getMatchScore(), new BigDecimal("100")));
        score.setInterestCompatibility(toFraction(breakdown.domain(), new BigDecimal("30")));
        score.setSkillCompatibility(toFraction(breakdown.skills(), new BigDecimal("35")));
        score.setBudgetCompatibility(BigDecimal.ZERO);
        score.setAvailabilityCompatibility(toFraction(breakdown.availability(), new BigDecimal("10")));
        score.setCommunicationCompatibility(toFraction(breakdown.quality(), new BigDecimal("15")));
        score.setGeographicCompatibility(toFraction(breakdown.language(), new BigDecimal("10")));
        score.setComputedAt(computedAt);
        score.setExpiresAt(computedAt.plusDays(7));
        score.setAlgorithmVersion(recommendation.getAlgorithmVersion());
        mentorMatchScoreRepository.save(score);
    }

    private BigDecimal toFraction(BigDecimal value, BigDecimal maximum) {
        if (value == null || value.signum() <= 0) {
            return BigDecimal.ZERO.setScale(4);
        }
        return value.divide(maximum, 4, RoundingMode.HALF_UP)
                .min(BigDecimal.ONE)
                .max(BigDecimal.ZERO);
    }

    private void requireOwnerOrStaff(UUID ownerId) {
        if (!mentorModeAccessService.isCurrentUserAdminOrModerator()
                && !mentorModeAccessService.getCurrentUserId().equals(ownerId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }

    private void requireStaff() {
        if (!mentorModeAccessService.isCurrentUserAdminOrModerator()) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }

    private void requireAdmin() {
        if (!mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }
}
