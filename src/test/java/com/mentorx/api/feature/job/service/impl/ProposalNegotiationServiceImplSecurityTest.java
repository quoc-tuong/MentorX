package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.entity.Proposal;
import com.mentorx.api.feature.job.mapper.NegotiationMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.repository.ProposalNegotiationRepository;
import com.mentorx.api.feature.job.repository.ProposalRepository;
import com.mentorx.api.feature.notification.service.NotificationService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyList;

class ProposalNegotiationServiceImplSecurityTest {

    private ProposalNegotiationRepository negotiationRepository;
    private ProposalRepository proposalRepository;
    private MentorModeAccessService accessService;
    private ProposalNegotiationServiceImpl service;

    @BeforeEach
    void setUp() {
        negotiationRepository = mock(ProposalNegotiationRepository.class);
        proposalRepository = mock(ProposalRepository.class);
        accessService = mock(MentorModeAccessService.class);
        service = new ProposalNegotiationServiceImpl(
                negotiationRepository,
                proposalRepository,
                mock(ContractRepository.class),
                mock(JobRepository.class),
                mock(UserRepository.class),
                mock(org.springframework.context.ApplicationEventPublisher.class),
                accessService,
                Mappers.getMapper(NegotiationMapper.class)
        );
    }

    @Test
    void getByProposalRejectsUnrelatedAuthenticatedUser() {
        UUID proposalId = UUID.randomUUID();
        when(proposalRepository.findById(proposalId))
                .thenReturn(Optional.of(proposal(UUID.randomUUID(), UUID.randomUUID())));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception = assertThrows(AppException.class, () -> service.getByProposal(proposalId));

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(negotiationRepository, never()).findByProposalIdOrderByCreatedAtAsc(proposalId);
    }

    @Test
    void getLatestByProposalRejectsUnrelatedAuthenticatedUser() {
        UUID proposalId = UUID.randomUUID();
        when(proposalRepository.findById(proposalId))
                .thenReturn(Optional.of(proposal(UUID.randomUUID(), UUID.randomUUID())));
        when(accessService.getCurrentUserId()).thenReturn(UUID.randomUUID());

        AppException exception = assertThrows(AppException.class, () -> service.getLatestByProposal(proposalId));

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(negotiationRepository, never()).findLatestByProposalId(proposalId);
    }

    @Test
    void getLatestByProposalsRejectsBatchContainingUnrelatedProposal() {
        UUID allowedProposalId = UUID.randomUUID();
        UUID unrelatedProposalId = UUID.randomUUID();
        UUID currentUserId = UUID.randomUUID();
        Proposal allowed = proposal(currentUserId, UUID.randomUUID());
        allowed.setId(allowedProposalId);
        Proposal unrelated = proposal(UUID.randomUUID(), UUID.randomUUID());
        unrelated.setId(unrelatedProposalId);

        when(proposalRepository.findByIdIn(anyList())).thenReturn(List.of(allowed, unrelated));
        when(accessService.getCurrentUserId()).thenReturn(currentUserId);

        AppException exception = assertThrows(
                AppException.class,
                () -> service.getLatestByProposals(Set.of(allowedProposalId, unrelatedProposalId))
        );

        assertEquals(ErrorCode.ACCESS_DENIED, exception.getErrorCode());
        verify(negotiationRepository, never()).findLatestByProposalIds(anyList());
    }

    private Proposal proposal(UUID clientId, UUID mentorId) {
        User client = new User();
        client.setId(clientId);
        Job job = new Job();
        job.setClient(client);

        User mentor = new User();
        mentor.setId(mentorId);
        Proposal proposal = new Proposal();
        proposal.setJob(job);
        proposal.setMentor(mentor);
        return proposal;
    }
}
