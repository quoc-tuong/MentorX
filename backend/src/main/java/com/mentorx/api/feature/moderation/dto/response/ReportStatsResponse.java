package com.mentorx.api.feature.moderation.dto.response;

import java.util.Map;

/**
 * Admin dashboard statistics for reports.
 */
public record ReportStatsResponse(
        long totalReports,
        long pendingReports,
        long underReviewReports,
        long escalatedReports,
        long resolvedReports,
        long dismissedReports,
        long onHoldReports,
        long urgentReports,
        long slaBreachedReports,
        Map<String, Long> reportsByCategory,
        Map<String, Long> reportsByTargetType,
        Double averageResolutionTimeHours
) {}
