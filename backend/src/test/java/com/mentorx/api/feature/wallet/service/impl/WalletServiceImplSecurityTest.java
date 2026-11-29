package com.mentorx.api.feature.wallet.service.impl;

import com.mentorx.api.common.enums.TxnType;
import com.mentorx.api.common.enums.WithdrawalStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.wallet.entity.Wallet;
import com.mentorx.api.feature.wallet.entity.WalletTransaction;
import com.mentorx.api.feature.wallet.entity.WithdrawalRequest;
import com.mentorx.api.feature.wallet.mapper.WalletMapper;
import com.mentorx.api.feature.wallet.repository.DepositOrderRepository;
import com.mentorx.api.feature.wallet.repository.WalletBalanceAuditLogRepository;
import com.mentorx.api.feature.wallet.repository.WalletRepository;
import com.mentorx.api.feature.wallet.repository.WalletTransactionRepository;
import com.mentorx.api.feature.wallet.repository.WithdrawalRequestRepository;
import com.mentorx.api.feature.wallet.service.MxcConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WalletServiceImplSecurityTest {

    private WalletRepository walletRepository;
    private WalletTransactionRepository transactionRepository;
    private WithdrawalRequestRepository withdrawalRequestRepository;
    private MentorModeAccessService accessService;
    private WalletServiceImpl service;

    @BeforeEach
    void setUp() {
        walletRepository = mock(WalletRepository.class);
        transactionRepository = mock(WalletTransactionRepository.class);
        withdrawalRequestRepository = mock(WithdrawalRequestRepository.class);
        accessService = mock(MentorModeAccessService.class);
        service = new WalletServiceImpl(
                walletRepository,
                transactionRepository,
                mock(UserRepository.class),
                mock(WalletMapper.class),
                mock(DepositOrderRepository.class),
                withdrawalRequestRepository,
                mock(WalletBalanceAuditLogRepository.class),
                mock(MxcConversionService.class),
                mock(DepositOrderPersistenceService.class),
                mock(MentorProfileRepository.class),
                accessService
        );
    }

    @Test
    void rejectsNonPositiveDoubleEntryAmountBeforeTouchingWallets() {
        assertThrows(AppException.class, () -> service.processDoubleEntryTransaction(
                UUID.randomUUID(),
                UUID.randomUUID(),
                BigDecimal.ZERO,
                TxnType.ADJUSTMENT,
                null,
                "test",
                "test"
        ));

        verify(walletRepository, never()).findByIdForUpdate(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void cannotApprovePreviouslyRejectedWithdrawal() {
        UUID requestId = UUID.randomUUID();
        WithdrawalRequest request = WithdrawalRequest.builder()
                .status(WithdrawalStatus.CANCELLED)
                .build();
        when(withdrawalRequestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(accessService.isCurrentUserAdmin()).thenReturn(true);

        assertThrows(AppException.class, () -> service.completeWithdrawal(requestId, "BANK-REFERENCE"));

        verify(walletRepository, never()).findByUserIsNullAndAccountTypeForUpdate(org.mockito.ArgumentMatchers.any());
        verify(withdrawalRequestRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void sameAdminCannotApproveAndCompleteWithdrawal() {
        UUID requestId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        User reviewer = new User();
        reviewer.setId(adminId);
        WithdrawalRequest request = WithdrawalRequest.builder()
                .status(WithdrawalStatus.PROCESSING)
                .reviewedBy(reviewer)
                .build();
        when(withdrawalRequestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(request));
        when(accessService.isCurrentUserAdmin()).thenReturn(true);
        when(accessService.getCurrentUserId()).thenReturn(adminId);

        assertThrows(AppException.class, () -> service.completeWithdrawal(requestId, "BANK-REFERENCE"));

        verify(walletRepository, never()).findByUserIsNullAndAccountTypeForUpdate(org.mockito.ArgumentMatchers.any());
        verify(withdrawalRequestRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void transactionDetailEnforcesWalletOwnershipForNonAdmin() {
        UUID transactionId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        User owner = new User();
        owner.setId(ownerId);
        WalletTransaction transaction = WalletTransaction.builder()
                .wallet(Wallet.builder().user(owner).build())
                .build();
        when(transactionRepository.findById(transactionId)).thenReturn(Optional.of(transaction));
        when(accessService.isCurrentUserAdmin()).thenReturn(false);

        service.getTransactionById(transactionId);

        verify(accessService).requireSelfOrAdmin(ownerId);
    }
}
