package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.enums.BudgetType;
import com.mentorx.api.common.enums.JobSort;
import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.common.enums.JobType;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.job.dto.request.JobCreateRequest;
import com.mentorx.api.feature.job.dto.request.JobUpdateRequest;
import com.mentorx.api.feature.job.dto.response.JobResponse;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.enums.ContractStatus;
import com.mentorx.api.feature.job.mapper.JobMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.service.JobService;
import com.mentorx.api.feature.system.repository.CategoryRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mentorx.api.common.util.SecurityUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobServiceImpl implements JobService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ContractRepository contractRepository;
    private final MentorModeAccessService mentorModeAccessService;
    private final WalletService walletService;
    private final JobMapper jobMapper;

    @Value("${app.demo.skip-job-funding:false}")
    private boolean skipJobFundingForDemo;

    @Override
    @Transactional
    public JobResponse create(JobCreateRequest request) {
        requireCurrentUser(request.clientId());
        JobStatus status = request.status() != null ? request.status() : JobStatus.OPEN;
        if (status != JobStatus.DRAFT && status != JobStatus.OPEN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A new job can only be draft or open.");
        }
        if (status == JobStatus.OPEN) {
            validateOpenJobRequirements(
                    request.title(),
                    request.description(),
                    request.budgetType(),
                    request.jobType(),
                    request.categoryId(),
                    request.customCategoryName(),
                    request.requiredSkills()
            );
            validateCategoryReference(request.categoryId());
            validateBudget(request.budgetType(), request.budgetMinMxc(), request.budgetMaxMxc(), request.hourlyRateMxc(), request.estimatedHours());
            validateOpenJobDeadline(request.deadlineAt());
        }

        BigDecimal requiredFunding = calculateRequiredFunding(
                request.budgetType(),
                request.budgetMinMxc(),
                request.budgetMaxMxc(),
                request.hourlyRateMxc(),
                request.estimatedHours()
        );

        User client = userRepository.findById(request.clientId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Job job = jobMapper.toEntity(request);
        job.setClient(client);
        job.setVisibility(request.visibility() != null ? request.visibility() : com.mentorx.api.common.enums.JobVisibility.PUBLIC);
        job.setReservedBudgetMxc(BigDecimal.ZERO);
        job.setAttachments(normalizeList(request.attachments()));
        job.setAttachmentUrl(resolvePrimaryAttachment(request.attachmentUrl(), request.attachments()));
        job.setStatus(status);
        job.setPublishedAt(status == JobStatus.OPEN ? LocalDateTime.now() : null);
        Job savedJob = jobRepository.save(job);
        if (status == JobStatus.OPEN) {
            if (!skipJobFundingForDemo) {
                walletService.syncJobReserve(client.getId(), savedJob.getId(), savedJob.getReservedBudgetMxc(), requiredFunding);
                savedJob.setReservedBudgetMxc(requiredFunding);
            }
            savedJob = jobRepository.save(savedJob);
        }
        return jobMapper.toCurrentResponse(savedJob);
    }

    @Override
    public JobResponse getById(UUID jobId) {
        Job job = findJob(jobId);
        if (job.getVisibility() == com.mentorx.api.common.enums.JobVisibility.PRIVATE) {
            UUID currentUserId = SecurityUtils.getCurrentUserIdOrNull();
            if (currentUserId == null || (!currentUserId.equals(job.getClient().getId())
                    && !mentorModeAccessService.isCurrentUserAdminOrModerator())) {
                throw new AppException(ErrorCode.ACCESS_DENIED);
            }
        }
        return toWalletAwareJobResponse(job);
    }

    @Override
    @Transactional
    public JobResponse update(UUID jobId, JobUpdateRequest request) {
        Job job = findJobForUpdate(jobId);
        requireJobOwnerOrAdmin(job);
        ensureJobEditable(job);
        LocalDateTime requestedDeadline = request.deadlineAt() != null ? request.deadlineAt() : job.getDeadlineAt();
        if (request.status() != null) validateManualStatusTransition(job, request.status(), requestedDeadline);
        JobStatus newStatus = request.status() != null
                ? request.status()
                : (job.getStatus() == JobStatus.EXPIRED
                        && requestedDeadline != null
                        && requestedDeadline.isAfter(LocalDateTime.now())
                        ? JobStatus.OPEN
                        : job.getStatus());
        if (newStatus == JobStatus.OPEN) {
            validateOpenJobRequirements(
                request.title() != null ? request.title() : job.getTitle(),
                request.description() != null ? request.description() : job.getDescription(),
                request.budgetType() != null ? request.budgetType() : job.getBudgetType(),
                request.jobType() != null ? request.jobType() : job.getJobType(),
                request.categoryId() != null ? request.categoryId() : job.getCategoryId(),
                request.customCategoryName() != null ? request.customCategoryName() : job.getCustomCategoryName(),
                request.requiredSkills() != null ? request.requiredSkills() : job.getRequiredSkills()
            );
            validateCategoryReference(request.categoryId() != null ? request.categoryId() : job.getCategoryId());
            validateBudget(
                job.getBudgetType(), 
                request.budgetMinMxc() != null ? request.budgetMinMxc() : job.getBudgetMinMxc(), 
                request.budgetMaxMxc() != null ? request.budgetMaxMxc() : job.getBudgetMaxMxc(), 
                request.hourlyRateMxc() != null ? request.hourlyRateMxc() : job.getHourlyRateMxc(),
                request.estimatedHours() != null ? request.estimatedHours() : job.getEstimatedHours()
            );
            validateOpenJobDeadline(requestedDeadline);
        }

        jobMapper.updateJobFromRequest(request, job);
        if (request.isFeatured() != null && mentorModeAccessService.isCurrentUserAdminOrModerator()) {
            job.setIsFeatured(request.isFeatured());
        }
        if (request.attachments() != null) {
            List<String> normalizedAttachments = normalizeList(request.attachments());
            job.setAttachments(normalizedAttachments);
            job.setAttachmentUrl(resolvePrimaryAttachment(request.attachmentUrl(), normalizedAttachments));
        } else if (request.attachmentUrl() != null) {
            job.setAttachmentUrl(request.attachmentUrl().trim());
        }
        if (request.status() != null || newStatus != job.getStatus()) {
            job.setStatus(newStatus);
            if (newStatus == JobStatus.OPEN && job.getPublishedAt() == null) {
                job.setPublishedAt(LocalDateTime.now());
            }
            if (newStatus == JobStatus.OPEN) {
                job.setClosedAt(null);
            }
            if (newStatus == JobStatus.CLOSED || newStatus == JobStatus.CANCELLED || newStatus == JobStatus.EXPIRED) {
                job.setClosedAt(LocalDateTime.now());
            }
        }
        syncJobReserveForCurrentState(job);
        return jobMapper.toCurrentResponse(jobRepository.save(job));
    }

    @Override
    @Transactional
    public void delete(UUID jobId) {
        Job job = findJobForUpdate(jobId);
        requireJobOwnerOrAdmin(job);
        ensureNoActiveContract(job.getId(), "Cannot delete a job while it has an active contract.");
        walletService.releaseJobReserve(job.getClient().getId(), job.getId(), job.getReservedBudgetMxc());
        job.setReservedBudgetMxc(BigDecimal.ZERO);
        job.setDeletedAt(LocalDateTime.now());
        jobRepository.save(job);
    }

    @Override
    public Page<JobResponse> getOpenJobs(JobType jobType, Integer categoryId, String skillKeyword,
                                         String experienceLevel, String keyword, BigDecimal budgetMin, BigDecimal budgetMax,
                                         String budgetType, JobStatus status, JobSort sort, Pageable pageable) {
        String jobTypeStr = jobType != null ? jobType.name() : null;
        String skillNorm = normalizeText(skillKeyword);
        String keywordNorm = normalizeText(keyword);
        String budgetTypeStr = budgetType != null ? budgetType : null;
        String statusStr = status != null ? status.name() : null;

        if (sort == null) {
            sort = JobSort.NEWEST;
        }
        if (sort == JobSort.RELEVANCE && keywordNorm == null) {
            sort = JobSort.NEWEST;
        }

        Page<Object[]> result = switch (sort) {
            case RELEVANCE -> jobRepository.findOpenRelevance(statusStr, jobTypeStr, categoryId, skillNorm, experienceLevel, keywordNorm, budgetMin, budgetMax, budgetTypeStr, pageable);
            case BUDGET_DESC -> jobRepository.findOpenBudgetDesc(statusStr, jobTypeStr, categoryId, skillNorm, experienceLevel, keywordNorm, budgetMin, budgetMax, budgetTypeStr, pageable);
            case BUDGET_ASC -> jobRepository.findOpenBudgetAsc(statusStr, jobTypeStr, categoryId, skillNorm, experienceLevel, keywordNorm, budgetMin, budgetMax, budgetTypeStr, pageable);
            case POPULAR -> jobRepository.findOpenPopular(statusStr, jobTypeStr, categoryId, skillNorm, experienceLevel, keywordNorm, budgetMin, budgetMax, budgetTypeStr, pageable);
            default -> jobRepository.findOpenWithAllFilters(statusStr, jobTypeStr, categoryId, skillNorm, experienceLevel, keywordNorm, budgetMin, budgetMax, budgetTypeStr, pageable);
        };

        return result.map(jobMapper::toSearchResponse);
    }

    @Override
    public Page<JobResponse> getAllJobs(JobStatus status, JobType jobType, Integer categoryId, String skillKeyword, Pageable pageable) {
        return jobRepository.findAllWithAdvancedFilters(
                status != null ? status.name() : null,
                jobType != null ? jobType.name() : null,
                categoryId,
                normalizeText(skillKeyword),
                pageable
        ).map(jobMapper::toCurrentResponse);
    }

    @Override
    public Page<JobResponse> getByClient(UUID clientId, Pageable pageable) {
        mentorModeAccessService.requireSelfOrAdmin(clientId);
        return jobRepository.findByClientId(clientId, pageable).map(jobMapper::toCurrentResponse);
    }

    @Override
    public Page<JobResponse> getByStatus(JobStatus status, Pageable pageable) {
        return jobRepository.findByStatus(status, pageable).map(jobMapper::toCurrentResponse);
    }

    @Override
    @Transactional
    public JobResponse updateStatus(UUID jobId, JobStatus status, String reason) {
        Job job = findJobForUpdate(jobId);
        requireJobOwnerOrAdmin(job);
        validateManualStatusTransition(job, status, job.getDeadlineAt());
        job.setStatus(status);
        if (reason != null) {
            job.setStatusReason(reason);
        }
        if (status == JobStatus.OPEN && job.getPublishedAt() == null) {
            job.setPublishedAt(LocalDateTime.now());
        }
        if (status == JobStatus.OPEN) {
            job.setClosedAt(null);
        }
        if (status == JobStatus.CLOSED || status == JobStatus.CANCELLED) {
            job.setClosedAt(LocalDateTime.now());
        }
        job.setUpdatedAt(LocalDateTime.now());
        syncJobReserveForCurrentState(job);
        return jobMapper.toCurrentResponse(jobRepository.save(job));
    }

    private Job findJob(UUID jobId) {
        return jobRepository.findById(jobId).orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
    }

    private Job findJobForUpdate(UUID jobId) {
        return jobRepository.findByIdForUpdate(jobId).orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
    }

    private JobResponse toWalletAwareJobResponse(Job job) {
        // Do not expose the cached job snapshot as held money. Only completed
        // JOB_HOLD ledger entries represent funds that are actually reserved.
        BigDecimal ledgerReserved = isPreSelectionStatus(job.getStatus())
                ? normalizeReserve(walletService.getJobReservedBalance(job.getId()))
                : BigDecimal.ZERO;
        return jobMapper.toResponse(
                job,
                jobMapper.resolveResponseStatus(job),
                resolveResponseClosedAt(job),
                ledgerReserved,
                calculateRequiredFunding(job)
        );
    }

    private LocalDateTime resolveResponseClosedAt(Job job) {
        JobStatus responseStatus = jobMapper.resolveResponseStatus(job);
        if (responseStatus == JobStatus.EXPIRED && job.getClosedAt() == null) {
            return job.getDeadlineAt();
        }
        return job.getClosedAt();
    }

    private void requireCurrentUser(UUID userId) {
        if (!mentorModeAccessService.getCurrentUserId().equals(userId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot create a job for another user.");
        }
    }

    private void requireJobOwnerOrAdmin(Job job) {
        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        if (!mentorModeAccessService.isCurrentUserAdmin() && !job.getClient().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot manage another user's job.");
        }
    }

    private void ensureJobEditable(Job job) {
        if (job.getStatus() == JobStatus.IN_PROGRESS
                || job.getStatus() == JobStatus.COMPLETED
                || job.getStatus() == JobStatus.CANCELLED
                || hasActiveContract(job.getId())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This job can no longer be edited because an active deal already exists.");
        }
    }

    private void ensureNoActiveContract(UUID jobId, String message) {
        if (hasActiveContract(jobId)) {
            throw new AppException(ErrorCode.BAD_REQUEST, message);
        }
    }

    private boolean hasActiveContract(UUID jobId) {
        return contractRepository.existsByJobIdAndStatusIn(jobId, List.of(
                ContractStatus.ACTIVE,
                ContractStatus.PENDING_PAYMENT,
                ContractStatus.PAUSED,
                ContractStatus.IN_DISPUTE,
                ContractStatus.UNDER_REVIEW
        ));
    }

    private void validateManualStatusTransition(Job job, JobStatus nextStatus, LocalDateTime deadlineAt) {
        if (nextStatus == null || nextStatus == job.getStatus()) {
            return;
        }

        if (nextStatus == JobStatus.CLOSED) {
            if (job.getStatus() != JobStatus.OPEN && job.getStatus() != JobStatus.DRAFT) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Only draft or open jobs can be closed.");
            }
            ensureNoActiveContract(job.getId(), "You cannot close a job that already has an active contract.");
            return;
        }

        if (nextStatus == JobStatus.OPEN) {
            ensureNoActiveContract(job.getId(), "You cannot reopen a job while an active contract exists.");
            if (job.getStatus() == JobStatus.CANCELLED) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Cancelled jobs have already been refunded. Create or edit a funded request before publishing again.");
            }
            validateOpenJobRequirements(
                    job.getTitle(),
                    job.getDescription(),
                    job.getBudgetType(),
                    job.getJobType(),
                    job.getCategoryId(),
                    job.getCustomCategoryName(),
                    job.getRequiredSkills()
            );
            validateCategoryReference(job.getCategoryId());
            validateBudget(job.getBudgetType(), job.getBudgetMinMxc(), job.getBudgetMaxMxc(), job.getHourlyRateMxc(), job.getEstimatedHours());
            validateOpenJobDeadline(deadlineAt);
            return;
        }

        if (nextStatus == JobStatus.CANCELLED) {
            ensureNoActiveContract(job.getId(), "You cannot cancel a job while an active contract exists.");
            return;
        }

        if (nextStatus == JobStatus.EXPIRED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Expired status is derived from the deadline and cannot be set manually.");
        }

        if (nextStatus == JobStatus.IN_PROGRESS || nextStatus == JobStatus.COMPLETED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This status transition must be driven by contract actions.");
        }
    }

    private void validateOpenJobDeadline(LocalDateTime deadlineAt) {
        if (deadlineAt != null && !deadlineAt.isAfter(LocalDateTime.now())) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "The job deadline has passed. Extend the deadline before reopening or accepting proposals."
            );
        }
    }

    private String resolvePrimaryAttachment(String attachmentUrl, List<String> attachments) {
        String normalizedPrimary = jobMapper.normalizeText(attachmentUrl);
        if (normalizedPrimary != null) {
            return normalizedPrimary;
        }
        List<String> normalizedAttachments = normalizeList(attachments);
        return normalizedAttachments.isEmpty() ? null : normalizedAttachments.get(0);
    }

    private List<String> normalizeList(List<String> values) {
        List<String> normalized = jobMapper.normalizeList(values);
        return normalized != null ? normalized : new ArrayList<>();
    }

    private String normalizeText(String value) {
        return jobMapper.normalizeText(value);
    }

    private void syncJobReserveForCurrentState(Job job) {
        BigDecimal currentReserved = normalizeReserve(walletService.getJobReservedBalance(job.getId()));
        if (skipJobFundingForDemo) {
            walletService.releaseJobReserve(job.getClient().getId(), job.getId(), currentReserved);
            job.setReservedBudgetMxc(BigDecimal.ZERO);
            return;
        }
        if (job.getStatus() == JobStatus.OPEN) {
            BigDecimal requiredFunding = calculateRequiredFunding(job);
            walletService.syncJobReserve(job.getClient().getId(), job.getId(), currentReserved, requiredFunding);
            job.setReservedBudgetMxc(requiredFunding);
            return;
        }

        // CLOSED, CANCELLED, EXPIRED — release all reserved funds back to
        // the client wallet.  When a CLOSED job is later reopened (→ OPEN),
        // the OPEN branch above will re-reserve the required funding.
        walletService.releaseJobReserve(job.getClient().getId(), job.getId(), currentReserved);
        job.setReservedBudgetMxc(BigDecimal.ZERO);
    }

    private boolean isPreSelectionStatus(JobStatus status) {
        return status == JobStatus.OPEN;
    }

    private BigDecimal calculateRequiredFunding(Job job) {
        return calculateRequiredFunding(
                job.getBudgetType(),
                job.getBudgetMinMxc(),
                job.getBudgetMaxMxc(),
                job.getHourlyRateMxc(),
                job.getEstimatedHours()
        );
    }

    private BigDecimal calculateRequiredFunding(
            BudgetType type,
            BigDecimal min,
            BigDecimal max,
            BigDecimal hourly,
            BigDecimal estimatedHours
    ) {
        if (type == BudgetType.HOURLY) {
            if (hourly == null || estimatedHours == null) {
                return BigDecimal.ZERO;
            }
            return hourly.multiply(estimatedHours);
        }
        if (max != null) {
            return max;
        }
        if (min != null) {
            return min;
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal normalizeReserve(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        return amount;
    }

    private void validateBudget(BudgetType type, java.math.BigDecimal min, java.math.BigDecimal max, java.math.BigDecimal hourly, java.math.BigDecimal estimatedHours) {
        if (type == BudgetType.FIXED) {
            if (min == null && max == null) {
                throw new AppException(ErrorCode.VALIDATION_ERROR);
            }
        } else if (type == BudgetType.HOURLY) {
            if (hourly == null || estimatedHours == null || estimatedHours.compareTo(BigDecimal.ZERO) <= 0) {
                throw new AppException(ErrorCode.VALIDATION_ERROR);
            }
        }
    }

    private void validateOpenJobRequirements(
            String title,
            String description,
            BudgetType budgetType,
            JobType jobType,
            Integer categoryId,
            String customCategoryName,
            List<String> requiredSkills
    ) {
        if (title == null || title.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR);
        }
        if (description == null || description.isBlank() || description.trim().split("\\s+").length < 10) {
            throw new AppException(ErrorCode.VALIDATION_ERROR);
        }
        if (budgetType == null) {
            throw new AppException(ErrorCode.VALIDATION_ERROR);
        }
        if (jobType == null) {
            throw new AppException(ErrorCode.VALIDATION_ERROR);
        }
        if (categoryId == null && (customCategoryName == null || customCategoryName.isBlank())) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Job domain/category is required");
        }
    }

    private void validateCategoryReference(Integer categoryId) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Selected job category is no longer available. Please choose another category.");
        }
    }
}
