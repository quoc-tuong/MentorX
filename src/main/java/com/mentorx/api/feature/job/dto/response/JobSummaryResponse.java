package com.mentorx.api.feature.job.dto.response;

import com.mentorx.api.common.enums.BudgetType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record JobSummaryResponse(
        UUID jobId,
        String title,
        String description,
        UUID clientId,
        String clientName,
        String clientAvatarUrl,
        Integer categoryId,
        String customCategoryName,
        List<String> requiredSkills,
        BudgetType budgetType,
        BigDecimal budgetMinMxc,
        BigDecimal budgetMaxMxc,
        BigDecimal hourlyRateMxc,
        LocalDateTime deadlineAt
) {
}
