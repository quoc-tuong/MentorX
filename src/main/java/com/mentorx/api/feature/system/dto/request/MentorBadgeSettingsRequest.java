package com.mentorx.api.feature.system.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record MentorBadgeSettingsRequest(
        boolean showApprovedBadge,
        boolean showFeaturedBadge,
        boolean showTopRatedBadge,
        boolean showFastResponseBadge,
        boolean showExperienceBadge,
        boolean showDirectBookingBadge,
        boolean showPublicProofBadge,
        boolean showMultilingualBadge,

        @NotNull
        @DecimalMin(value = "0.0")
        @DecimalMax(value = "5.0")
        BigDecimal topRatedMinRating,

        @NotNull
        @Min(0)
        @Max(10000)
        Integer topRatedMinReviews,

        @NotNull
        @Min(0)
        @Max(720)
        Integer fastResponseMaxHours,

        @NotNull
        @Min(0)
        @Max(80)
        Integer experienceMinYears,

        @NotNull
        @Min(1)
        @Max(20)
        Integer multilingualMinLanguages,

        @NotNull
        @Min(1)
        @Max(12)
        Integer profileMaxBadges,

        @NotNull
        @Min(1)
        @Max(12)
        Integer listMaxBadges
) {}
