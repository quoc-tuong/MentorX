package com.mentorx.api.feature.job.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.job.dto.request.MilestoneCreateRequest;
import com.mentorx.api.feature.job.dto.response.MilestoneResponse;
import com.mentorx.api.feature.job.entity.Contract;
import com.mentorx.api.feature.job.entity.Milestone;
import com.mentorx.api.feature.job.enums.MilestoneStatus;
import com.mentorx.api.feature.job.mapper.MilestoneMapper;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.job.repository.MilestoneRepository;
import com.mentorx.api.feature.job.service.MilestoneService;
import com.mentorx.api.feature.wallet.service.WalletService;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MilestoneServiceImpl implements MilestoneService {

    private final MilestoneRepository milestoneRepository;
    private final ContractRepository contractRepository;
    private final WalletService walletService;
    private final MentorModeAccessService mentorModeAccessService;
    private final MilestoneMapper milestoneMapper;

    @Override
    @Transactional
    public MilestoneResponse create(MilestoneCreateRequest request) {
        Contract contract = contractRepository.findById(request.contractId())
                .orElseThrow(() -> new AppException(ErrorCode.CONTRACT_NOT_FOUND));
        requireClient(contract);
        validateMilestoneBudget(contract, null, request.amount());

        Milestone milestone = new Milestone();
        milestone.setContract(contract);
        milestone.setStatus(MilestoneStatus.PENDING);
        milestoneMapper.updateFromRequest(request, milestone);
        
        Milestone saved = milestoneRepository.save(milestone);
        contract.setMilestoneCount(contract.getMilestoneCount() + 1);
        contractRepository.save(contract);
        
        return milestoneMapper.toResponse(saved);
    }

    @Override
    public MilestoneResponse getById(UUID milestoneId) {
        Milestone milestone = findMilestone(milestoneId);
        requireParticipant(milestone.getContract());
        return milestoneMapper.toResponse(milestone);
    }

    @Override
    @Transactional
    public MilestoneResponse update(UUID milestoneId, MilestoneCreateRequest request) {
        Milestone milestone = findMilestone(milestoneId);
        requireClient(milestone.getContract());
        if (milestone.getStatus() != MilestoneStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_MILESTONE_STATUS);
        }
        validateMilestoneBudget(milestone.getContract(), milestone.getId(), request.amount());
        milestoneMapper.updateFromRequest(request, milestone);
        return milestoneMapper.toResponse(milestoneRepository.save(milestone));
    }

    @Override
    @Transactional
    public void delete(UUID milestoneId) {
        Milestone milestone = findMilestone(milestoneId);
        requireClient(milestone.getContract());
        if (milestone.getStatus() != MilestoneStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_MILESTONE_STATUS);
        }
        Contract contract = milestone.getContract();
        contract.setMilestoneCount(contract.getMilestoneCount() - 1);
        contractRepository.save(contract);
        milestoneRepository.deleteById(milestoneId);
    }

    @Override
    public Page<MilestoneResponse> getByContract(UUID contractId, Pageable pageable) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new AppException(ErrorCode.CONTRACT_NOT_FOUND));
        requireParticipant(contract);
        return milestoneRepository.findByContractId(contractId, pageable).map(milestoneMapper::toResponse);
    }

    @Override
    @Transactional
    public MilestoneResponse start(UUID milestoneId) {
        Milestone milestone = findMilestone(milestoneId);
        requireMentor(milestone.getContract());
        milestone.start();
        return milestoneMapper.toResponse(milestoneRepository.save(milestone));
    }

    @Override
    @Transactional
    public MilestoneResponse submit(UUID milestoneId, String notes) {
        Milestone milestone = findMilestone(milestoneId);
        requireMentor(milestone.getContract());
        milestone.submit(notes);
        return milestoneMapper.toResponse(milestoneRepository.save(milestone));
    }

    @Override
    @Transactional
    public MilestoneResponse approve(UUID milestoneId, String notes) {
        Milestone milestone = findMilestone(milestoneId);
        requireClient(milestone.getContract());
        if (milestone.getStatus() != MilestoneStatus.SUBMITTED) {
            throw new AppException(ErrorCode.INVALID_MILESTONE_STATUS, "Only a submitted milestone can be approved.");
        }
        milestone.approve(notes);
        Contract contract = milestone.getContract();
        BigDecimal feePercent = contract.getPlatformFeePercentage() == null ? BigDecimal.ZERO : contract.getPlatformFeePercentage();
        BigDecimal platformFee = milestone.getAmount().multiply(feePercent)
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        walletService.releaseMilestone(contract.getId(), milestone.getId(), milestone.getAmount(), platformFee, contract.getMentor().getId());
        milestone.complete(null);
        Milestone saved = milestoneRepository.save(milestone);
        contract.setCompletedMilestoneCount(contract.getCompletedMilestoneCount() + 1);
        contract.setAmountInEscrow(contract.getAmountInEscrow().subtract(milestone.getAmount()).max(BigDecimal.ZERO));
        contract.setFundsInEscrow(contract.getAmountInEscrow().signum() > 0);
        contract.updateProgress();
        contractRepository.save(contract);
        return milestoneMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public MilestoneResponse requestRevision(UUID milestoneId, String notes) {
        Milestone milestone = findMilestone(milestoneId);
        requireClient(milestone.getContract());
        milestone.requestRevision(notes);
        return milestoneMapper.toResponse(milestoneRepository.save(milestone));
    }

    private Milestone findMilestone(UUID milestoneId) {
        return milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new AppException(ErrorCode.MILESTONE_NOT_FOUND));
    }

    private void requireParticipant(Contract contract) {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (!mentorModeAccessService.isCurrentUserAdmin()
                && !userId.equals(contract.getClient().getId())
                && !userId.equals(contract.getMentor().getId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }

    private void requireClient(Contract contract) {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (!mentorModeAccessService.isCurrentUserAdmin() && !userId.equals(contract.getClient().getId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only the client can perform this milestone action.");
        }
    }

    private void requireMentor(Contract contract) {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (!mentorModeAccessService.isCurrentUserAdmin() && !userId.equals(contract.getMentor().getId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Only the assigned mentor can perform this milestone action.");
        }
    }

    private void validateMilestoneBudget(Contract contract, UUID excludedId, BigDecimal requestedAmount) {
        BigDecimal allocated = milestoneRepository.findByContractIdOrderByMilestoneOrderAsc(contract.getId()).stream()
                .filter(item -> excludedId == null || !excludedId.equals(item.getId()))
                .filter(item -> !Boolean.TRUE.equals(item.getPaymentReleased()))
                .map(Milestone::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal escrow = contract.getAmountInEscrow() == null ? contract.getTotalAmount() : contract.getAmountInEscrow();
        if (requestedAmount == null || requestedAmount.signum() <= 0 || escrow == null
                || allocated.add(requestedAmount).compareTo(escrow) > 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Milestone allocation exceeds contract escrow.");
        }
    }

}
