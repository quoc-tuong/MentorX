package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.job.dto.request.JobCreateRequest;
import com.mentorx.api.feature.job.dto.response.JobResponse;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.mapper.JobMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.system.repository.CategoryRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.job.dto.request.JobUpdateRequest;

class JobServiceImplExpirationConsistencyTest {

    private JobRepository jobRepository;
    private MentorModeAccessService accessService;
    private JobServiceImpl service;
    private ContractRepository contractRepository;
    private WalletService walletService;
    private UserRepository userRepository;
    private CategoryRepository categoryRepository;

    @BeforeEach
    void setUp() {
        jobRepository = mock(JobRepository.class);
        accessService = mock(MentorModeAccessService.class);
        contractRepository = mock(ContractRepository.class);
        walletService = mock(WalletService.class);
        userRepository = mock(UserRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        service = new JobServiceImpl(
                jobRepository,
                userRepository,
                categoryRepository,
                contractRepository,
                accessService,
                walletService,
                Mappers.getMapper(JobMapper.class)
        );
    }

    @Test
    void getByIdReturnsExpiredStatusWhenOpenJobDeadlineHasPassed() {
        UUID jobId = UUID.randomUUID();
        Job job = overdueOpenJob(jobId, UUID.randomUUID());

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));

        JobResponse response = service.getById(jobId);

        assertEquals(JobStatus.EXPIRED, response.status());
        assertEquals(job.getDeadlineAt(), response.closedAt());
    }

    @Test
    void getByClientReturnsExpiredStatusForOverdueOpenJobs() {
        UUID clientId = UUID.randomUUID();
        Job job = overdueOpenJob(UUID.randomUUID(), clientId);

        when(jobRepository.findByClientId(clientId, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(job), PageRequest.of(0, 20), 1));

        JobResponse response = service.getByClient(clientId, PageRequest.of(0, 20)).getContent().get(0);

        assertEquals(JobStatus.EXPIRED, response.status());
        assertNotNull(response.closedAt());
    }

    @Test
    void updateRejectsManualExpiredStatus() {
        UUID clientId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        Job job = overdueOpenJob(jobId, clientId);

        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(accessService.isCurrentUserAdminOrModerator()).thenReturn(false);
        when(contractRepository.existsByJobIdAndStatusIn(org.mockito.ArgumentMatchers.eq(jobId), org.mockito.ArgumentMatchers.anyList()))
                .thenReturn(false);

        AppException exception = assertThrows(
                AppException.class,
                () -> service.update(jobId, new JobUpdateRequest(
                        null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null,
                        null, null, null, null, null, JobStatus.EXPIRED, null, null, null
                ))
        );

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
    }

    @Test
    void createDraftAllowsNullAttachments() {
        UUID clientId = UUID.randomUUID();
        User client = new User();
        client.setId(clientId);
        client.setFullName("Client");

        JobCreateRequest request = new JobCreateRequest(
                clientId,
                null,
                null,
                com.mentorx.api.common.enums.JobType.FREELANCE_PROJECT,
                "Review my portfolio",
                "Need a mentor to review my portfolio before applications and improve the final presentation.",
                List.of("Java"),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                com.mentorx.api.common.enums.BudgetType.FIXED,
                BigDecimal.valueOf(50),
                BigDecimal.valueOf(100),
                null,
                null,
                LocalDateTime.now().plusDays(7),
                null,
                null,
                null,
                null,
                null,
                JobStatus.DRAFT,
                null,
                null
        );

        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(userRepository.findById(clientId)).thenReturn(Optional.of(client));
        when(jobRepository.save(any(Job.class))).thenAnswer(invocation -> {
            Job saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        JobResponse response = service.create(request);

        assertEquals(JobStatus.DRAFT, response.status());
        assertEquals(List.of(), response.attachments());
        verifyNoInteractions(walletService);
    }

    @Test
    void createOpenRejectsUnknownCategoryBeforeDatabaseConstraint() {
        UUID clientId = UUID.randomUUID();
        int staleCategoryId = 999_999;

        JobCreateRequest request = openCreateRequest(clientId, staleCategoryId);

        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(categoryRepository.existsById(staleCategoryId)).thenReturn(false);

        AppException exception = assertThrows(AppException.class, () -> service.create(request));

        assertEquals(ErrorCode.VALIDATION_ERROR, exception.getErrorCode());
        verify(categoryRepository).existsById(staleCategoryId);
        verifyNoInteractions(userRepository, walletService);
        verifyNoMoreInteractions(jobRepository);
    }

    @Test
    void updateStatusClosedReleasesJobReserve() {
        UUID clientId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        Job job = fundedOpenJob(jobId, clientId, BigDecimal.valueOf(100));

        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);
        when(contractRepository.existsByJobIdAndStatusIn(eq(jobId), any())).thenReturn(false);
        when(walletService.getJobReservedBalance(jobId)).thenReturn(BigDecimal.valueOf(100));
        when(jobRepository.save(job)).thenReturn(job);

        JobResponse response = service.updateStatus(jobId, JobStatus.CLOSED, "Need more time to review applicants");

        assertEquals(JobStatus.CLOSED, response.status());
        assertEquals(BigDecimal.ZERO, job.getReservedBudgetMxc());
        verify(walletService).releaseJobReserve(clientId, jobId, BigDecimal.valueOf(100));
    }

    @Test
    void updateStatusCancelledRefundsHeldJobReserve() {
        UUID clientId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        Job job = fundedOpenJob(jobId, clientId, BigDecimal.valueOf(100));

        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);
        when(contractRepository.existsByJobIdAndStatusIn(eq(jobId), any())).thenReturn(false);
        when(walletService.getJobReservedBalance(jobId)).thenReturn(BigDecimal.valueOf(100));
        when(jobRepository.save(job)).thenReturn(job);

        JobResponse response = service.updateStatus(jobId, JobStatus.CANCELLED, "No suitable mentor found");

        assertEquals(JobStatus.CANCELLED, response.status());
        assertEquals(BigDecimal.ZERO, job.getReservedBudgetMxc());
        verify(walletService).releaseJobReserve(clientId, jobId, BigDecimal.valueOf(100));
    }

    @Test
    void cancelledJobCannotBeReopenedAfterRefund() {
        UUID clientId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        Job job = fundedOpenJob(jobId, clientId, BigDecimal.ZERO);
        job.setStatus(JobStatus.CANCELLED);

        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);
        when(contractRepository.existsByJobIdAndStatusIn(eq(jobId), any())).thenReturn(false);

        AppException exception = assertThrows(
                AppException.class,
                () -> service.updateStatus(jobId, JobStatus.OPEN, null)
        );

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(walletService, never()).syncJobReserve(any(), any(), any(), any());
    }

    @Test
    void moderatorCannotMutateJobStatusBecauseItCanMoveFunds() {
        UUID clientId = UUID.randomUUID();
        UUID moderatorId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        Job job = fundedOpenJob(jobId, clientId, BigDecimal.valueOf(100));

        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(moderatorId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);

        AppException exception = assertThrows(
                AppException.class,
                () -> service.updateStatus(jobId, JobStatus.CANCELLED, "Moderation cleanup")
        );

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(walletService, never()).releaseJobReserve(any(), any(), any());
    }

    private Job overdueOpenJob(UUID jobId, UUID clientId) {
        User client = new User();
        client.setId(clientId);
        client.setFullName("Client");

        Job job = new Job();
        job.setId(jobId);
        job.setClient(client);
        job.setTitle("Review CV");
        job.setDescription("Need a mentor to review CV and improve job application outcomes quickly.");
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().minusDays(2));
        return job;
    }

    private Job fundedOpenJob(UUID jobId, UUID clientId, BigDecimal reservedBudgetMxc) {
        Job job = overdueOpenJob(jobId, clientId);
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().plusDays(7));
        job.setBudgetType(com.mentorx.api.common.enums.BudgetType.FIXED);
        job.setBudgetMaxMxc(BigDecimal.valueOf(100));
        job.setReservedBudgetMxc(reservedBudgetMxc);
        return job;
    }

    private JobCreateRequest openCreateRequest(UUID clientId, Integer categoryId) {
        return new JobCreateRequest(
                clientId,
                categoryId,
                null,
                com.mentorx.api.common.enums.JobType.FREELANCE_PROJECT,
                "Review my portfolio",
                "Need a mentor to review my portfolio before applications and improve the final presentation.",
                List.of("Java"),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                com.mentorx.api.common.enums.BudgetType.FIXED,
                BigDecimal.valueOf(50),
                BigDecimal.valueOf(100),
                null,
                null,
                LocalDateTime.now().plusDays(7),
                null,
                null,
                null,
                null,
                null,
                JobStatus.OPEN,
                null,
                null
        );
    }
}
