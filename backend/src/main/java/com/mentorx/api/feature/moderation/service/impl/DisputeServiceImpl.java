package com.mentorx.api.feature.moderation.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.job.entity.Contract;
import com.mentorx.api.feature.job.enums.ContractStatus;
import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.repository.ProposalRepository;
import com.mentorx.api.feature.moderation.dto.request.DisputeCreateRequest;
import com.mentorx.api.feature.moderation.dto.request.DisputeResolveRequest;
import com.mentorx.api.feature.moderation.dto.request.DisputeRespondRequest;
import com.mentorx.api.feature.moderation.dto.response.DisputeResponse;
import com.mentorx.api.feature.moderation.entity.Dispute;
import com.mentorx.api.feature.moderation.enums.DisputeStatus;
import com.mentorx.api.feature.moderation.repository.DisputeRepository;
import com.mentorx.api.feature.moderation.service.DisputeService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import com.mentorx.api.feature.moderation.enums.DisputeOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DisputeServiceImpl implements DisputeService {

    private final DisputeRepository disputeRepository;
    private final UserRepository userRepository;
    private final ContractRepository contractRepository;
    private final MentorModeAccessService mentorModeAccessService;
    private final WalletService walletService;
    private final JobRepository jobRepository;
    private final ProposalRepository proposalRepository;

    @Override
    @Transactional
    public DisputeResponse createDispute(DisputeCreateRequest request) {
        requireCurrentUser(request.initiatorId());
        User initiator = userRepository.findById(request.initiatorId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        User respondent = userRepository.findById(request.respondentId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        Contract contract = null;
        if (request.contractId() != null) {
            contract = contractRepository.findByIdForUpdate(request.contractId())
                    .orElseThrow(() -> new AppException(ErrorCode.CONTRACT_NOT_FOUND));
            validateContractDisputeAccess(contract, initiator, respondent);
            if (disputeRepository.existsByContractIdAndStatusIn(
                    contract.getId(),
                    java.util.List.of(
                            DisputeStatus.OPEN,
                            DisputeStatus.AWAITING_RESPONSE,
                            DisputeStatus.INVESTIGATING,
                            DisputeStatus.EVIDENCE_REVIEW,
                            DisputeStatus.IN_MEDIATION,
                            DisputeStatus.IN_ARBITRATION
                    )
            )) {
                throw new AppException(ErrorCode.DISPUTE_ALREADY_EXISTS);
            }
        } else if (request.jobId() != null) {
            var job = jobRepository.findById(request.jobId())
                    .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
            UUID clientId = job.getClient().getId();
            if (initiator.getId().equals(clientId)) {
                proposalRepository.findByJobIdAndMentorId(job.getId(), respondent.getId())
                        .orElseThrow(() -> new AppException(ErrorCode.ACCESS_DENIED,
                                "The respondent is not a mentor participating in this job."));
            } else {
                proposalRepository.findByJobIdAndMentorId(job.getId(), initiator.getId())
                        .orElseThrow(() -> new AppException(ErrorCode.ACCESS_DENIED,
                                "You are not a mentor participating in this job."));
                if (!respondent.getId().equals(clientId)) {
                    throw new AppException(ErrorCode.ACCESS_DENIED,
                            "A mentor may only open a job dispute with the job owner.");
                }
            }
        } else {
            throw new AppException(ErrorCode.BAD_REQUEST, "A dispute must reference a contract or job.");
        }

        Dispute dispute = new Dispute();
        dispute.setInitiator(initiator);
        dispute.setRespondent(respondent);
        dispute.setContractId(contract != null ? contract.getId() : request.contractId());
        dispute.setJobId(contract != null ? contract.getJob().getId() : request.jobId());
        dispute.setTitle(request.title());
        dispute.setDescription(request.description());
        dispute.setDisputeCategory(request.disputeCategory());
        dispute.setDisputedAmountMxc(request.disputedAmountMxc());
        dispute.setRefundRequestedMxc(request.refundRequestedMxc());
        if (contract != null) {
            dispute.setFundsInEscrow(Boolean.TRUE.equals(contract.getFundsInEscrow()));
            contract.setStatus(ContractStatus.IN_DISPUTE);
            contractRepository.save(contract);
        }

        if (request.evidenceUrls() != null && !request.evidenceUrls().isEmpty()) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("initiatorEvidenceUrls", request.evidenceUrls());
            dispute.setMetadata(metadata);
            dispute.setInitiatorEvidenceCount(request.evidenceUrls().size());
        }

        return toResponse(disputeRepository.save(dispute));
    }

    @Override
    public DisputeResponse getDisputeById(UUID disputeId) {
        Dispute dispute = findDispute(disputeId);
        requireDisputeReadAccess(dispute);
        return toResponse(dispute);
    }

    @Override
    public Page<DisputeResponse> getDisputesByUser(UUID userId, Pageable pageable) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        return disputeRepository.findByInitiatorIdOrRespondentId(userId, userId, pageable)
                .map(this::toResponse);
    }

    @Override
    public Page<DisputeResponse> getDisputeQueue(Pageable pageable) {
        if (!mentorModeAccessService.isCurrentUserAdminOrModerator()) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
        return disputeRepository.findAll(pageable).map(this::toResponse);
    }

    @Override
    @Transactional
    public DisputeResponse respondToDispute(UUID disputeId, DisputeRespondRequest request) {
        Dispute dispute = findDispute(disputeId);
        requireCurrentUser(dispute.getRespondent().getId());
        if (!dispute.isOpen()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A closed dispute cannot receive another response.");
        }
        
        dispute.setRespondentResponse(request.response());
        dispute.setRespondentRespondedAt(LocalDateTime.now());
        
        if (request.evidenceUrls() != null && !request.evidenceUrls().isEmpty()) {
            Map<String, Object> metadata = dispute.getMetadata();
            if (metadata == null) metadata = new HashMap<>();
            metadata.put("respondentEvidenceUrls", request.evidenceUrls());
            dispute.setMetadata(metadata);
            dispute.setRespondentEvidenceCount(request.evidenceUrls().size());
        }

        dispute.setStatus(DisputeStatus.INVESTIGATING);

        return toResponse(disputeRepository.save(dispute));
    }

    @Override
    @Transactional
    public DisputeResponse assignMediator(UUID disputeId, UUID mediatorId) {
        if (!mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only admins can assign a mediator.");
        }
        Dispute dispute = findDispute(disputeId);
        if (!dispute.isOpen()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A mediator cannot be assigned to a closed dispute.");
        }
        User mediator = userRepository.findById(mediatorId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        
        dispute.assignMediator(mediator);
        return toResponse(disputeRepository.save(dispute));
    }

    @Override
    @Transactional
    public DisputeResponse resolveDispute(UUID disputeId, DisputeResolveRequest request) {
        if (!mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only admins can resolve disputes.");
        }
        if (request.resolutionDetails() == null || request.resolutionDetails().isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Resolution details are required.");
        }
        Dispute dispute = disputeRepository.findByIdForUpdate(disputeId)
                .orElseThrow(() -> new AppException(ErrorCode.DISPUTE_NOT_FOUND));
        if (!dispute.isOpen()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Only an open dispute can be resolved.");
        }

        if (dispute.getContractId() == null) {
            dispute.resolve(request.outcome(), request.resolutionDetails().trim(), normalizeRefund(request.refundAmountMxc()));
            return toResponse(disputeRepository.save(dispute));
        }

        Contract contract = contractRepository.findByIdForUpdate(dispute.getContractId())
                .orElseThrow(() -> new AppException(ErrorCode.CONTRACT_NOT_FOUND));
        if (contract.getStatus() != ContractStatus.IN_DISPUTE) {
            throw new AppException(ErrorCode.BAD_REQUEST, "The linked contract is not in dispute.");
        }
        BigDecimal escrowAmount = contract.getAmountInEscrow() == null ? BigDecimal.ZERO : contract.getAmountInEscrow();
        if (!Boolean.TRUE.equals(contract.getFundsInEscrow()) || escrowAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "The linked contract has no escrow to settle.");
        }

        if (request.outcome() == DisputeOutcome.NO_OUTCOME) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A final outcome is required.");
        }
        if (request.outcome() == DisputeOutcome.ADDITIONAL_WORK_REQUIRED) {
            contract.setStatus(ContractStatus.ACTIVE);
            contractRepository.save(contract);
            dispute.resolve(request.outcome(), request.resolutionDetails().trim(), BigDecimal.ZERO);
            dispute.setFundsInEscrow(true);
            return toResponse(disputeRepository.save(dispute));
        }

        BigDecimal refundAmount = determineRefundAmount(dispute, request, contract, escrowAmount);
        BigDecimal mentorAmount = escrowAmount.subtract(refundAmount);
        if (refundAmount.compareTo(BigDecimal.ZERO) > 0) {
            walletService.processRefund(contract.getId(), contract.getClient().getId(), refundAmount);
        }
        if (mentorAmount.compareTo(BigDecimal.ZERO) > 0) {
            walletService.releaseContractPayment(
                    contract.getId(), contract.getMentor().getId(), mentorAmount,
                    "Release escrow after admin dispute resolution"
            );
        }

        contract.setAmountInEscrow(BigDecimal.ZERO);
        contract.setFundsInEscrow(false);
        contract.setAmountPaid((contract.getAmountPaid() == null ? BigDecimal.ZERO : contract.getAmountPaid()).add(mentorAmount));
        if (refundAmount.compareTo(escrowAmount) == 0) {
            contract.cancel(mentorModeAccessService.getCurrentUserWithRoles(), request.resolutionDetails().trim());
            contract.getJob().setStatus(JobStatus.OPEN);
            contract.getJob().setStatusReason("Reopened after full refund from dispute resolution.");
            contract.getJob().setClosedAt(null);
        } else {
            contract.complete();
            contract.getJob().setStatus(JobStatus.COMPLETED);
        }
        jobRepository.save(contract.getJob());
        contractRepository.save(contract);

        dispute.resolve(request.outcome(), request.resolutionDetails().trim(), refundAmount);
        dispute.setFundsInEscrow(false);
        return toResponse(disputeRepository.save(dispute));
    }

    private Dispute findDispute(UUID disputeId) {
        return disputeRepository.findById(disputeId)
                .orElseThrow(() -> new AppException(ErrorCode.DISPUTE_NOT_FOUND)); 
    }

    private void requireDisputeReadAccess(Dispute dispute) {
        if (mentorModeAccessService.isCurrentUserAdminOrModerator()) {
            return;
        }
        UUID actorId = mentorModeAccessService.getCurrentUserId();
        if (!actorId.equals(dispute.getInitiator().getId()) && !actorId.equals(dispute.getRespondent().getId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }

    private BigDecimal determineRefundAmount(
            Dispute dispute,
            DisputeResolveRequest request,
            Contract contract,
            BigDecimal escrowAmount
    ) {
        return switch (request.outcome()) {
            case FULL_REFUND, CONTRACT_CANCELLED -> escrowAmount;
            case NO_REFUND, INVALID_DISPUTE -> BigDecimal.ZERO;
            case FAVOR_INITIATOR -> contract.getClient().getId().equals(dispute.getInitiator().getId())
                    ? escrowAmount : BigDecimal.ZERO;
            case FAVOR_RESPONDENT -> contract.getClient().getId().equals(dispute.getRespondent().getId())
                    ? escrowAmount : BigDecimal.ZERO;
            case PARTIAL_REFUND, COMPROMISE, MUTUAL_AGREEMENT -> validatePartialRefund(request.refundAmountMxc(), escrowAmount);
            default -> throw new AppException(ErrorCode.BAD_REQUEST, "Unsupported financial dispute outcome.");
        };
    }

    private BigDecimal validatePartialRefund(BigDecimal requested, BigDecimal escrowAmount) {
        BigDecimal amount = normalizeRefund(requested);
        if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.compareTo(escrowAmount) >= 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Partial refund must be greater than zero and less than escrow.");
        }
        return amount;
    }

    private BigDecimal normalizeRefund(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private void requireCurrentUser(UUID userId) {
        if (!mentorModeAccessService.getCurrentUserId().equals(userId) && !mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot act on behalf of another user.");
        }
    }

    private void validateContractDisputeAccess(Contract contract, User initiator, User respondent) {
        boolean initiatorIsParty = contract.getClient().getId().equals(initiator.getId()) || contract.getMentor().getId().equals(initiator.getId());
        boolean respondentIsCounterparty =
                (contract.getClient().getId().equals(initiator.getId()) && contract.getMentor().getId().equals(respondent.getId()))
                        || (contract.getMentor().getId().equals(initiator.getId()) && contract.getClient().getId().equals(respondent.getId()));

        if (!initiatorIsParty || !respondentIsCounterparty) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "This dispute must be opened between the two contract parties.");
        }

        if (!(contract.getStatus() == ContractStatus.ACTIVE
                || contract.getStatus() == ContractStatus.IN_DISPUTE
                || contract.getStatus() == ContractStatus.UNDER_REVIEW)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Disputes can only be opened for active or already-reviewed contracts.");
        }
    }

    @SuppressWarnings("unchecked")
    private DisputeResponse toResponse(Dispute dispute) {
        java.util.List<String> evidenceUrls = new java.util.ArrayList<>();
        if (dispute.getMetadata() != null) {
            if (dispute.getMetadata().containsKey("initiatorEvidenceUrls")) {
                evidenceUrls.addAll((java.util.List<String>) dispute.getMetadata().get("initiatorEvidenceUrls"));
            }
            if (dispute.getMetadata().containsKey("respondentEvidenceUrls")) {
                evidenceUrls.addAll((java.util.List<String>) dispute.getMetadata().get("respondentEvidenceUrls"));
            }
        }

        return new DisputeResponse(
                dispute.getId(),
                dispute.getInitiator().getId(),
                dispute.getInitiator().getFullName(),
                dispute.getRespondent().getId(),
                dispute.getRespondent().getFullName(),
                dispute.getContractId(),
                dispute.getJobId(),
                dispute.getTitle(),
                dispute.getDescription(),
                dispute.getDisputeCategory(),
                dispute.getStatus(),
                dispute.getPriorityLevel(),
                dispute.getDisputedAmountMxc(),
                dispute.getRefundRequestedMxc(),
                dispute.getMediator() != null ? dispute.getMediator().getId() : null,
                dispute.getMediatorAssignedAt(),
                dispute.getRespondentNotifiedAt(),
                dispute.getRespondentRespondedAt(),
                dispute.getRespondentResponse(),
                dispute.getResponseDeadline(),
                dispute.getMediationStartedAt(),
                dispute.getResolvedAt(),
                dispute.getOutcome(),
                dispute.getResolutionDetails(),
                dispute.getRefundAmountMxc(),
                dispute.getFundsInEscrow(),
                dispute.getEscrowRecordId(),
                evidenceUrls,
                dispute.getInitiatorEvidenceCount(),
                dispute.getRespondentEvidenceCount(),
                dispute.getRequiresArbitration(),
                dispute.getCreatedAt(),
                dispute.getUpdatedAt()
        );
    }
}
