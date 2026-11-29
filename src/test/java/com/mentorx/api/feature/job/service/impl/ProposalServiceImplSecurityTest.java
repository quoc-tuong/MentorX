package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.job.dto.request.ProposalCreateRequest;
import com.mentorx.api.feature.job.dto.response.ProposalResponse;
import com.mentorx.api.feature.job.entity.Contract;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.entity.Proposal;
import com.mentorx.api.feature.job.enums.ProposalStatus;
import com.mentorx.api.feature.job.mapper.ProposalMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.repository.ProposalNegotiationRepository;
import com.mentorx.api.feature.job.repository.ProposalRepository;
import com.mentorx.api.feature.notification.service.NotificationService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProposalServiceImplSecurityTest {

    private ProposalRepository proposalRepository;
    private JobRepository jobRepository;
    private ContractRepository contractRepository;
    private ProposalNegotiationRepository proposalNegotiationRepository;
    private WalletService walletService;
    private MentorModeAccessService accessService;
    private ProposalServiceImpl service;

    @BeforeEach
    void setUp() {
        proposalRepository = mock(ProposalRepository.class);
        jobRepository = mock(JobRepository.class);
        contractRepository = mock(ContractRepository.class);
        proposalNegotiationRepository = mock(ProposalNegotiationRepository.class);
        walletService = mock(WalletService.class);
        accessService = mock(MentorModeAccessService.class);
        ProposalMapper proposalMapper = Mappers.getMapper(ProposalMapper.class);
        ReflectionTestUtils.setField(proposalMapper, "jobMapper", Mappers.getMapper(com.mentorx.api.feature.job.mapper.JobMapper.class));
        service = new ProposalServiceImpl(
                proposalRepository,
                jobRepository,
                mock(UserRepository.class),
                contractRepository,
                proposalNegotiationRepository,
                accessService,
                mock(org.springframework.context.ApplicationEventPublisher.class),
                walletService,
                proposalMapper
        );
    }

    @Test
    void getByIdRejectsUnrelatedAuthenticatedUser() {
        UUID proposalId = UUID.randomUUID();
        Proposal proposal = proposal(UUID.randomUUID(), UUID.randomUUID());
        when(proposalRepository.findById(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception = assertThrows(AppException.class, () -> service.getById(proposalId));

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
    }

    @Test
    void getByJobRejectsUserWhoDoesNotOwnJob() {
        UUID jobId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception = assertThrows(
                AppException.class,
                () -> service.getByJob(jobId, PageRequest.of(0, 20))
        );

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(proposalRepository, never()).findByJobId(jobId, PageRequest.of(0, 20));
    }

    @Test
    void getByJobAndMentorRejectsUnrelatedAuthenticatedUser() {
        UUID jobId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job(UUID.randomUUID())));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception = assertThrows(
                AppException.class,
                () -> service.getByJobAndMentor(jobId, mentorId)
        );

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(proposalRepository, never()).findByJobIdAndMentorId(jobId, mentorId);
    }

    @Test
    void getByIdReturnsDetachedCopyOfRequiredSkillsInJobSummary() {
        UUID proposalId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(clientId);
        List<String> requiredSkills = new ArrayList<>(List.of("Java", "Spring Boot"));
        job.setRequiredSkills(requiredSkills);

        Proposal proposal = new Proposal();
        proposal.setJob(job);
        User mentor = new User();
        mentor.setId(mentorId);
        mentor.setFullName("Mentor");
        proposal.setMentor(mentor);

        when(proposalRepository.findById(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        ProposalResponse response = service.getById(proposalId);

        assertEquals(List.of("Java", "Spring Boot"), response.jobSummary().requiredSkills());
        assertNotSame(requiredSkills, response.jobSummary().requiredSkills());
    }

    @Test
    void submitRejectsProposalWhenJobDeadlineHasPassed() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().minusMinutes(1));

        Proposal proposal = proposal(job.getClient().getId(), mentorId);
        proposal.setId(proposalId);
        proposal.setJob(job);
        proposal.setStatus(ProposalStatus.DRAFT);
        proposal.setDeadlineAt(LocalDateTime.now().minusMinutes(1));

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(jobRepository.findByIdForUpdate(job.getId())).thenReturn(Optional.of(job));
        when(contractRepository.findByJobIdAndStatusInForUpdate(any(UUID.class), any())).thenReturn(List.of());
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        AppException exception = assertThrows(AppException.class, () -> service.submit(proposalId));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(proposal);
    }

    @Test
    void submitIncrementsSubmissionCountWhenProposalIsSubmitted() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        job.setId(UUID.randomUUID());
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().plusDays(1));
        job.setProposalCount(0);

        Proposal proposal = proposal(job.getClient().getId(), mentorId);
        proposal.setId(proposalId);
        proposal.setJob(job);
        proposal.setStatus(ProposalStatus.DRAFT);
        proposal.setDeadlineAt(LocalDateTime.now().plusHours(1));
        proposal.setSubmissionCount(0);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(jobRepository.findByIdForUpdate(job.getId())).thenReturn(Optional.of(job));
        when(contractRepository.findByJobIdAndStatusInForUpdate(any(UUID.class), any())).thenReturn(List.of());
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        service.submit(proposalId);

        assertEquals(ProposalStatus.SUBMITTED, proposal.getStatus());
        assertEquals(1, proposal.getSubmissionCount());
        verify(proposalRepository).save(proposal);
    }

    @Test
    void acceptUsesLedgerHeldAmountInsteadOfStaleJobSnapshot() {
        UUID proposalId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(clientId);
        job.setId(jobId);
        job.setStatus(JobStatus.OPEN);
        job.setReservedBudgetMxc(BigDecimal.ZERO);
        job.setDeadlineAt(LocalDateTime.now().plusDays(3));

        Proposal proposal = proposal(clientId, mentorId);
        proposal.setId(proposalId);
        proposal.setJob(job);
        proposal.setStatus(ProposalStatus.SUBMITTED);
        proposal.setProposedAmount(BigDecimal.valueOf(17));
        proposal.setCoverLetter("I can deliver this work with a clear and testable implementation.");
        proposal.setDeadlineAt(LocalDateTime.now().plusDays(2));
        proposal.getMentor().setMentorStatus(com.mentorx.api.common.enums.MentorStatus.APPROVED);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(contractRepository.findByProposalId(proposalId)).thenReturn(Optional.empty());
        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));
        when(contractRepository.findByJobIdAndStatusInForUpdate(eq(jobId), any())).thenReturn(List.of());
        when(proposalNegotiationRepository.findLatestByProposalId(proposalId)).thenReturn(Optional.empty());
        when(walletService.getJobReservedBalance(jobId)).thenReturn(BigDecimal.valueOf(12));
        when(contractRepository.save(any())).thenAnswer(invocation -> {
            Contract contract = invocation.getArgument(0);
            contract.setId(UUID.randomUUID());
            return contract;
        });
        when(proposalRepository.save(proposal)).thenReturn(proposal);
        when(proposalRepository.findByJobId(jobId)).thenReturn(List.of(proposal));

        service.accept(proposalId);

        verify(walletService).processJobPayment(
                eq(clientId),
                eq(jobId),
                any(UUID.class),
                eq(BigDecimal.valueOf(12)),
                eq(BigDecimal.valueOf(17))
        );
    }

    @Test
    void submitRejectsWhenSubmissionLimitReached() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        job.setId(UUID.randomUUID());
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().plusDays(1));

        Proposal proposal = proposal(job.getClient().getId(), mentorId);
        proposal.setId(proposalId);
        proposal.setJob(job);
        proposal.setStatus(ProposalStatus.WITHDRAWN);
        proposal.setDeadlineAt(LocalDateTime.now().plusHours(1));
        proposal.setSubmissionCount(Proposal.MAX_SUBMISSIONS_PER_JOB);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(jobRepository.findByIdForUpdate(job.getId())).thenReturn(Optional.of(job));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        AppException exception = assertThrows(AppException.class, () -> service.submit(proposalId));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(any(Proposal.class));
        verify(jobRepository, never()).save(job);
    }

    @Test
    void createRejectsProposalDeadlineAfterClientDeadlineWithoutSavingDraft() {
        UUID jobId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        job.setId(jobId);
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().plusDays(1));
        ProposalCreateRequest request = proposalRequest(jobId, mentorId, job.getDeadlineAt().plusMinutes(1));

        when(accessService.getCurrentUserId()).thenReturn(mentorId);
        when(proposalRepository.findByJobIdAndMentorId(jobId, mentorId)).thenReturn(Optional.empty());
        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));

        AppException exception = assertThrows(AppException.class, () -> service.create(request));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(any(Proposal.class));
    }

    @Test
    void updateRejectsProposalDeadlineAfterClientDeadlineWithoutSavingDraft() {
        UUID proposalId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Job job = job(UUID.randomUUID());
        job.setId(jobId);
        job.setStatus(JobStatus.OPEN);
        job.setDeadlineAt(LocalDateTime.now().plusDays(1));
        Proposal proposal = proposal(job.getClient().getId(), mentorId);
        proposal.setId(proposalId);
        proposal.setJob(job);
        proposal.setStatus(ProposalStatus.DRAFT);
        ProposalCreateRequest request = proposalRequest(jobId, mentorId, job.getDeadlineAt().plusMinutes(1));

        when(proposalRepository.findById(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        AppException exception = assertThrows(AppException.class, () -> service.update(proposalId, request));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(any(Proposal.class));
    }

    @Test
    void withdrawStoresReasonAndTimestamp() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Proposal proposal = proposal(UUID.randomUUID(), mentorId);
        proposal.setId(proposalId);
        proposal.setStatus(ProposalStatus.SUBMITTED);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        service.withdraw(proposalId, "  I need to correct the proposed timeline.  ");

        assertEquals(ProposalStatus.WITHDRAWN, proposal.getStatus());
        assertEquals("I need to correct the proposed timeline.", proposal.getWithdrawalReason());
        assertNotNull(proposal.getWithdrawnAt());
        verify(proposalRepository).save(proposal);
    }

    @Test
    void withdrawRejectsAProposalThatWasAlreadyWithdrawn() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Proposal proposal = proposal(UUID.randomUUID(), mentorId);
        proposal.setId(proposalId);
        proposal.setStatus(ProposalStatus.WITHDRAWN);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        AppException exception = assertThrows(AppException.class, () -> service.withdraw(proposalId, "I need to correct this proposal."));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(proposal);
    }

    @Test
    void withdrawRejectsMissingReasonWithoutSaving() {
        UUID proposalId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Proposal proposal = proposal(UUID.randomUUID(), mentorId);
        proposal.setId(proposalId);
        proposal.setStatus(ProposalStatus.SUBMITTED);

        when(proposalRepository.findByIdForUpdate(proposalId)).thenReturn(Optional.of(proposal));
        when(accessService.getCurrentUserId()).thenReturn(mentorId);

        AppException exception = assertThrows(AppException.class, () -> service.withdraw(proposalId, "short"));

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verify(proposalRepository, never()).save(any(Proposal.class));
    }

    private Proposal proposal(UUID clientId, UUID mentorId) {
        Proposal proposal = new Proposal();
        proposal.setJob(job(clientId));
        User mentor = new User();
        mentor.setId(mentorId);
        proposal.setMentor(mentor);
        return proposal;
    }

    private Job job(UUID clientId) {
        User client = new User();
        client.setId(clientId);
        Job job = new Job();
        job.setClient(client);
        return job;
    }

    private ProposalCreateRequest proposalRequest(UUID jobId, UUID mentorId, LocalDateTime deadlineAt) {
        return new ProposalCreateRequest(
                jobId,
                mentorId,
                "I can deliver this work with relevant experience.",
                BigDecimal.valueOf(22),
                null,
                null,
                deadlineAt,
                null,
                null,
                null,
                null,
                "Spring Boot and React delivery experience.",
                null,
                null,
                null,
                null
        );
    }
}
