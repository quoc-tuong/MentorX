package com.mentorx.api.feature.system.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record MentorBadgeSettingsResponse(
        boolean showApprovedBadge,
        boolean showFeaturedBadge,
        boolean showTopRatedBadge,
        boolean showFastResponseBadge,
        boolean showExperienceBadge,
        boolean showDirectBookingBadge,
        boolean showPublicProofBadge,
        boolean showMultilingualBadge,
        BigDecimal topRatedMinRating,
        int topRatedMinReviews,
        int fastResponseMaxHours,
        int experienceMinYears,
        int multilingualMinLanguages,
        int profileMaxBadges,
        int listMaxBadges
) {}
