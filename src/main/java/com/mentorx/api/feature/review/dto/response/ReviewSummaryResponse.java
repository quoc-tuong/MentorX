package com.mentorx.api.feature.review.dto.response;

import java.math.BigDecimal;

public record ReviewSummaryResponse(
        BigDecimal averageRating,
        long totalReviews,
        long fiveStarReviews,
        long fourStarReviews,
        long threeStarReviews,
        long twoStarReviews,
        long oneStarReviews
) {
}
