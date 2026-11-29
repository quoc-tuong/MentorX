package com.mentorx.api.feature.feed.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record MentorMatchScoreBreakdownResponse(
        BigDecimal domain,
        BigDecimal skills,
        BigDecimal language,
        BigDecimal availability,
        BigDecimal quality
) {
}
