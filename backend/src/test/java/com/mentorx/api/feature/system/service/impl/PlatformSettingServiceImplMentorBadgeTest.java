package com.mentorx.api.feature.system.service.impl;

import com.mentorx.api.feature.system.dto.request.MentorBadgeSettingsRequest;
import com.mentorx.api.feature.system.dto.response.MentorBadgeSettingsResponse;
import com.mentorx.api.feature.system.entity.PlatformSetting;
import com.mentorx.api.feature.system.mapper.SystemMapper;
import com.mentorx.api.feature.system.repository.PlatformSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformSettingServiceImplMentorBadgeTest {

    @Mock
    private PlatformSettingRepository platformSettingRepository;

    @Mock
    private SystemMapper systemMapper;

    @InjectMocks
    private PlatformSettingServiceImpl service;

    @Test
    void returnsDefaultsWhenBadgeSettingsAreMissing() {
        when(platformSettingRepository.findAllByKeyIn(anyCollection())).thenReturn(List.of());

        MentorBadgeSettingsResponse response = service.getMentorBadgeSettings();

        assertThat(response.showApprovedBadge()).isTrue();
        assertThat(response.showTopRatedBadge()).isTrue();
        assertThat(response.topRatedMinRating()).isEqualByComparingTo("4.8");
        assertThat(response.topRatedMinReviews()).isEqualTo(2);
        assertThat(response.profileMaxBadges()).isEqualTo(6);
        assertThat(response.listMaxBadges()).isEqualTo(4);
    }

    @Test
    void upsertPersistsTypedBadgeSettingsIntoPlatformSettings() {
        UUID adminId = UUID.randomUUID();
        MentorBadgeSettingsRequest request = MentorBadgeSettingsRequest.builder()
                .showApprovedBadge(false)
                .showFeaturedBadge(true)
                .showTopRatedBadge(true)
                .showFastResponseBadge(false)
                .showExperienceBadge(true)
                .showDirectBookingBadge(true)
                .showPublicProofBadge(false)
                .showMultilingualBadge(true)
                .topRatedMinRating(new BigDecimal("4.6"))
                .topRatedMinReviews(5)
                .fastResponseMaxHours(24)
                .experienceMinYears(7)
                .multilingualMinLanguages(3)
                .profileMaxBadges(5)
                .listMaxBadges(3)
                .build();

        when(platformSettingRepository.findAllByKeyIn(anyCollection())).thenReturn(List.of());

        service.updateMentorBadgeSettings(request, adminId);

        ArgumentCaptor<List<PlatformSetting>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(platformSettingRepository).saveAll(savedCaptor.capture());

        List<PlatformSetting> savedSettings = savedCaptor.getValue();
        assertThat(savedSettings).hasSize(15);
        assertThat(savedSettings).extracting(PlatformSetting::getUpdatedBy).containsOnly(adminId);
        assertThat(savedSettings).extracting(PlatformSetting::getUpdatedAt).allMatch(LocalDateTime.class::isInstance);
        assertThat(savedSettings.stream()
                .filter(setting -> setting.getKey().equals("mentor_badges.top_rated_min_rating"))
                .map(PlatformSetting::getValue)
                .findFirst()
                .orElseThrow()).isEqualTo("4.6");
        assertThat(savedSettings.stream()
                .filter(setting -> setting.getKey().equals("mentor_badges.show_public_proof"))
                .map(PlatformSetting::getValue)
                .findFirst()
                .orElseThrow()).isEqualTo("false");
        assertThat(savedSettings.stream()
                .map(PlatformSetting::getKey)
                .collect(java.util.stream.Collectors.toSet()))
                .isEqualTo(Set.of(
                        "mentor_badges.show_approved",
                        "mentor_badges.show_featured",
                        "mentor_badges.show_top_rated",
                        "mentor_badges.show_fast_response",
                        "mentor_badges.show_experience",
                        "mentor_badges.show_direct_booking",
                        "mentor_badges.show_public_proof",
                        "mentor_badges.show_multilingual",
                        "mentor_badges.top_rated_min_rating",
                        "mentor_badges.top_rated_min_reviews",
                        "mentor_badges.fast_response_max_hours",
                        "mentor_badges.experience_min_years",
                        "mentor_badges.multilingual_min_languages",
                        "mentor_badges.profile_max_badges",
                        "mentor_badges.list_max_badges"
                ));
    }
}
