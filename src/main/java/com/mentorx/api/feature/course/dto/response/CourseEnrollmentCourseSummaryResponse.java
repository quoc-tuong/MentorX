package com.mentorx.api.feature.course.dto.response;

import com.mentorx.api.common.enums.CourseProductType;
import com.mentorx.api.common.enums.CourseStatus;

import java.util.List;
import java.util.UUID;

public record CourseEnrollmentCourseSummaryResponse(
        UUID courseId,
        String title,
        String thumbnailUrl,
        CourseStatus status,
        CourseProductType productType,
        Integer categoryId,
        List<String> skills,
        UUID instructorId,
        String instructorName,
        Boolean isCertificate
) {
}
