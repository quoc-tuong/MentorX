package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.entity.Contract;
import com.mentorx.api.feature.job.enums.ContractStatus;
import com.mentorx.api.feature.job.dto.response.ContractResponse;
import com.mentorx.api.feature.job.mapper.ContractMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.repository.ProposalRepository;
import com.mentorx.api.feature.notification.service.NotificationService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class ContractServiceImplSecurityTest {

    private ContractRepository contractRepository;
    private JobRepository jobRepository;
    private WalletService walletService;
    private MentorModeAccessService accessService;
    private ContractServiceImpl service;

    @BeforeEach
    void setUp() {
        contractRepository = mock(ContractRepository.class);
        jobRepository = mock(JobRepository.class);
        walletService = mock(WalletService.class);
        accessService = mock(MentorModeAccessService.class);
        ContractMapper contractMapper = Mappers.getMapper(ContractMapper.class);
        ReflectionTestUtils.setField(contractMapper, "jobMapper", Mappers.getMapper(com.mentorx.api.feature.job.mapper.JobMapper.class));
        service = new ContractServiceImpl(
                contractRepository,
                jobRepository,
                mock(ProposalRepository.class),
                mock(UserRepository.class),
                walletService,
                mock(org.springframework.context.ApplicationEventPublisher.class),
                accessService,
                contractMapper
        );
    }

    @Test
    void getByJobRejectsUnrelatedAuthenticatedUser() {
        UUID jobId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();
        User client = new User();
        client.setId(UUID.randomUUID());
        Job job = new Job();
        job.setClient(client);

        when(accessService.getCurrentUserId()).thenReturn(currentUserId);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(contractRepository.findByJobIdAndMentorId(jobId, currentUserId, PageRequest.of(0, 20)))
                .thenReturn(Page.empty());

        AppException exception = assertThrows(
                AppException.class,
                () -> service.getByJob(jobId, PageRequest.of(0, 20))
        );

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
    }

    @Test
    void clientCannotReleaseEscrowBeforeMentorSubmitsCompletion() {
        UUID contractId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        Contract contract = fundedContract(clientId, UUID.randomUUID());
        contract.setStatus(ContractStatus.ACTIVE);

        when(accessService.getCurrentUserId()).thenReturn(clientId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);
        when(contractRepository.findByIdForUpdate(contractId)).thenReturn(Optional.of(contract));

        AppException exception = assertThrows(
                AppException.class,
                () -> service.complete(contractId)
        );

        assertEquals(ErrorCode.BAD_REQUEST, exception.getErrorCode());
        verifyNoInteractions(walletService);
    }

    @Test
    void assignedMentorSubmissionMovesContractToReviewAndMarksLateDelivery() {
        UUID contractId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        Contract contract = fundedContract(clientId, mentorId);
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setDeadlineAt(LocalDateTime.now().minusMinutes(1));

        when(accessService.getCurrentUserId()).thenReturn(mentorId);
        when(accessService.isCurrentUserAdmin()).thenReturn(false);
        when(contractRepository.findByIdForUpdate(contractId)).thenReturn(Optional.of(contract));
        when(contractRepository.save(any(Contract.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ContractResponse response = service.submitCompletion(contractId);

        assertEquals(ContractStatus.UNDER_REVIEW, contract.getStatus());
        assertEquals(Boolean.TRUE, response.mentorSubmittedLate());
        assertEquals(Boolean.TRUE, response.overdue());
    }

    private Contract fundedContract(UUID clientId, UUID mentorId) {
        User client = new User();
        client.setId(clientId);
        client.setFullName("Client");
        User mentor = new User();
        mentor.setId(mentorId);
        mentor.setFullName("Mentor");
        Job job = new Job();
        job.setId(UUID.randomUUID());
        job.setTitle("Test job");
        job.setClient(client);
        job.setStatus(com.mentorx.api.common.enums.JobStatus.IN_PROGRESS);

        Contract contract = new Contract();
        contract.setId(UUID.randomUUID());
        contract.setJob(job);
        contract.setClient(client);
        contract.setMentor(mentor);
        contract.setTitle("Test contract");
        contract.setDescription("Test description");
        contract.setTotalAmount(BigDecimal.TEN);
        contract.setAmountInEscrow(BigDecimal.TEN);
        contract.setAmountPaid(BigDecimal.ZERO);
        contract.setFundsInEscrow(true);
        contract.setMilestoneCount(0);
        contract.setCompletedMilestoneCount(0);
        contract.setProgressPercentage(0);
        return contract;
    }
}
