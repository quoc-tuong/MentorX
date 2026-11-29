package com.mentorx.api.feature.system.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.system.dto.request.MentorBadgeSettingsRequest;
import com.mentorx.api.feature.system.dto.request.PlatformSettingRequest;
import com.mentorx.api.feature.system.dto.response.MentorBadgeSettingsResponse;
import com.mentorx.api.feature.system.dto.response.PlatformSettingResponse;
import com.mentorx.api.feature.system.entity.PlatformSetting;
import com.mentorx.api.feature.system.mapper.SystemMapper;
import com.mentorx.api.feature.system.repository.PlatformSettingRepository;
import com.mentorx.api.feature.system.service.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlatformSettingServiceImpl implements PlatformSettingService {
    private static final String SHOW_APPROVED_BADGE = "mentor_badges.show_approved";
    private static final String SHOW_FEATURED_BADGE = "mentor_badges.show_featured";
    private static final String SHOW_TOP_RATED_BADGE = "mentor_badges.show_top_rated";
    private static final String SHOW_FAST_RESPONSE_BADGE = "mentor_badges.show_fast_response";
    private static final String SHOW_EXPERIENCE_BADGE = "mentor_badges.show_experience";
    private static final String SHOW_DIRECT_BOOKING_BADGE = "mentor_badges.show_direct_booking";
    private static final String SHOW_PUBLIC_PROOF_BADGE = "mentor_badges.show_public_proof";
    private static final String SHOW_MULTILINGUAL_BADGE = "mentor_badges.show_multilingual";
    private static final String TOP_RATED_MIN_RATING = "mentor_badges.top_rated_min_rating";
    private static final String TOP_RATED_MIN_REVIEWS = "mentor_badges.top_rated_min_reviews";
    private static final String FAST_RESPONSE_MAX_HOURS = "mentor_badges.fast_response_max_hours";
    private static final String EXPERIENCE_MIN_YEARS = "mentor_badges.experience_min_years";
    private static final String MULTILINGUAL_MIN_LANGUAGES = "mentor_badges.multilingual_min_languages";
    private static final String PROFILE_MAX_BADGES = "mentor_badges.profile_max_badges";
    private static final String LIST_MAX_BADGES = "mentor_badges.list_max_badges";


    private final PlatformSettingRepository platformSettingRepository;
    private final SystemMapper systemMapper;

    @Override
    @Transactional
    public PlatformSettingResponse create(PlatformSettingRequest request) {
        log.info("Creating platform setting with key: {}", request.key());

        if (platformSettingRepository.existsById(request.key())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Platform setting with this key already exists");
        }

        PlatformSetting entity = systemMapper.toPlatformSetting(request);
        entity.setUpdatedAt(LocalDateTime.now());

        PlatformSetting saved = platformSettingRepository.save(entity);
        log.info("Created platform setting with key: {}", saved.getKey());

        return systemMapper.toPlatformSettingResponse(saved);
    }

    @Override
    public PlatformSettingResponse getByKey(String key) {
        log.debug("Fetching platform setting with key: {}", key);
        PlatformSetting entity = platformSettingRepository.findById(key)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return systemMapper.toPlatformSettingResponse(entity);
    }

    @Override
    @Transactional
    public PlatformSettingResponse update(String key, PlatformSettingRequest request) {
        log.info("Updating platform setting with key: {}", key);

        PlatformSetting entity = platformSettingRepository.findById(key)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));

        systemMapper.updatePlatformSetting(entity, request);
        entity.setUpdatedAt(LocalDateTime.now());

        PlatformSetting updated = platformSettingRepository.save(entity);
        log.info("Updated platform setting with key: {}", key);

        return systemMapper.toPlatformSettingResponse(updated);
    }

    @Override
    @Transactional
    public void delete(String key) {
        log.info("Deleting platform setting with key: {}", key);
        if (!platformSettingRepository.existsById(key)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        platformSettingRepository.deleteById(key);
        log.info("Deleted platform setting with key: {}", key);
    }

    @Override
    public Page<PlatformSettingResponse> getAll(Pageable pageable) {
        log.debug("Fetching all platform settings with pagination");
        return platformSettingRepository.findAll(pageable)
                .map(systemMapper::toPlatformSettingResponse);
    }

    @Override
    public List<PlatformSettingResponse> getAll() {
        log.debug("Fetching all platform settings");
        return platformSettingRepository.findAll().stream()
                .map(systemMapper::toPlatformSettingResponse)
                .collect(Collectors.toList());
    }

    @Override
    public String getValue(String key) {
        log.debug("Fetching value for platform setting key: {}", key);
        PlatformSetting entity = platformSettingRepository.findById(key)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return entity.getValue();
    }

    @Override
    @Transactional
    public void updateValue(String key, String value, UUID updatedBy) {
        log.info("Updating value for platform setting key: {}", key);
        PlatformSetting entity = platformSettingRepository.findById(key)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        
        entity.setValue(value);
        entity.setUpdatedBy(updatedBy);
        entity.setUpdatedAt(LocalDateTime.now());
        
        platformSettingRepository.save(entity);
        log.info("Updated value for platform setting key: {}", key);
    }

    @Override
    public MentorBadgeSettingsResponse getMentorBadgeSettings() {
        Map<String, String> valuesByKey = getMentorBadgeSettingValues();

        return MentorBadgeSettingsResponse.builder()
                .showApprovedBadge(parseBoolean(valuesByKey, SHOW_APPROVED_BADGE, true))
                .showFeaturedBadge(parseBoolean(valuesByKey, SHOW_FEATURED_BADGE, true))
                .showTopRatedBadge(parseBoolean(valuesByKey, SHOW_TOP_RATED_BADGE, true))
                .showFastResponseBadge(parseBoolean(valuesByKey, SHOW_FAST_RESPONSE_BADGE, true))
                .showExperienceBadge(parseBoolean(valuesByKey, SHOW_EXPERIENCE_BADGE, true))
                .showDirectBookingBadge(parseBoolean(valuesByKey, SHOW_DIRECT_BOOKING_BADGE, true))
                .showPublicProofBadge(parseBoolean(valuesByKey, SHOW_PUBLIC_PROOF_BADGE, true))
                .showMultilingualBadge(parseBoolean(valuesByKey, SHOW_MULTILINGUAL_BADGE, true))
                .topRatedMinRating(parseBigDecimal(valuesByKey, TOP_RATED_MIN_RATING, new BigDecimal("4.8")))
                .topRatedMinReviews(parseInteger(valuesByKey, TOP_RATED_MIN_REVIEWS, 2))
                .fastResponseMaxHours(parseInteger(valuesByKey, FAST_RESPONSE_MAX_HOURS, 12))
                .experienceMinYears(parseInteger(valuesByKey, EXPERIENCE_MIN_YEARS, 5))
                .multilingualMinLanguages(parseInteger(valuesByKey, MULTILINGUAL_MIN_LANGUAGES, 2))
                .profileMaxBadges(parseInteger(valuesByKey, PROFILE_MAX_BADGES, 6))
                .listMaxBadges(parseInteger(valuesByKey, LIST_MAX_BADGES, 4))
                .build();
    }

    @Override
    @Transactional
    public MentorBadgeSettingsResponse updateMentorBadgeSettings(MentorBadgeSettingsRequest request, UUID updatedBy) {
        log.info("Updating mentor badge settings by admin {}", updatedBy);

        LocalDateTime now = LocalDateTime.now();
        Map<String, String> requestedValues = new LinkedHashMap<>();
        requestedValues.put(SHOW_APPROVED_BADGE, Boolean.toString(request.showApprovedBadge()));
        requestedValues.put(SHOW_FEATURED_BADGE, Boolean.toString(request.showFeaturedBadge()));
        requestedValues.put(SHOW_TOP_RATED_BADGE, Boolean.toString(request.showTopRatedBadge()));
        requestedValues.put(SHOW_FAST_RESPONSE_BADGE, Boolean.toString(request.showFastResponseBadge()));
        requestedValues.put(SHOW_EXPERIENCE_BADGE, Boolean.toString(request.showExperienceBadge()));
        requestedValues.put(SHOW_DIRECT_BOOKING_BADGE, Boolean.toString(request.showDirectBookingBadge()));
        requestedValues.put(SHOW_PUBLIC_PROOF_BADGE, Boolean.toString(request.showPublicProofBadge()));
        requestedValues.put(SHOW_MULTILINGUAL_BADGE, Boolean.toString(request.showMultilingualBadge()));
        requestedValues.put(TOP_RATED_MIN_RATING, request.topRatedMinRating().stripTrailingZeros().toPlainString());
        requestedValues.put(TOP_RATED_MIN_REVIEWS, request.topRatedMinReviews().toString());
        requestedValues.put(FAST_RESPONSE_MAX_HOURS, request.fastResponseMaxHours().toString());
        requestedValues.put(EXPERIENCE_MIN_YEARS, request.experienceMinYears().toString());
        requestedValues.put(MULTILINGUAL_MIN_LANGUAGES, request.multilingualMinLanguages().toString());
        requestedValues.put(PROFILE_MAX_BADGES, request.profileMaxBadges().toString());
        requestedValues.put(LIST_MAX_BADGES, request.listMaxBadges().toString());

        Map<String, PlatformSetting> existingByKey = platformSettingRepository.findAllByKeyIn(requestedValues.keySet())
                .stream()
                .collect(Collectors.toMap(PlatformSetting::getKey, setting -> setting));

        List<PlatformSetting> settingsToSave = requestedValues.entrySet().stream()
                .map(entry -> {
                    PlatformSetting setting = existingByKey.getOrDefault(entry.getKey(), PlatformSetting.builder()
                            .key(entry.getKey())
                            .description(buildMentorBadgeSettingDescription(entry.getKey()))
                            .build());
                    setting.setValue(entry.getValue());
                    setting.setUpdatedBy(updatedBy);
                    setting.setUpdatedAt(now);
                    if (setting.getDescription() == null || setting.getDescription().isBlank()) {
                        setting.setDescription(buildMentorBadgeSettingDescription(entry.getKey()));
                    }
                    return setting;
                })
                .toList();

        platformSettingRepository.saveAll(settingsToSave);
        return getMentorBadgeSettings();
    }

    private Map<String, String> getMentorBadgeSettingValues() {
        return platformSettingRepository.findAllByKeyIn(getMentorBadgeSettingKeys()).stream()
                .collect(Collectors.toMap(PlatformSetting::getKey, PlatformSetting::getValue));
    }

    private List<String> getMentorBadgeSettingKeys() {
        return List.of(
                SHOW_APPROVED_BADGE,
                SHOW_FEATURED_BADGE,
                SHOW_TOP_RATED_BADGE,
                SHOW_FAST_RESPONSE_BADGE,
                SHOW_EXPERIENCE_BADGE,
                SHOW_DIRECT_BOOKING_BADGE,
                SHOW_PUBLIC_PROOF_BADGE,
                SHOW_MULTILINGUAL_BADGE,
                TOP_RATED_MIN_RATING,
                TOP_RATED_MIN_REVIEWS,
                FAST_RESPONSE_MAX_HOURS,
                EXPERIENCE_MIN_YEARS,
                MULTILINGUAL_MIN_LANGUAGES,
                PROFILE_MAX_BADGES,
                LIST_MAX_BADGES
        );
    }

    private boolean parseBoolean(Map<String, String> valuesByKey, String key, boolean defaultValue) {
        String value = valuesByKey.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    private int parseInteger(Map<String, String> valuesByKey, String key, int defaultValue) {
        String value = valuesByKey.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            log.warn("Invalid integer platform setting for key {}. Falling back to {}", key, defaultValue);
            return defaultValue;
        }
    }

    private BigDecimal parseBigDecimal(Map<String, String> valuesByKey, String key, BigDecimal defaultValue) {
        String value = valuesByKey.get(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            log.warn("Invalid decimal platform setting for key {}. Falling back to {}", key, defaultValue);
            return defaultValue;
        }
    }

    private String buildMentorBadgeSettingDescription(String key) {
        return switch (key) {
            case SHOW_APPROVED_BADGE -> "Show the approved mentor badge on public mentor cards and profile headers";
            case SHOW_FEATURED_BADGE -> "Show the featured mentor badge when a mentor is marked featured";
            case SHOW_TOP_RATED_BADGE -> "Show the top-rated badge when rating and review thresholds are met";
            case SHOW_FAST_RESPONSE_BADGE -> "Show the fast response badge when response time is within the configured threshold";
            case SHOW_EXPERIENCE_BADGE -> "Show the experience badge when years of experience meet the configured threshold";
            case SHOW_DIRECT_BOOKING_BADGE -> "Show the direct booking badge when the mentor has an active bookable package";
            case SHOW_PUBLIC_PROOF_BADGE -> "Show the public proof badge when the mentor exposes portfolio or proof links";
            case SHOW_MULTILINGUAL_BADGE -> "Show the multilingual badge when the mentor supports enough languages";
            case TOP_RATED_MIN_RATING -> "Minimum average rating required for the top-rated mentor badge";
            case TOP_RATED_MIN_REVIEWS -> "Minimum number of reviews required for the top-rated mentor badge";
            case FAST_RESPONSE_MAX_HOURS -> "Maximum response time in hours allowed for the fast response badge";
            case EXPERIENCE_MIN_YEARS -> "Minimum years of experience required for the experience badge";
            case MULTILINGUAL_MIN_LANGUAGES -> "Minimum number of languages required for the multilingual badge";
            case PROFILE_MAX_BADGES -> "Maximum number of mentor badges shown on the public mentor profile header";
            case LIST_MAX_BADGES -> "Maximum number of mentor badges shown on mentor list cards";
            default -> "Mentor badge display setting";
        };
    }
}
