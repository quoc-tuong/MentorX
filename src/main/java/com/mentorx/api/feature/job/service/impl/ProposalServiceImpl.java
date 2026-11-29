package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.enums.JobStatus;
import com.mentorx.api.feature.job.dto.request.ProposalCreateRequest;
import com.mentorx.api.feature.job.dto.response.ProposalResponse;
import com.mentorx.api.feature.job.entity.Contract;
import com.mentorx.api.feature.job.entity.Job;
import com.mentorx.api.feature.job.entity.Proposal;
import com.mentorx.api.feature.job.entity.ProposalNegotiation;
import com.mentorx.api.feature.job.enums.ContractStatus;
import com.mentorx.api.feature.job.enums.ProposalStatus;
import com.mentorx.api.feature.job.mapper.ProposalMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.JobRepository;
import com.mentorx.api.feature.job.repository.ProposalNegotiationRepository;
import com.mentorx.api.feature.job.repository.ProposalRepository;
import com.mentorx.api.feature.job.service.ProposalService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.common.event.NotificationEvent;
import com.mentorx.api.feature.notification.enums.NotificationType;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.mentorx.api.feature.wallet.service.WalletService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProposalServiceImpl implements ProposalService {

    private final ProposalRepository proposalRepository;
    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final ContractRepository contractRepository;
    private final ProposalNegotiationRepository proposalNegotiationRepository;
    private final MentorModeAccessService mentorModeAccessService;
    private final ApplicationEventPublisher eventPublisher;
    private final WalletService walletService;
    private final ProposalMapper proposalMapper;

    @Override
    @Transactional
    public ProposalResponse create(ProposalCreateRequest request) {
        requireCurrentMentor(request.mentorId());
        mentorModeAccessService.requireApprovedMentorContentAccess(request.mentorId());
        if (proposalRepository.findByJobIdAndMentorId(request.jobId(), request.mentorId()).isPresent()) {
            throw new AppException(ErrorCode.PROPOSAL_ALREADY_EXISTS);
        }
        
        Job job = jobRepository.findByIdForUpdate(request.jobId())
                .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));

        if (job.getStatus() != JobStatus.OPEN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot propose to a job that is not open.");
        }
        ensureJobAcceptingProposals(job);
        validateDeadline(request.deadlineAt(), job);
        ensureNoActiveContract(job.getId());

        if (job.getClient().getId().equals(request.mentorId())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Client cannot submit a proposal to their own job.");
        }
                
        User mentor = userRepository.findById(request.mentorId())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        Proposal proposal = new Proposal();
        proposal.setJob(job);
        proposal.setMentor(mentor);
        proposal.setStatus(ProposalStatus.DRAFT);
        proposalMapper.updateFromRequest(request, proposal);
        
        return proposalMapper.toResponse(proposalRepository.save(proposal));
    }

    @Override
    public ProposalResponse getById(UUID proposalId) {
        Proposal proposal = findProposal(proposalId);
        requireProposalReadAccess(proposal);
        return proposalMapper.toResponse(proposal);
    }

    @Override
    @Transactional
    public ProposalResponse update(UUID proposalId, ProposalCreateRequest request) {
        Proposal proposal = findProposal(proposalId);
        requireCurrentMentor(proposal.getMentor().getId());
        mentorModeAccessService.requireApprovedMentorContentAccess(proposal.getMentor().getId());
        if (proposal.getStatus() != ProposalStatus.DRAFT && proposal.getStatus() != ProposalStatus.WITHDRAWN) {
            throw new AppException(ErrorCode.BAD_REQUEST); // Only draft or withdrawn can be updated directly
        }
        Job job = proposal.getJob();
        if (job.getStatus() != JobStatus.OPEN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot update proposal because the job is no longer open.");
        }
        ensureJobAcceptingProposals(job);
        validateDeadline(request.deadlineAt(), job);
        ensureSubmissionLimitAvailable(proposal);
        proposalMapper.updateFromRequest(request, proposal);
        return proposalMapper.toResponse(proposalRepository.save(proposal));
    }

    @Override
    @Transactional
    public void delete(UUID proposalId) {
        Proposal proposal = findProposal(proposalId);
        requireCurrentMentor(proposal.getMentor().getId());
        mentorModeAccessService.requireApprovedMentorContentAccess(proposal.getMentor().getId());
        proposalRepository.delete(proposal);
    }

    @Override
    public ProposalResponse getByJobAndMentor(UUID jobId, UUID mentorId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
        requireJobMentorProposalReadAccess(job, mentorId);
        return proposalRepository.findByJobIdAndMentorId(jobId, mentorId)
                .map(proposalMapper::toResponse)
                .orElse(null);
    }

    @Override
    @Transactional
    public void withdraw(UUID proposalId, String reason) {
        Proposal proposal = proposalRepository.findByIdForUpdate(proposalId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPOSAL_NOT_FOUND));
        requireCurrentMentor(proposal.getMentor().getId());
        mentorModeAccessService.requireApprovedMentorContentAccess(proposal.getMentor().getId());
        String normalizedReason = normalizeWithdrawalReason(reason);
        validateWithdrawalReason(normalizedReason);
        if (proposal.getStatus() == ProposalStatus.WITHDRAWN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This proposal has already been withdrawn.");
        }
        if (proposal.getStatus() == ProposalStatus.ACCEPTED || hasActiveContractForProposal(proposalId)) {
            throw new AppException(ErrorCode.BAD_REQUEST); // Cannot withdraw accepted proposal
        }
        proposal.withdraw(normalizedReason);
        proposalRepository.save(proposal);
    }

    @Override
    public Page<ProposalResponse> getByJob(UUID jobId, Pageable pageable) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
        requireJobProposalListAccess(job);
        return proposalRepository.findByJobId(jobId, pageable).map(proposalMapper::toResponse);
    }

    @Override
    public Page<ProposalResponse> getByMentor(UUID mentorId, Pageable pageable) {
        mentorModeAccessService.requireSelfOrAdmin(mentorId);
        return proposalRepository.findByMentorId(mentorId, pageable).map(proposalMapper::toResponse);
    }

    @Override
    @Transactional
    public ProposalResponse submit(UUID proposalId) {
        Proposal proposal = proposalRepository.findByIdForUpdate(proposalId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPOSAL_NOT_FOUND));
        requireCurrentMentor(proposal.getMentor().getId());
        mentorModeAccessService.requireApprovedMentorContentAccess(proposal.getMentor().getId());

        if (proposal.getStatus() != ProposalStatus.DRAFT && proposal.getStatus() != ProposalStatus.WITHDRAWN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Only a draft or withdrawn proposal can be submitted.");
        }

        Job job = jobRepository.findByIdForUpdate(proposal.getJob().getId())
                .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
        if (job.getStatus() != JobStatus.OPEN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot submit proposal because the job is no longer open.");
        }
        ensureJobAcceptingProposals(job);
        validateProposalDeadline(proposal, job);
        ensureNoActiveContract(job.getId());
        ensureSubmissionLimitAvailable(proposal);

        proposal.submit();
        
        // Update job activity
        job.setProposalCount(job.getProposalCount() + 1);
        job.setUpdatedAt(java.time.LocalDateTime.now());
        jobRepository.save(job);
        
        // Notify the client
        eventPublisher.publishEvent(new NotificationEvent(
                job.getClient().getId(),
                NotificationType.JOB_APPLICATION_RECEIVED,
                "Có mentor mới ứng tuyển: " + job.getTitle(),
                proposal.getMentor().getFullName() + " vừa ứng tuyển vào dự án của bạn. Mở để xem báo giá và thời gian hoàn thành đề xuất.",
                proposal.getId(),
                "PROPOSAL",
                String.format("/my-jobs/%s?proposalId=%s", job.getId(), proposal.getId()),
                null,
                1,
                null,
                "JOB",
                job.getId().toString(),
                proposal.getMentor().getId()
        ));
        
        return proposalMapper.toResponse(proposalRepository.save(proposal));
    }

    @Override
    @Transactional
    public ProposalResponse accept(UUID proposalId) {
        Proposal proposal = proposalRepository.findByIdForUpdate(proposalId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPOSAL_NOT_FOUND));
        requireCurrentClient(proposal);

        if (contractRepository.findByProposalId(proposalId).isPresent()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A contract already exists for this proposal.");
        }

        Job job = jobRepository.findByIdForUpdate(proposal.getJob().getId())
                .orElseThrow(() -> new AppException(ErrorCode.JOB_NOT_FOUND));
        if (job.getStatus() != JobStatus.OPEN) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This job already has an active contract.");
        }
        ensureJobAcceptingProposals(job);
        ensureNoActiveContract(job.getId());
        ensureProposalAcceptable(proposal);

        if (proposal.getMentor().getMentorStatus() != MentorStatus.APPROVED) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "This mentor is no longer approved to receive new contracts.");
        }

        Optional<ProposalNegotiation> acceptedNegotiation = proposalNegotiationRepository.findLatestByProposalId(proposalId)
                .filter(negotiation -> negotiation.getStatus() == com.mentorx.api.feature.job.enums.NegotiationStatus.ACCEPTED);
        BigDecimal finalAmount = acceptedNegotiation
                .map(ProposalNegotiation::getProposedAmount)
                .filter(amount -> amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                .orElse(proposal.getProposedAmount());
        Integer finalDurationDays = proposal.getEstimatedDurationDays();
        LocalDateTime finalDeadlineAt = acceptedNegotiation
                .map(ProposalNegotiation::getDeadlineAt)
                .orElse(proposal.getDeadlineAt());
        validateDeadline(finalDeadlineAt, job);
        String finalScopeDescription = proposal.getScopeDescription() != null && !proposal.getScopeDescription().isBlank()
                ? proposal.getScopeDescription()
                : proposal.getCoverLetter();

        applyAcceptedTerms(proposal, finalAmount, finalDurationDays, finalDeadlineAt, finalScopeDescription);
        proposal.accept();

        Contract contract = buildAcceptedContract(proposal, finalAmount, finalDurationDays, finalDeadlineAt, finalScopeDescription);
        Contract savedContract = contractRepository.save(contract);

        walletService.processJobPayment(
                job.getClient().getId(),
                job.getId(),
                savedContract.getId(),
                resolveCurrentJobReserve(job),
                finalAmount
        );

        savedContract.setAmountInEscrow(finalAmount);
        savedContract.setFundsInEscrow(true);
        savedContract.setStatus(ContractStatus.ACTIVE);
        savedContract.setActivatedAt(LocalDateTime.now());
        contractRepository.save(savedContract);

        acceptedNegotiation.ifPresent(proposalNegotiationRepository::save);

        autoCloseOtherProposals(job.getId(), proposalId);

        job.setStatus(JobStatus.IN_PROGRESS);
        job.setReservedBudgetMxc(BigDecimal.ZERO);
        job.setUpdatedAt(LocalDateTime.now());
        jobRepository.save(job);
        
        return proposalMapper.toResponse(proposalRepository.save(proposal));
    }

    @Override
    @Transactional
    public ProposalResponse reject(UUID proposalId, String reason) {
        Proposal proposal = findProposal(proposalId);
        requireProposalRejectionAccess(proposal);
        String normalizedReason = normalizeRejectionReason(reason);
        validateRejectionReason(normalizedReason);
        proposal.reject(normalizedReason);
        return proposalMapper.toResponse(proposalRepository.save(proposal));
    }

    @Override
    @Transactional
    public void markAsViewed(UUID proposalId) {
        Proposal proposal = findProposal(proposalId);
        requireCurrentClient(proposal);
        proposal.markAsViewed();
        proposalRepository.save(proposal);
    }

    private Proposal findProposal(UUID proposalId) {
        return proposalRepository.findById(proposalId)
                .orElseThrow(() -> new AppException(ErrorCode.PROPOSAL_NOT_FOUND));
    }

    private void requireCurrentMentor(UUID mentorId) {
        if (!mentorModeAccessService.getCurrentUserId().equals(mentorId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot act on another mentor's proposal.");
        }
    }

    private void requireCurrentClient(Proposal proposal) {
        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        if (!proposal.getJob().getClient().getId().equals(currentUserId) && !mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only the job owner can manage proposal decisions.");
        }
    }

    private void requireProposalRejectionAccess(Proposal proposal) {
        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        boolean isClient = proposal.getJob().getClient().getId().equals(currentUserId);
        boolean isMentor = proposal.getMentor().getId().equals(currentUserId);
        if (!isClient && !isMentor && !mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only the job owner or assigned mentor can reject this proposal.");
        }
    }

    private void requireProposalReadAccess(Proposal proposal) {
        if (mentorModeAccessService.isCurrentUserAdmin()) {
            return;
        }

        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        boolean isClient = proposal.getJob().getClient().getId().equals(currentUserId);
        boolean isMentor = proposal.getMentor().getId().equals(currentUserId);
        if (!isClient && !isMentor) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot view this proposal.");
        }
    }

    private void requireJobProposalListAccess(Job job) {
        if (!mentorModeAccessService.isCurrentUserAdmin()
                && !job.getClient().getId().equals(mentorModeAccessService.getCurrentUserId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only the job owner can view all proposals for this job.");
        }
    }

    private void requireJobMentorProposalReadAccess(Job job, UUID mentorId) {
        if (mentorModeAccessService.isCurrentUserAdmin()) {
            return;
        }

        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        if (!job.getClient().getId().equals(currentUserId) && !mentorId.equals(currentUserId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You cannot view this proposal.");
        }
    }

    private String normalizeRejectionReason(String reason) {
        return Optional.ofNullable(reason).map(String::trim).orElse("");
    }

    private String normalizeWithdrawalReason(String reason) {
        return Optional.ofNullable(reason).map(String::trim).orElse("");
    }

    private void validateWithdrawalReason(String reason) {
        if (reason.length() < 10) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Withdrawal reason must contain at least 10 characters.");
        }
        if (reason.length() > 500) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Withdrawal reason must contain at most 500 characters.");
        }
    }

    private void validateRejectionReason(String reason) {
        if (reason.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A rejection reason is required.");
        }

        long wordCount = reason.split("\\s+").length;
        if (wordCount < 10) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Rejection reason must contain at least 10 words.");
        }
    }

    private void ensureNoActiveContract(UUID jobId) {
        if (!contractRepository.findByJobIdAndStatusInForUpdate(jobId, List.of(
                ContractStatus.ACTIVE,
                ContractStatus.PENDING_PAYMENT,
                ContractStatus.PAUSED,
                ContractStatus.IN_DISPUTE,
                ContractStatus.UNDER_REVIEW
        )).isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This job already has an active contract.");
        }
    }

    private void ensureJobAcceptingProposals(Job job) {
        if (job.getDeadlineAt() != null && !job.getDeadlineAt().isAfter(LocalDateTime.now())) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "This job has expired. The client must extend the deadline before accepting proposals."
            );
        }
    }

    private void validateProposalDeadline(Proposal proposal, Job job) {
        validateDeadline(proposal.getDeadlineAt(), job);
    }

    private void validateDeadline(LocalDateTime proposalDeadline, Job job) {
        if (proposalDeadline == null || !proposalDeadline.isAfter(LocalDateTime.now())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Proposal deadline must be in the future.");
        }
        if (job.getDeadlineAt() != null && proposalDeadline.isAfter(job.getDeadlineAt())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Proposal deadline cannot be after the client's job deadline.");
        }
    }

    private void ensureSubmissionLimitAvailable(Proposal proposal) {
        int submissionCount = Optional.ofNullable(proposal.getSubmissionCount()).orElse(0);
        if (submissionCount >= Proposal.MAX_SUBMISSIONS_PER_JOB) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "This mentor has reached the proposal submission limit for this job."
            );
        }
    }

    private boolean hasActiveContractForProposal(UUID proposalId) {
        return contractRepository.findByProposalId(proposalId)
                .filter(contract -> List.of(
                        ContractStatus.ACTIVE,
                        ContractStatus.PENDING_PAYMENT,
                        ContractStatus.PAUSED,
                        ContractStatus.IN_DISPUTE,
                        ContractStatus.UNDER_REVIEW,
                        ContractStatus.COMPLETED
                ).contains(contract.getStatus()))
                .isPresent();
    }

    private void ensureProposalAcceptable(Proposal proposal) {
        if (!(proposal.getStatus() == ProposalStatus.SUBMITTED
                || proposal.getStatus() == ProposalStatus.OFFER_ACCEPTED
                || proposal.getStatus() == ProposalStatus.SHORTLISTED
                || proposal.getStatus() == ProposalStatus.UNDER_REVIEW)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "This proposal is not in a state that can be accepted.");
        }
    }

    private void applyAcceptedTerms(
            Proposal proposal,
            BigDecimal finalAmount,
            Integer finalDurationDays,
            LocalDateTime finalDeadlineAt,
            String finalScopeDescription
    ) {
        proposal.setProposedAmount(finalAmount);
        proposal.setEstimatedDurationDays(finalDurationDays);
        proposal.setDeadlineAt(finalDeadlineAt);
        proposal.setScopeDescription(finalScopeDescription == null ? null : finalScopeDescription.trim());

    }

    private BigDecimal resolveCurrentJobReserve(Job job) {
        // The job field is only a snapshot. The ledger is the financial source
        // of truth, so acceptance must never charge or refund from a stale
        // snapshot.
        return normalizeReserve(walletService.getJobReservedBalance(job.getId()));
    }

    private BigDecimal normalizeReserve(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        return amount;
    }

    private Contract buildAcceptedContract(
            Proposal proposal,
            BigDecimal finalAmount,
            Integer finalDurationDays,
            LocalDateTime finalDeadlineAt,
            String finalScopeDescription
    ) {
        Contract contract = new Contract();
        Job job = proposal.getJob();
        LocalDate today = LocalDate.now();
        String normalizedScope = finalScopeDescription == null || finalScopeDescription.isBlank()
                ? job.getSuccessCriteria()
                : finalScopeDescription.trim();

        contract.setJob(job);
        contract.setProposal(proposal);
        contract.setClient(job.getClient());
        contract.setMentor(proposal.getMentor());
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setTitle(job.getTitle());
        contract.setDescription(job.getDescription());
        contract.setTotalAmount(finalAmount);
        contract.setHourlyRate(proposal.getProposedHourlyRate());
        contract.setStartDate(proposal.getProposedStartDate() != null ? proposal.getProposedStartDate() : today);
        contract.setEndDate(resolveContractEndDate(proposal, finalDurationDays, today));
        contract.setDeadlineAt(finalDeadlineAt);
        contract.setScopeDescription(normalizedScope);
        contract.setActualStartDate(today);
        contract.setActivatedAt(LocalDateTime.now());
        contract.setPaymentTerms("Funds are held in escrow until the client confirms the job is completed.");
        contract.setDeliverables(normalizedScope);
        contract.setAmountPaid(BigDecimal.ZERO);
        contract.setAmountInEscrow(finalAmount);
        contract.setFundsInEscrow(true);
        return contract;
    }

    private void autoCloseOtherProposals(UUID jobId, UUID acceptedProposalId) {
        List<Proposal> siblingProposals = proposalRepository.findByJobId(jobId);
        for (Proposal sibling : siblingProposals) {
            if (sibling.getId().equals(acceptedProposalId)) {
                continue;
            }

            if (sibling.getStatus() == ProposalStatus.SUBMITTED
                    || sibling.getStatus() == ProposalStatus.NEGOTIATING
                    || sibling.getStatus() == ProposalStatus.OFFER_ACCEPTED
                    || sibling.getStatus() == ProposalStatus.SHORTLISTED
                    || sibling.getStatus() == ProposalStatus.UNDER_REVIEW) {
                sibling.autoClose("Another mentor was selected for this job.");
                proposalRepository.save(sibling);
            }

            List<ProposalNegotiation> pendingNegotiations = proposalNegotiationRepository.findByProposalIdAndStatus(
                    sibling.getId(),
                    com.mentorx.api.feature.job.enums.NegotiationStatus.PENDING
            );
            if (!pendingNegotiations.isEmpty()) {
                pendingNegotiations.forEach(ProposalNegotiation::cancel);
                proposalNegotiationRepository.saveAll(pendingNegotiations);
            }
        }
    }

    private LocalDate resolveContractEndDate(Proposal proposal, Integer finalDurationDays, LocalDate fallbackStartDate) {
        if (proposal.getProposedDeliveryDate() != null) {
            return proposal.getProposedDeliveryDate();
        }
        if (finalDurationDays == null || finalDurationDays <= 0) {
            return null;
        }
        LocalDate startDate = proposal.getProposedStartDate() != null ? proposal.getProposedStartDate() : fallbackStartDate;
        return startDate.plusDays(finalDurationDays.longValue());
    }

}
