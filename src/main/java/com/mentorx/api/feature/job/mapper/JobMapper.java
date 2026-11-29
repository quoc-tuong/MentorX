package com.mentorx.api.feature.job.mapper;

import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.common.enums.BudgetType;
import com.mentorx.api.common.enums.JobType;
import com.mentorx.api.common.enums.JobType;
import com.mentorx.api.feature.job.dto.request.JobCreateRequest;
import com.mentorx.api.feature.job.dto.request.JobUpdateRequest;
import com.mentorx.api.feature.job.dto.response.JobResponse;
import com.mentorx.api.feature.job.dto.response.JobSummaryResponse;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.user.entity.User;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface JobMapper {

    @Mapping(target = "customCategoryName", source = "customCategoryName", qualifiedByName = "normalizeText")
    @Mapping(target = "requiredSkills", source = "requiredSkills", qualifiedByName = "normalizeList")
    @Mapping(target = "availabilityExpectation", source = "availabilityExpectation", qualifiedByName = "normalizeText")
    @Mapping(target = "availabilityStartTime", source = "availabilityStartTime", qualifiedByName = "normalizeText")
    @Mapping(target = "availabilityEndTime", source = "availabilityEndTime", qualifiedByName = "normalizeText")
    @Mapping(target = "communicationPreference", source = "communicationPreference", qualifiedByName = "normalizeText")
    @Mapping(target = "attachments", source = "attachments", qualifiedByName = "normalizeList")
    @Mapping(target = "client", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "publishedAt", ignore = true)
    @Mapping(target = "closedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "reservedBudgetMxc", ignore = true)
    @Mapping(target = "attachmentUrl", ignore = true)
    @Mapping(target = "isFeatured", ignore = true)
    @Mapping(target = "viewCount", ignore = true)
    @Mapping(target = "proposalCount", ignore = true)
    @Mapping(target = "searchVector", ignore = true)
    Job toEntity(JobCreateRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "customCategoryName", source = "customCategoryName", qualifiedByName = "normalizeText")
    @Mapping(target = "requiredSkills", source = "requiredSkills", qualifiedByName = "normalizeList")
    @Mapping(target = "availabilityExpectation", source = "availabilityExpectation", qualifiedByName = "normalizeText")
    @Mapping(target = "availabilityStartTime", source = "availabilityStartTime", qualifiedByName = "normalizeText")
    @Mapping(target = "availabilityEndTime", source = "availabilityEndTime", qualifiedByName = "normalizeText")
    @Mapping(target = "communicationPreference", source = "communicationPreference", qualifiedByName = "normalizeText")
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "publishedAt", ignore = true)
    @Mapping(target = "closedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "reservedBudgetMxc", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "attachmentUrl", ignore = true)
    @Mapping(target = "isFeatured", ignore = true)
    @Mapping(target = "client", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "viewCount", ignore = true)
    @Mapping(target = "proposalCount", ignore = true)
    @Mapping(target = "searchVector", ignore = true)
    void updateJobFromRequest(JobUpdateRequest request, @MappingTarget Job job);

    @Mapping(target = "jobId", source = "job.id")
    @Mapping(target = "clientId", source = "job.client.id")
    @Mapping(target = "clientName", source = "job.client.fullName")
    @Mapping(target = "clientAvatarUrl", source = "job.client.avatarUrl")
    @Mapping(target = "status", source = "responseStatus")
    @Mapping(target = "closedAt", source = "responseClosedAt")
    @Mapping(target = "reservedBudgetMxc", source = "reservedBudgetMxc")
    @Mapping(target = "requiredBudgetMxc", source = "requiredBudgetMxc")
    @Mapping(target = "relevanceScore", source = "relevanceScore")
    JobResponse toResponse(
            Job job,
            JobStatus responseStatus,
            LocalDateTime responseClosedAt,
            BigDecimal reservedBudgetMxc,
            BigDecimal requiredBudgetMxc,
            Double relevanceScore
    );

    default JobResponse toResponse(
            Job job,
            JobStatus responseStatus,
            LocalDateTime responseClosedAt,
            BigDecimal reservedBudgetMxc,
            BigDecimal requiredBudgetMxc
    ) {
        return toResponse(job, responseStatus, responseClosedAt, reservedBudgetMxc, requiredBudgetMxc, null);
    }

    default JobResponse toCurrentResponse(Job job) {
        JobStatus responseStatus = resolveResponseStatus(job);
        LocalDateTime responseClosedAt = job.getClosedAt();
        if (responseStatus == JobStatus.EXPIRED && responseClosedAt == null) {
            responseClosedAt = job.getDeadlineAt();
        }
        return toResponse(
                job,
                responseStatus,
                responseClosedAt,
                zeroIfNull(job.getReservedBudgetMxc()),
                calculateRequiredBudget(
                        job.getBudgetType(),
                        job.getBudgetMinMxc(),
                        job.getBudgetMaxMxc(),
                        job.getHourlyRateMxc(),
                        job.getEstimatedHours()
                )
        );
    }

    @Mapping(target = "jobId", source = "id")
    @Mapping(target = "clientId", source = "client.id")
    @Mapping(target = "clientName", source = "client.fullName")
    @Mapping(target = "clientAvatarUrl", source = "client.avatarUrl")
    @Mapping(target = "requiredSkills", source = "requiredSkills", qualifiedByName = "copyListOrEmpty")
    JobSummaryResponse toSummary(Job job);

    default JobResponse toSearchResponse(Object[] row) {
        UUID jobId = (UUID) row[0];
        String title = (String) row[34];
        String description = (String) row[17];
        JobType jobType = JobType.valueOf((String) row[24]);
        JobStatus status = JobStatus.valueOf((String) row[30]);
        BigDecimal budgetMax = (BigDecimal) row[7];
        BigDecimal budgetMin = (BigDecimal) row[8];
        BudgetType budgetType = BudgetType.valueOf((String) row[9]);
        BigDecimal hourlyRate = (BigDecimal) row[22];
        BigDecimal estimatedHours = (BigDecimal) row[18];
        java.sql.Timestamp closedAt = (java.sql.Timestamp) row[11];
        BigDecimal reservedBudget = zeroIfNull((BigDecimal) row[38]);

        User client = new User();
        client.setId((UUID) row[37]);
        client.setFullName((String) row[39]);
        client.setAvatarUrl((String) row[40]);

        Job job = new Job();
        job.setId(jobId);
        job.setClient(client);
        job.setCategoryId((Integer) row[10]);
        job.setCustomCategoryName((String) row[14]);
        job.setJobType(jobType);
        job.setTitle(title);
        job.setDescription(description);
        job.setRequiredSkills(new ArrayList<>());
        job.setExperienceLevel((String) row[21]);
        job.setCurrentLevel((String) row[13]);
        job.setLearningGoals((String) row[25]);
        job.setSuccessCriteria((String) row[32]);
        job.setAvailabilityExpectation((String) row[5]);
        job.setAvailabilityStartTime((String) row[6]);
        job.setAvailabilityEndTime((String) row[4]);
        job.setCommunicationPreference((String) row[12]);
        job.setBudgetType(budgetType);
        job.setBudgetMinMxc(budgetMin);
        job.setBudgetMaxMxc(budgetMax);
        job.setHourlyRateMxc(hourlyRate);
        job.setEstimatedHours(estimatedHours);
        job.setReservedBudgetMxc(reservedBudget);
        job.setStartDate(timestampToLocalDateTime(row[29]));
        job.setDeadlineAt(timestampToLocalDateTime(row[15]));
        job.setStatus(status);
        job.setIsFeatured(Boolean.TRUE.equals(row[23]));
        job.setViewCount((Integer) row[35]);
        job.setProposalCount((Integer) row[27]);
        job.setPublishedAt(timestampToLocalDateTime(row[28]));
        job.setClosedAt(timestampToLocalDateTime(closedAt));
        job.setStatusReason((String) row[31]);
        job.setAttachmentUrl((String) row[3]);
        job.setAttachments(new ArrayList<>());
        job.setCreatedAt(timestampToLocalDateTime(row[1]));
        job.setUpdatedAt(timestampToLocalDateTime(row[2]));

        Double score = row.length > 41 && row[41] instanceof Number number ? number.doubleValue() : null;
        return toResponse(
                job,
                status,
                timestampToLocalDateTime(closedAt),
                reservedBudget,
                calculateRequiredBudget(budgetType, budgetMin, budgetMax, hourlyRate, estimatedHours),
                score
        );
    }

    @Named("normalizeText")
    default String normalizeText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Named("normalizeList")
    default List<String> normalizeList(List<String> values) {
        if (values == null) {
            return null;
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .distinct()
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Named("copyListOrEmpty")
    default List<String> copyListOrEmpty(List<String> values) {
        return values == null ? List.of() : new ArrayList<>(values);
    }

    private LocalDateTime timestampToLocalDateTime(Object value) {
        return value instanceof java.sql.Timestamp timestamp ? timestamp.toLocalDateTime() : null;
    }

    default BigDecimal calculateRequiredBudget(
            BudgetType budgetType,
            BigDecimal budgetMin,
            BigDecimal budgetMax,
            BigDecimal hourlyRate,
            BigDecimal estimatedHours
    ) {
        if (budgetType == BudgetType.HOURLY) {
            if (hourlyRate != null && estimatedHours != null) {
                return hourlyRate.multiply(estimatedHours);
            }
            return BigDecimal.ZERO;
        }
        return budgetMax != null ? budgetMax : budgetMin != null ? budgetMin : BigDecimal.ZERO;
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    default JobStatus resolveResponseStatus(Job job) {
        if (job.getStatus() == JobStatus.OPEN
                && job.getDeadlineAt() != null
                && !job.getDeadlineAt().isAfter(LocalDateTime.now())) {
            return JobStatus.EXPIRED;
        }
        return job.getStatus();
    }
}
