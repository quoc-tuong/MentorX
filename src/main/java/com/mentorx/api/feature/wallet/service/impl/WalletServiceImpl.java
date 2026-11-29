package com.mentorx.api.feature.wallet.service.impl;

import com.mentorx.api.common.enums.LedgerDirection;
import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.PaymentGateway;
import com.mentorx.api.common.enums.PayoutMethod;
import com.mentorx.api.common.enums.TxnType;
import com.mentorx.api.common.enums.TxnStatus;
import com.mentorx.api.common.enums.VerificationStatus;
import com.mentorx.api.common.enums.WalletAccountType;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.util.HashUtil;
import com.mentorx.api.common.util.IdempotencyKeyUtil;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.dto.request.DepositRequest;
import com.mentorx.api.feature.wallet.dto.request.TransferRequest;
import com.mentorx.api.feature.wallet.dto.request.WithdrawalRequest;
import com.mentorx.api.feature.wallet.dto.response.FinancialSummaryResponse;
import com.mentorx.api.feature.wallet.dto.response.MxcConversionResult;
import com.mentorx.api.feature.wallet.dto.response.WalletResponse;
import com.mentorx.api.feature.wallet.dto.response.WalletTransactionResponse;
import com.mentorx.api.feature.wallet.entity.Wallet;
import com.mentorx.api.feature.wallet.entity.WalletTransaction;
import com.mentorx.api.feature.wallet.mapper.WalletMapper;
import com.mentorx.api.feature.wallet.repository.WalletRepository;
import com.mentorx.api.feature.wallet.repository.WalletTransactionRepository;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import com.mentorx.api.common.enums.WithdrawalStatus;
import com.mentorx.api.feature.wallet.repository.DepositOrderRepository;
import com.mentorx.api.feature.wallet.repository.WithdrawalRequestRepository;
import com.mentorx.api.feature.wallet.service.MxcConversionService;
import com.mentorx.api.feature.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final WalletMapper walletMapper;
    private final DepositOrderRepository depositOrderRepository;
    private final WithdrawalRequestRepository withdrawalRequestRepository;
    private final com.mentorx.api.feature.wallet.repository.WalletBalanceAuditLogRepository auditLogRepository;
    private final MxcConversionService mxcConversionService;
    private final DepositOrderPersistenceService depositOrderPersistenceService;
    private final MentorProfileRepository mentorProfileRepository;
    private final MentorModeAccessService mentorModeAccessService;

    private static final BigDecimal MXC_TO_VND_RATE = BigDecimal.valueOf(1000);
    private static final String BASE_CURRENCY = "VND";
    private static final String JOB_RESERVE_REFERENCE = "JOB_RESERVE";
    private static final String JOB_RESERVE_REFUND_REFERENCE = "JOB_RESERVE_REFUND";
    private static final String ACCEPT_CONTRACT_REFERENCE = "ACCEPT_CONTRACT";
    private static final String RELEASE_CONTRACT_REFERENCE = "RELEASE_CONTRACT";
    private static final String REFUND_CONTRACT_REFERENCE = "REFUND_CONTRACT";
    private static final String BOOK_APPOINTMENT_REFERENCE = "BOOK_APPOINTMENT";
    private static final String RELEASE_APPOINTMENT_REFERENCE = "RELEASE_APPOINTMENT";
    private static final String REFUND_APPOINTMENT_REFERENCE = "REFUND_APPOINTMENT";
    private static final List<WalletAccountType> USER_WALLET_TYPES = List.of(
            WalletAccountType.USER_AVAILABLE,
            WalletAccountType.USER_PENDING
    );

    @Value("${app.wallet.secret-key}")
    private String walletSecretKey;

    @Override
    public FinancialSummaryResponse getFinancialSummary() {
        requireAdminFinanceAccess();
        LocalDateTime startOfDay = LocalDateTime.now().with(LocalTime.MIN);
        
        BigDecimal totalCirculation = walletRepository.getUserFundsInCirculation();
        BigDecimal totalDepositToday = depositOrderRepository.getTodayTotalDeposits(startOfDay);
        BigDecimal totalWithdrawToday = withdrawalRequestRepository.getTodayTotalWithdrawals(startOfDay);
        
        long frozenCount = walletRepository.countFrozenWallets();
        BigDecimal frozenBalance = walletRepository.getTotalFrozenBalance();
        
        double frozenRatio = totalCirculation.compareTo(BigDecimal.ZERO) > 0 
                ? frozenBalance.divide(totalCirculation, 4, java.math.RoundingMode.HALF_UP).doubleValue() * 100 
                : 0.0;

        long pendingWithdrawals = withdrawalRequestRepository.countByStatus(WithdrawalStatus.PENDING);
        
        return FinancialSummaryResponse.builder()
                .totalCirculation(totalCirculation)
                .totalDepositToday(totalDepositToday)
                .totalWithdrawToday(totalWithdrawToday)
                .balanceDelta(null)
                .pendingWithdrawals(pendingWithdrawals)
                .unmatchedDeposits(null)
                .totalUnmatchedAmount(null)
                .fraudAlerts(null)
                .frozenAccountCount(frozenCount)
                .frozenRatio(frozenRatio)
                .lastReconciledAt(null)
                .integrityScore(null)
                .build();
    }

    @Override
    public Page<com.mentorx.api.feature.wallet.entity.WalletBalanceAuditLog> getAuditLogs(Pageable pageable) {
        requireAdminFinanceAccess();
        return auditLogRepository.findAll(pageable);
    }

    @Override
    @Transactional
    public WalletResponse createWallet(UUID userId, WalletAccountType accountType) {
        User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (walletRepository.findByUserIdAndAccountType(userId, accountType).isPresent()) {
            throw new AppException(ErrorCode.WALLET_ALREADY_EXISTS);
        }
        Wallet wallet = walletRepository.save(Wallet.builder()
                .user(user)
                .accountType(accountType)
                .build());
        return walletMapper.toWalletResponse(wallet);
    }

    @Override
    public WalletResponse getWalletById(UUID walletId) {
        return walletMapper.toWalletResponse(findWalletById(walletId));
    }

    @Override
    public WalletResponse getUserWallet(UUID userId, WalletAccountType accountType) {
        Wallet wallet = walletRepository.findByUserIdAndAccountType(userId, accountType)
                .orElseGet(() -> {
                    // Auto-create wallet if not exists
                    log.info("Auto-creating wallet for user {} with type {}", userId, accountType);
                    User user = userRepository.findById(userId)
                            .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
                    return walletRepository.save(Wallet.builder()
                            .user(user)
                            .accountType(accountType)
                            .build());
                });
        return walletMapper.toWalletResponse(wallet);
    }

    @Override
    public List<WalletResponse> getUserWallets(UUID userId) {
        List<Wallet> wallets = new ArrayList<>(
                walletRepository.findByUserId(userId).stream()
                        .filter(wallet -> USER_WALLET_TYPES.contains(wallet.getAccountType()))
                        .toList()
        );
        
        // Auto-create only user-facing wallets
        if (wallets.size() < USER_WALLET_TYPES.size()) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
            
            for (WalletAccountType type : USER_WALLET_TYPES) {
                boolean exists = wallets.stream()
                        .anyMatch(w -> w.getAccountType() == type);
                if (!exists) {
                    log.info("Auto-creating {} wallet for user {}", type, userId);
                    Wallet newWallet = walletRepository.save(Wallet.builder()
                            .user(user)
                            .accountType(type)
                            .build());
                    wallets.add(newWallet);
                }
            }
        }
        
        return wallets.stream().map(walletMapper::toWalletResponse).toList();
    }

    @Override
    @Transactional
    public WalletTransactionResponse deposit(UUID userId, DepositRequest request) {
        Wallet toWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_AVAILABLE);
        UUID groupId = UUID.randomUUID();
        WalletTransaction credit = credit(toWallet, groupId, TxnType.DEPOSIT, request.amount(), null, "deposit", request.description());
        walletRepository.save(toWallet);
        transactionRepository.save(credit);
        return walletMapper.toWalletTransactionResponse(credit);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DepositOrder createDepositOrder(
            UUID userId,
            BigDecimal originalAmount,
            String originalCurrency,
            PaymentGateway gateway,
            String gatewayOrderId,
            String gatewayTxnId,
            String note
    ) {
        return createDepositOrder(
                userId,
                originalAmount,
                originalCurrency,
                gateway,
                gatewayOrderId,
                gatewayTxnId,
                note,
                null,
                null
        );
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DepositOrder createDepositOrder(
            UUID userId,
            BigDecimal originalAmount,
            String originalCurrency,
            PaymentGateway gateway,
            String gatewayOrderId,
            String gatewayTxnId,
            String note,
            String idempotencyKey,
            String idempotencyRequestHash
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        String keyHash = IdempotencyKeyUtil.hashKeyOrNull(idempotencyKey);
        String requestHash = keyHash == null
                ? null
                : (idempotencyRequestHash == null || idempotencyRequestHash.isBlank()
                        ? IdempotencyKeyUtil.requestHash(
                                originalAmount.stripTrailingZeros().toPlainString(),
                                originalCurrency,
                                gateway
                        )
                        : idempotencyRequestHash);
        PaymentGateway resolvedGateway = gateway == null ? PaymentGateway.MANUAL : gateway;
        if (keyHash != null) {
            DepositOrder existing = depositOrderRepository
                    .findByUserIdAndGatewayAndIdempotencyKeyHash(userId, resolvedGateway, keyHash)
                    .orElse(null);
            if (existing != null) {
                if (!requestHash.equals(existing.getIdempotencyRequestHash())) {
                    throw new AppException(
                            ErrorCode.BAD_REQUEST,
                            "This Idempotency-Key was already used with a different payment request."
                    );
                }
                existing.setIdempotencyReplay(true);
                return existing;
            }
        }
        MxcConversionResult conversion = mxcConversionService.convertToMxc(originalAmount, originalCurrency);
        return depositOrderPersistenceService.create(
                userId,
                conversion,
                resolvedGateway,
                gatewayOrderId,
                gatewayTxnId,
                keyHash,
                requestHash
        );
    }

    @Override
    @Transactional
    public void completeDepositOrder(DepositOrder order, String gatewayTxnId, String gatewayResponse, String note) {
        if (order == null) {
            throw new AppException(ErrorCode.DEPOSIT_ORDER_NOT_FOUND);
        }
        if (order.getTxnStatus() == TxnStatus.COMPLETED) {
            return;
        }
        if (order.getTxnStatus() != TxnStatus.PENDING) {
            throw new AppException(ErrorCode.DEPOSIT_ALREADY_PROCESSED, "Deposit order is not pending");
        }

        Wallet platformFloat = getSystemWallet(WalletAccountType.PLATFORM_FLOAT);
        Wallet userAvailable = getOrCreateUserWallet(order.getUser().getId(), WalletAccountType.USER_AVAILABLE);
        UUID groupId = UUID.randomUUID();

        platformFloat.addToBalance(order.getMxcAmount());
        WalletTransaction platformEntry = createTransaction(
                platformFloat,
                groupId,
                TxnType.DEPOSIT,
                LedgerDirection.DEBIT,
                order.getMxcAmount(),
                order.getId(),
                "deposit_order",
                note != null ? note : "Deposit settled into platform float",
                order.getRealAmount(),
                order.getRealCurrency(),
                order.getExchangeRate(),
                order.getConvertedAmountVnd(),
                order.getGateway(),
                gatewayTxnId != null ? gatewayTxnId : order.getGatewayTxnId()
        );

        userAvailable.addToBalance(order.getMxcAmount());
        WalletTransaction userEntry = createTransaction(
                userAvailable,
                groupId,
                TxnType.DEPOSIT,
                LedgerDirection.CREDIT,
                order.getMxcAmount(),
                order.getId(),
                "deposit_order",
                note != null ? note : "Deposit credited to user wallet",
                order.getRealAmount(),
                order.getRealCurrency(),
                order.getExchangeRate(),
                order.getConvertedAmountVnd(),
                order.getGateway(),
                gatewayTxnId != null ? gatewayTxnId : order.getGatewayTxnId()
        );

        order.setTxnStatus(TxnStatus.COMPLETED);
        order.setGatewayTxnId(blankToNull(gatewayTxnId) != null ? gatewayTxnId : order.getGatewayTxnId());
        order.setGatewayResponse(blankToNull(gatewayResponse) != null ? gatewayResponse : order.getGatewayResponse());
        order.setReconciledAt(LocalDateTime.now());

        walletRepository.save(platformFloat);
        walletRepository.save(userAvailable);
        transactionRepository.save(platformEntry);
        transactionRepository.save(userEntry);
        depositOrderRepository.save(order);
    }

    @Override
    @Transactional
    public void failDepositOrder(DepositOrder order, String gatewayTxnId, String gatewayResponse, String note) {
        if (order == null) {
            throw new AppException(ErrorCode.DEPOSIT_ORDER_NOT_FOUND);
        }
        if (order.getTxnStatus() == TxnStatus.COMPLETED) {
            throw new AppException(ErrorCode.DEPOSIT_ALREADY_PROCESSED, "Completed deposit cannot be marked failed");
        }
        order.setTxnStatus(TxnStatus.FAILED);
        order.setGatewayTxnId(blankToNull(gatewayTxnId) != null ? gatewayTxnId : order.getGatewayTxnId());
        order.setGatewayResponse(blankToNull(gatewayResponse) != null ? gatewayResponse : order.getGatewayResponse());
        order.setReconciledAt(LocalDateTime.now());
        depositOrderRepository.save(order);
    }

    @Override
    @Transactional
    public WalletTransactionResponse withdraw(UUID userId, WithdrawalRequest request) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        Wallet fromWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_AVAILABLE);
        if (fromWallet.getBalanceMxc().compareTo(request.amount()) < 0) {
            throw new AppException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        UUID groupId = UUID.randomUUID();
        WalletTransaction debit = debit(fromWallet, groupId, TxnType.WITHDRAWAL, request.amount(), null, "withdrawal", request.description());
        walletRepository.save(fromWallet);
        transactionRepository.save(debit);
        return walletMapper.toWalletTransactionResponse(debit);
    }

    @Override
    @Transactional
    public WalletTransactionResponse transfer(UUID fromUserId, TransferRequest request) {
        mentorModeAccessService.requireSelfOrAdmin(fromUserId);
        Wallet fromWallet = getOrCreateUserWallet(fromUserId, WalletAccountType.USER_AVAILABLE);
        Wallet toWallet = getOrCreateUserWallet(request.toUserId(), WalletAccountType.USER_AVAILABLE);
        if (fromWallet.getBalanceMxc().compareTo(request.amount()) < 0) {
            throw new AppException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        UUID groupId = processDoubleEntryTransaction(fromWallet.getId(), toWallet.getId(), request.amount(),
                TxnType.ADJUSTMENT, null, "transfer", request.description());
        WalletTransaction tx = transactionRepository.findByTransactionGroupId(groupId).stream()
                .filter(t -> t.getDirection() == LedgerDirection.DEBIT)
                .findFirst().orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_FAILED));
        return walletMapper.toWalletTransactionResponse(tx);
    }

    @Override
    @Transactional
    public WalletTransactionResponse escrowPayment(UUID fromUserId, UUID toUserId, BigDecimal amount, UUID referenceId, String referenceType, String description) {
        Wallet fromWallet = getOrCreateUserWallet(fromUserId, WalletAccountType.USER_AVAILABLE);
        Wallet escrowWallet = getOrCreateUserWallet(toUserId, WalletAccountType.USER_PENDING);
        UUID groupId = processDoubleEntryTransaction(fromWallet.getId(), escrowWallet.getId(), amount,
                TxnType.JOB_PAYMENT, referenceId, referenceType, description);
        WalletTransaction tx = transactionRepository.findByTransactionGroupId(groupId).stream()
                .filter(t -> t.getDirection() == LedgerDirection.DEBIT)
                .findFirst().orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_FAILED));
        return walletMapper.toWalletTransactionResponse(tx);
    }

    @Override
    @Transactional
    public WalletTransactionResponse releaseEscrow(UUID escrowTransactionId, String description) {
        WalletTransaction escrowTransaction = transactionRepository.findById(escrowTransactionId)
                .orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_NOT_FOUND));
        UUID userId = escrowTransaction.getWallet().getUser().getId();
        Wallet pendingWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_PENDING);
        Wallet availableWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_AVAILABLE);

        UUID groupId = processDoubleEntryTransaction(
                pendingWallet.getId(), availableWallet.getId(), escrowTransaction.getAmountMxc(),
                TxnType.JOB_RELEASE, escrowTransaction.getReferenceId(), "job_release", description
        );
        WalletTransaction tx = transactionRepository.findByTransactionGroupId(groupId).stream()
                .filter(t -> t.getDirection() == LedgerDirection.CREDIT)
                .findFirst().orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_FAILED));
        return walletMapper.toWalletTransactionResponse(tx);
    }

    @Override
    @Transactional
    public WalletTransactionResponse refundEscrow(UUID escrowTransactionId, String description) {
        WalletTransaction escrowTransaction = transactionRepository.findById(escrowTransactionId)
                .orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_NOT_FOUND));

        Wallet pendingWallet = escrowTransaction.getWallet();
        Wallet originalWallet = getOrCreateUserWallet(pendingWallet.getUser().getId(), WalletAccountType.USER_AVAILABLE);
        UUID groupId = processDoubleEntryTransaction(
                pendingWallet.getId(), originalWallet.getId(), escrowTransaction.getAmountMxc(),
                TxnType.JOB_REFUND, escrowTransaction.getReferenceId(), "job_refund", description
        );
        WalletTransaction tx = transactionRepository.findByTransactionGroupId(groupId).stream()
                .filter(t -> t.getDirection() == LedgerDirection.CREDIT)
                .findFirst().orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_FAILED));
        return walletMapper.toWalletTransactionResponse(tx);
    }

    @Override
    public Page<WalletTransactionResponse> getWalletTransactions(UUID walletId, Pageable pageable) {
        return transactionRepository.findByWalletId(walletId, pageable).map(walletMapper::toWalletTransactionResponse);
    }

    @Override
    public Page<WalletTransactionResponse> getUserTransactions(UUID userId, Pageable pageable) {
        return transactionRepository.findByWalletUserId(userId, pageable).map(walletMapper::toWalletTransactionResponse);
    }

    @Override
    public Page<WalletTransactionResponse> getAdminTransactions(Pageable pageable) {
        requireAdminFinanceAccess();
        return transactionRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(walletMapper::toWalletTransactionResponse);
    }

    @Override
    public Page<WalletTransactionResponse> getTransactionsByType(UUID userId, TxnType txnType, Pageable pageable) {
        return transactionRepository.findByWalletUserIdAndTxnType(userId, txnType, pageable)
                .map(walletMapper::toWalletTransactionResponse);
    }

    @Override
    public WalletTransactionResponse getTransactionById(UUID transactionId) {
        WalletTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_NOT_FOUND));
        requireTransactionReadAccess(transaction);
        return walletMapper.toWalletTransactionResponse(transaction);
    }

    @Override
    public List<WalletTransactionResponse> getTransactionsByGroup(UUID transactionGroupId) {
        List<WalletTransaction> transactions = transactionRepository.findByTransactionGroupId(transactionGroupId);
        if (transactions.isEmpty()) {
            throw new AppException(ErrorCode.TRANSACTION_NOT_FOUND);
        }
        if (!mentorModeAccessService.isCurrentUserAdmin()) {
            UUID actorId = mentorModeAccessService.getCurrentUserId();
            transactions = transactions.stream()
                    .filter(transaction -> transaction.getWallet().getUser() != null)
                    .filter(transaction -> actorId.equals(transaction.getWallet().getUser().getId()))
                    .toList();
            if (transactions.isEmpty()) {
                throw new AppException(ErrorCode.ACCESS_DENIED);
            }
        }
        return transactions.stream()
                .map(walletMapper::toWalletTransactionResponse).toList();
    }

    @Override
    public BigDecimal getUserTotalBalance(UUID userId) {
        return walletRepository.getTotalBalanceByUserId(userId);
    }

    @Override
    public BigDecimal getUserAvailableBalance(UUID userId) {
        return walletRepository.findByUserIdAndAccountType(userId, WalletAccountType.USER_AVAILABLE)
                .map(Wallet::getBalanceMxc)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal getUserPendingBalance(UUID userId) {
        return walletRepository.findByUserIdAndAccountType(userId, WalletAccountType.USER_PENDING)
                .map(Wallet::getBalanceMxc)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal getUserEscrowBalance(UUID userId) {
        return walletRepository.findByUserIdAndAccountType(userId, WalletAccountType.ESCROW)
                .map(Wallet::getBalanceMxc)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal getJobReservedBalance(UUID jobId) {
        return transactionRepository.getJobHoldBalance(jobId);
    }

    @Override
    @Transactional
    public void freezeWallet(UUID walletId, String reason) {
        requireAdminFinanceAccess();
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Freeze reason must contain 1 to 500 characters");
        }
        Wallet wallet = findWalletByIdForUpdate(walletId);
        wallet.setIsActive(false);
        walletRepository.save(wallet);
        log.warn("Wallet {} frozen by admin {}. Reason: {}", walletId, mentorModeAccessService.getCurrentUserId(), reason);
    }

    @Override
    @Transactional
    public void unfreezeWallet(UUID walletId) {
        requireAdminFinanceAccess();
        Wallet wallet = findWalletByIdForUpdate(walletId);
        wallet.setIsActive(true);
        walletRepository.save(wallet);
        log.info("Wallet {} unfrozen by admin {}", walletId, mentorModeAccessService.getCurrentUserId());
    }

    @Override
    public boolean validateTransaction(UUID transactionId) {
        return transactionRepository.findById(transactionId).isPresent();
    }

    @Override
    @Transactional
    public void reconcileWallet(UUID walletId) {
        requireAdminFinanceAccess();
        Wallet wallet = findWalletByIdForUpdate(walletId);
        BigDecimal expected = calculateLedgerBalance(walletId);
        if (wallet.getBalanceMxc().compareTo(expected) != 0) {
            wallet.setIsActive(false);
            walletRepository.save(wallet);
            log.error("Wallet {} reconciliation mismatch. snapshot={}, ledger={}; wallet frozen", walletId, wallet.getBalanceMxc(), expected);
            return;
        }
        log.info("Wallet {} reconciled successfully at balance {}", walletId, expected);
    }

    @Override
    public List<WalletResponse> getWalletsRequiringReconciliation() {
        requireAdminFinanceAccess();
        return walletRepository.findAll().stream()
                .filter(wallet -> wallet.getBalanceMxc().compareTo(calculateLedgerBalance(wallet.getId())) != 0)
                .map(walletMapper::toWalletResponse)
                .toList();
    }

    @Override
    @Transactional
    public UUID processDoubleEntryTransaction(UUID fromWalletId, UUID toWalletId, BigDecimal amount, TxnType txnType, UUID referenceId, String referenceType, String description) {
        requirePositiveAmount(amount);
        Wallet fromWallet = findWalletByIdForUpdate(fromWalletId);
        Wallet toWallet = findWalletByIdForUpdate(toWalletId);
        ensureWalletCanDebit(fromWallet);

        if (fromWallet.getBalanceMxc().compareTo(amount) < 0) {
            throw new AppException(ErrorCode.INSUFFICIENT_BALANCE);
        }

        UUID groupId = UUID.randomUUID();
        WalletTransaction debit = debit(fromWallet, groupId, txnType, amount, referenceId, referenceType, description);
        WalletTransaction credit = credit(toWallet, groupId, txnType, amount, referenceId, referenceType, description);

        walletRepository.save(fromWallet);
        walletRepository.save(toWallet);
        transactionRepository.save(debit);
        transactionRepository.save(credit);
        return groupId;
    }

    @Override
    @Transactional
    public void depositCallback(DepositOrder order) {
        completeDepositOrder(order, order.getGatewayTxnId(), order.getGatewayResponse(), "Gateway deposit completed");
    }

    @Override
    @Transactional
    public void syncJobReserve(UUID clientId, UUID jobId, BigDecimal currentReservedAmountMxc, BigDecimal targetReservedAmountMxc) {
        BigDecimal currentReserved = normalizeNonNegativeAmount(currentReservedAmountMxc);
        BigDecimal targetReserved = normalizeNonNegativeAmount(targetReservedAmountMxc);
        if (currentReserved.compareTo(targetReserved) == 0) {
            return;
        }

        Wallet clientWallet = getOrCreateUserWallet(clientId, WalletAccountType.USER_AVAILABLE);
        Wallet holdWallet = getSystemWallet(WalletAccountType.JOB_HOLD);
        if (targetReserved.compareTo(currentReserved) > 0) {
            processDoubleEntryTransaction(
                    clientWallet.getId(),
                    holdWallet.getId(),
                    targetReserved.subtract(currentReserved),
                    TxnType.JOB_RESERVE,
                    jobId,
                    JOB_RESERVE_REFERENCE,
                    "Reserve job budget before mentor selection"
            );
            return;
        }

        processDoubleEntryTransaction(
                holdWallet.getId(),
                clientWallet.getId(),
                currentReserved.subtract(targetReserved),
                TxnType.JOB_RESERVE_REFUND,
                jobId,
                JOB_RESERVE_REFUND_REFERENCE,
                "Return unused job reserve to client wallet"
        );
    }

    @Override
    @Transactional
    public void releaseJobReserve(UUID clientId, UUID jobId, BigDecimal reservedAmountMxc) {
        BigDecimal reservedAmount = normalizeNonNegativeAmount(reservedAmountMxc);
        if (reservedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        Wallet holdWallet = getSystemWallet(WalletAccountType.JOB_HOLD);
        Wallet clientWallet = getOrCreateUserWallet(clientId, WalletAccountType.USER_AVAILABLE);
        processDoubleEntryTransaction(
                holdWallet.getId(),
                clientWallet.getId(),
                reservedAmount,
                TxnType.JOB_RESERVE_REFUND,
                jobId,
                JOB_RESERVE_REFUND_REFERENCE,
                "Release job reserve back to client wallet"
        );
    }

    @Override
    @Transactional
    public void processJobPayment(UUID clientId, UUID jobId, UUID contractId, BigDecimal currentReservedAmountMxc, BigDecimal totalAmountMxc) {
        BigDecimal totalAmount = normalizeNonNegativeAmount(totalAmountMxc);
        requirePositiveAmount(totalAmount);
        BigDecimal currentReserved = normalizeNonNegativeAmount(currentReservedAmountMxc);
        syncJobReserve(clientId, jobId, currentReserved, totalAmount);

        Wallet holdWallet = getSystemWallet(WalletAccountType.JOB_HOLD);
        Wallet escrowWallet = getSystemWallet(WalletAccountType.ESCROW);
        if (hasOperationLedger(contractId, ACCEPT_CONTRACT_REFERENCE, TxnType.JOB_PAYMENT, LedgerDirection.CREDIT)) {
            return;
        }
        processDoubleEntryTransaction(
                holdWallet.getId(),
                escrowWallet.getId(),
                totalAmount,
                TxnType.JOB_PAYMENT,
                contractId,
                ACCEPT_CONTRACT_REFERENCE,
                "Lock escrow for contract"
        );
    }

    @Override
    @Transactional
    public void releaseContractPayment(UUID contractId, UUID mentorId, BigDecimal amountMxc, String description) {
        if (hasOperationLedger(contractId, RELEASE_CONTRACT_REFERENCE, TxnType.JOB_RELEASE, LedgerDirection.CREDIT)) {
            return;
        }
        Wallet escrowWallet = resolveContractEscrowWallet(contractId);
        Wallet mentorWallet = getOrCreateUserWallet(mentorId, WalletAccountType.USER_AVAILABLE);
        processDoubleEntryTransaction(
                escrowWallet.getId(),
                mentorWallet.getId(),
                amountMxc,
                TxnType.JOB_RELEASE,
                contractId,
                RELEASE_CONTRACT_REFERENCE,
                description
        );
    }

    @Override
    @Transactional
    public void releaseMilestone(UUID contractId, UUID milestoneId, BigDecimal amount, BigDecimal platformFee, UUID mentorId) {
        Wallet escrowWallet = getSystemWallet(WalletAccountType.ESCROW);
        Wallet platformRevenue = getSystemWallet(WalletAccountType.PLATFORM_REVENUE);
        Wallet mentorPending = getOrCreateUserWallet(mentorId, WalletAccountType.USER_PENDING);
        
        UUID groupId = UUID.randomUUID();
        BigDecimal netAmount = amount.subtract(platformFee);
        
        escrowWallet.subtractFromBalance(amount);
        WalletTransaction t1 = createTransaction(escrowWallet, groupId, TxnType.JOB_RELEASE, LedgerDirection.DEBIT, amount, milestoneId, "milestone", "Release milestone");
        transactionRepository.save(t1);
        walletRepository.save(escrowWallet);
        
        if (platformFee.compareTo(BigDecimal.ZERO) > 0) {
            platformRevenue.addToBalance(platformFee);
            WalletTransaction t2 = createTransaction(platformRevenue, groupId, TxnType.PLATFORM_FEE, LedgerDirection.CREDIT, platformFee, milestoneId, "milestone", "Platform fee for milestone");
            transactionRepository.save(t2);
            walletRepository.save(platformRevenue);
        }
        
        mentorPending.addToBalance(netAmount);
        WalletTransaction t3 = createTransaction(mentorPending, groupId, TxnType.JOB_RELEASE, LedgerDirection.CREDIT, netAmount, milestoneId, "milestone", "Mentor net amount");
        transactionRepository.save(t3);
        walletRepository.save(mentorPending);
    }

    @Override
    @Transactional
    public void processCoursePurchase(UUID studentId, UUID courseId, UUID instructorId, BigDecimal amount, BigDecimal platformFee) {
        requirePositiveAmount(amount);
        Wallet studentWallet = getOrCreateUserWallet(studentId, WalletAccountType.USER_AVAILABLE);
        Wallet platformRevenue = getSystemWallet(WalletAccountType.PLATFORM_REVENUE);
        Wallet instructorPending = getOrCreateUserWallet(instructorId, WalletAccountType.USER_PENDING);
        ensureWalletCanDebit(studentWallet);
        if (transactionRepository.existsByWalletIdAndReferenceIdAndReferenceTypeAndTxnTypeAndDirection(
                studentWallet.getId(), courseId, "course", TxnType.COURSE_PURCHASE, LedgerDirection.DEBIT)) {
            return;
        }
        if (studentWallet.getBalanceMxc().compareTo(amount) < 0) {
            throw new AppException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        if (platformFee == null || platformFee.compareTo(BigDecimal.ZERO) < 0 || platformFee.compareTo(amount) > 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Invalid course platform fee");
        }
        
        UUID groupId = UUID.randomUUID();
        BigDecimal netAmount = amount.subtract(platformFee);
        
        studentWallet.subtractFromBalance(amount);
        WalletTransaction t1 = createTransaction(studentWallet, groupId, TxnType.COURSE_PURCHASE, LedgerDirection.DEBIT, amount, courseId, "course", "Course purchase");
        transactionRepository.save(t1);
        walletRepository.save(studentWallet);
        
        if (platformFee.compareTo(BigDecimal.ZERO) > 0) {
            platformRevenue.addToBalance(platformFee);
            WalletTransaction t2 = createTransaction(platformRevenue, groupId, TxnType.PLATFORM_FEE, LedgerDirection.CREDIT, platformFee, courseId, "course", "Platform fee for course");
            transactionRepository.save(t2);
            walletRepository.save(platformRevenue);
        }
        
        instructorPending.addToBalance(netAmount);
        WalletTransaction t3 = createTransaction(instructorPending, groupId, TxnType.COURSE_PURCHASE, LedgerDirection.CREDIT, netAmount, courseId, "course", "Instructor net amount");
        transactionRepository.save(t3);
        walletRepository.save(instructorPending);
    }

    @Override
    @Transactional
    public UUID lockAppointmentEscrow(UUID learnerId, UUID appointmentId, BigDecimal amount) {
        Wallet learnerWallet = getOrCreateUserWallet(learnerId, WalletAccountType.USER_AVAILABLE);
        Wallet escrowWallet = getSystemWallet(WalletAccountType.ESCROW);
        return processDoubleEntryTransaction(
                learnerWallet.getId(),
                escrowWallet.getId(),
                amount,
                TxnType.APPOINTMENT_BOOKING,
                appointmentId,
                BOOK_APPOINTMENT_REFERENCE,
                "Lock mentor session payment in escrow"
        );
    }

    @Override
    @Transactional
    public UUID releaseAppointmentEscrow(UUID appointmentId, UUID mentorId, BigDecimal amount) {
        Wallet escrowWallet = getSystemWallet(WalletAccountType.ESCROW);
        Wallet mentorPending = getOrCreateUserWallet(mentorId, WalletAccountType.USER_PENDING);
        return processDoubleEntryTransaction(
                escrowWallet.getId(),
                mentorPending.getId(),
                amount,
                TxnType.APPOINTMENT_RELEASE,
                appointmentId,
                RELEASE_APPOINTMENT_REFERENCE,
                "Release mentor session payment"
        );
    }

    @Override
    @Transactional
    public UUID refundAppointmentEscrow(UUID appointmentId, UUID learnerId, BigDecimal amount) {
        Wallet escrowWallet = getSystemWallet(WalletAccountType.ESCROW);
        Wallet learnerWallet = getOrCreateUserWallet(learnerId, WalletAccountType.USER_AVAILABLE);
        return processDoubleEntryTransaction(
                escrowWallet.getId(),
                learnerWallet.getId(),
                amount,
                TxnType.APPOINTMENT_REFUND,
                appointmentId,
                REFUND_APPOINTMENT_REFERENCE,
                "Refund mentor session payment"
        );
    }

    @Override
    @Transactional
    public com.mentorx.api.feature.wallet.entity.WithdrawalRequest requestWithdrawal(
            UUID userId,
            BigDecimal amount,
            BigDecimal feeAmount,
            String bankName,
            String bankAccountNo,
            String bankAccountName,
            String payoutCountry,
            PayoutMethod payoutMethod,
            String payoutReference
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        Wallet userWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_AVAILABLE);
        ensureWalletCanDebit(userWallet);
        Wallet platformRevenue = getSystemWallet(WalletAccountType.PLATFORM_REVENUE);
        Wallet platformFloat = getSystemWallet(WalletAccountType.PLATFORM_FLOAT);
        
        if (userWallet.getBalanceMxc().compareTo(amount) < 0) {
            throw new AppException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        
        BigDecimal netAmount = amount.subtract(feeAmount);
        com.mentorx.api.feature.wallet.entity.WithdrawalRequest request = com.mentorx.api.feature.wallet.entity.WithdrawalRequest.builder()
                .user(userWallet.getUser())
                .mxcAmount(amount)
                .feeMxc(feeAmount)
                .netMxc(netAmount)
                .bankName(bankName)
                .bankAccountNo(bankAccountNo)
                .bankAccountName(bankAccountName)
                .payoutCountry(blankToNull(payoutCountry))
                .payoutMethod(payoutMethod)
                .payoutReference(blankToNull(payoutReference))
                .status(WithdrawalStatus.PENDING)
                .build();
        
        request = withdrawalRequestRepository.save(request);
        UUID groupId = UUID.randomUUID();
        
        userWallet.subtractFromBalance(amount);
        WalletTransaction t1 = createTransaction(userWallet, groupId, TxnType.WITHDRAWAL, LedgerDirection.DEBIT, amount, request.getId(), "withdrawal", "Withdrawal request");
        t1.setTxnStatus(TxnStatus.PENDING);
        transactionRepository.save(t1);
        walletRepository.save(userWallet);
        
        if (feeAmount.compareTo(BigDecimal.ZERO) > 0) {
            platformRevenue.addToBalance(feeAmount);
            WalletTransaction t2 = createTransaction(platformRevenue, groupId, TxnType.WITHDRAWAL_FEE, LedgerDirection.CREDIT, feeAmount, request.getId(), "withdrawal", "Withdrawal fee");
            transactionRepository.save(t2);
            walletRepository.save(platformRevenue);
        }
        
        platformFloat.addToBalance(netAmount);
        WalletTransaction t3 = createTransaction(platformFloat, groupId, TxnType.WITHDRAWAL, LedgerDirection.CREDIT, netAmount, request.getId(), "withdrawal", "Pending withdrawal");
        transactionRepository.save(t3);
        walletRepository.save(platformFloat);
        
        return request;
    }

    @Override
    @Transactional
    public void completeWithdrawal(UUID requestId, String gatewayTxnId) {
        requireAdminFinanceAccess();
        com.mentorx.api.feature.wallet.entity.WithdrawalRequest request = withdrawalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.TRANSACTION_NOT_FOUND));

        if (request.getStatus() == WithdrawalStatus.COMPLETED) {
            return;
        }
        if (request.getStatus() != WithdrawalStatus.PROCESSING) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Withdrawal must be approved before payout completion");
        }
        UUID currentAdminId = mentorModeAccessService.getCurrentUserId();
        if (request.getReviewedBy() != null && currentAdminId.equals(request.getReviewedBy().getId())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "A different admin must complete the payout");
        }
        if (gatewayTxnId == null || gatewayTxnId.isBlank() || gatewayTxnId.length() > 255) {
            throw new AppException(ErrorCode.BAD_REQUEST, "A valid payout reference is required");
        }
        
        Wallet platformFloat = getSystemWallet(WalletAccountType.PLATFORM_FLOAT);
        UUID groupId = UUID.randomUUID();
        
        platformFloat.subtractFromBalance(request.getNetMxc());
        WalletTransaction t1 = createTransaction(platformFloat, groupId, TxnType.WITHDRAWAL, LedgerDirection.DEBIT, request.getNetMxc(), request.getId(), "withdrawal", "Withdrawal complete");
        transactionRepository.save(t1);
        walletRepository.save(platformFloat);
        
        List<WalletTransaction> userTxns = transactionRepository.findByReferenceIdAndType(requestId, "withdrawal");
        for (WalletTransaction txn : userTxns) {
            if (txn.getTxnStatus() == TxnStatus.PENDING && txn.getWallet().getAccountType() == WalletAccountType.USER_AVAILABLE) {
                txn.setTxnStatus(TxnStatus.COMPLETED);
                transactionRepository.save(txn);
            }
        }
        
        request.setStatus(WithdrawalStatus.COMPLETED);
        request.setGatewayTxnId(gatewayTxnId);
        request.setCompletedBy(mentorModeAccessService.getCurrentUserWithRoles());
        request.setPayoutAt(LocalDateTime.now());
        withdrawalRequestRepository.save(request);
    }

    @Override
    @Transactional
    public void approveWithdrawal(UUID requestId) {
        requireAdminFinanceAccess();
        com.mentorx.api.feature.wallet.entity.WithdrawalRequest request = withdrawalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.WITHDRAWAL_NOT_FOUND));
        if (request.getStatus() == WithdrawalStatus.PROCESSING) {
            return;
        }
        if (request.getStatus() != WithdrawalStatus.PENDING) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Only pending withdrawals can be approved");
        }
        request.setStatus(WithdrawalStatus.PROCESSING);
        request.setReviewedBy(mentorModeAccessService.getCurrentUserWithRoles());
        request.setReviewedAt(LocalDateTime.now());
        withdrawalRequestRepository.save(request);
    }

    @Override
    @Transactional
    public void processRefund(UUID contractId, UUID clientId, BigDecimal refundAmount) {
        if (hasOperationLedger(contractId, REFUND_CONTRACT_REFERENCE, TxnType.JOB_REFUND, LedgerDirection.CREDIT)) {
            return;
        }
        Wallet escrowWallet = resolveContractEscrowWallet(contractId);
        Wallet clientWallet = getOrCreateUserWallet(clientId, WalletAccountType.USER_AVAILABLE);
        processDoubleEntryTransaction(
                escrowWallet.getId(),
                clientWallet.getId(),
                refundAmount,
                TxnType.JOB_REFUND,
                contractId,
                REFUND_CONTRACT_REFERENCE,
                "Refund contract"
        );
    }

    @Override
    @Transactional
    public void addWelcomeBonus(UUID userId, BigDecimal bonusAmount) {
        requireAdminFinanceAccess();
        requirePositiveAmount(bonusAmount);
        Wallet platformFloat = getSystemWallet(WalletAccountType.PLATFORM_FLOAT);
        Wallet userWallet = getOrCreateUserWallet(userId, WalletAccountType.USER_AVAILABLE);
        processDoubleEntryTransaction(platformFloat.getId(), userWallet.getId(), bonusAmount, TxnType.BONUS_CREDIT, null, "bonus", "Welcome bonus");
    }

    @Override
    @Transactional
    public void rejectWithdrawal(UUID requestId, String reason) {
        requireAdminFinanceAccess();
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Rejection reason must contain 1 to 500 characters");
        }
        com.mentorx.api.feature.wallet.entity.WithdrawalRequest request = withdrawalRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.WITHDRAWAL_NOT_FOUND));

        if (request.getStatus() != com.mentorx.api.common.enums.WithdrawalStatus.PENDING 
                && request.getStatus() != com.mentorx.api.common.enums.WithdrawalStatus.PROCESSING) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Wallet userWallet = getOrCreateUserWallet(request.getUser().getId(), WalletAccountType.USER_AVAILABLE);
        Wallet platformRevenue = getSystemWallet(WalletAccountType.PLATFORM_REVENUE);
        Wallet platformFloat = getSystemWallet(WalletAccountType.PLATFORM_FLOAT);

        UUID groupId = UUID.randomUUID();

        // Hoàn tiền net từ platform float
        platformFloat.subtractFromBalance(request.getNetMxc());
        WalletTransaction t1 = createTransaction(platformFloat, groupId, TxnType.WITHDRAWAL_REFUND, LedgerDirection.DEBIT, request.getNetMxc(), request.getId(), "withdrawal", "Withdrawal reject - refund net");
        transactionRepository.save(t1);
        walletRepository.save(platformFloat);

        // Hoàn fee từ platform revenue
        if (request.getFeeMxc().compareTo(BigDecimal.ZERO) > 0) {
            platformRevenue.subtractFromBalance(request.getFeeMxc());
            WalletTransaction t2 = createTransaction(platformRevenue, groupId, TxnType.WITHDRAWAL_REFUND, LedgerDirection.DEBIT, request.getFeeMxc(), request.getId(), "withdrawal", "Withdrawal reject - refund fee");
            transactionRepository.save(t2);
            walletRepository.save(platformRevenue);
        }

        // Trả lại vào user
        userWallet.addToBalance(request.getMxcAmount());
        String userNote = "Withdrawal rejected: " + reason;
        WalletTransaction t3 = createTransaction(userWallet, groupId, TxnType.WITHDRAWAL_REFUND, LedgerDirection.CREDIT, request.getMxcAmount(), request.getId(), "withdrawal", userNote);
        transactionRepository.save(t3);
        walletRepository.save(userWallet);
        
        List<WalletTransaction> userTxns = transactionRepository.findByReferenceIdAndType(requestId, "withdrawal");
        for (WalletTransaction txn : userTxns) {
            if (txn.getTxnStatus() == TxnStatus.PENDING && txn.getWallet().getAccountType() == WalletAccountType.USER_AVAILABLE) {
                txn.setTxnStatus(TxnStatus.FAILED);
                transactionRepository.save(txn);
            }
        }

        request.setStatus(com.mentorx.api.common.enums.WithdrawalStatus.CANCELLED);
        request.setRejectionReason(reason);
        request.setReviewedBy(mentorModeAccessService.getCurrentUserWithRoles());
        request.setReviewedAt(LocalDateTime.now());
        withdrawalRequestRepository.save(request);
    }

    private WalletTransaction debit(Wallet wallet, UUID groupId, TxnType type, BigDecimal amount, UUID refId, String refType, String note) {
        wallet.subtractFromBalance(amount);
        return createTransaction(wallet, groupId, type, LedgerDirection.DEBIT, amount, refId, refType, note);
    }

    private WalletTransaction credit(Wallet wallet, UUID groupId, TxnType type, BigDecimal amount, UUID refId, String refType, String note) {
        wallet.addToBalance(amount);
        return createTransaction(wallet, groupId, type, LedgerDirection.CREDIT, amount, refId, refType, note);
    }

    private WalletTransaction createTransaction(Wallet wallet, UUID groupId, TxnType type, LedgerDirection direction,
                                                BigDecimal amount, UUID referenceId, String referenceType, String note) {
        return createTransaction(wallet, groupId, type, direction, amount, referenceId, referenceType, note,
                null, null, null, null, null, null);
    }

    private WalletTransaction createTransaction(
            Wallet wallet,
            UUID groupId,
            TxnType type,
            LedgerDirection direction,
            BigDecimal amount,
            UUID referenceId,
            String referenceType,
            String note,
            BigDecimal originalAmount,
            String originalCurrency,
            BigDecimal exchangeRateToVnd,
            BigDecimal convertedAmountVnd,
            PaymentGateway gateway,
            String gatewayTransactionId
    ) {
        String prevHash = wallet.getLedgerHash();
        String entryHash = HashUtil.generateTransactionHash(
                wallet.getId(), type, direction, amount, wallet.getBalanceMxc(), prevHash, walletSecretKey
        );
        wallet.setLedgerHash(entryHash);
        WalletTransaction transaction = WalletTransaction.builder()
                .wallet(wallet)
                .transactionGroupId(groupId)
                .txnType(type)
                .direction(direction)
                .originalAmount(originalAmount)
                .originalCurrency(originalCurrency)
                .exchangeRateToVnd(exchangeRateToVnd)
                .convertedAmountVnd(convertedAmountVnd)
                .amountMxc(amount)
                .balanceAfterMxc(wallet.getBalanceMxc())
                .referenceId(referenceId)
                .referenceType(referenceType)
                .note(note)
                .gateway(gateway != null ? gateway.name() : null)
                .gatewayTransactionId(blankToNull(gatewayTransactionId))
                .entryHash(entryHash)
                .prevEntryHash(prevHash)
                .build();
        transaction = transactionRepository.save(transaction);
        BigDecimal newBalance = wallet.getBalanceMxc();
        BigDecimal oldBalance = direction == LedgerDirection.CREDIT
                ? newBalance.subtract(amount)
                : newBalance.add(amount);
        auditLogRepository.save(com.mentorx.api.feature.wallet.entity.WalletBalanceAuditLog.builder()
                .wallet(wallet)
                .oldBalanceMxc(oldBalance)
                .newBalanceMxc(newBalance)
                .deltaMxc(newBalance.subtract(oldBalance))
                .oldVersion(0L)
                .newVersion(0L)
                .changedByTxn(transaction.getId())
                .build());
        return transaction;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private Wallet findWalletById(UUID walletId) {
        return walletRepository.findById(walletId).orElseThrow(() -> new AppException(ErrorCode.WALLET_NOT_FOUND));
    }

    private void requireTransactionReadAccess(WalletTransaction transaction) {
        if (mentorModeAccessService.isCurrentUserAdmin()) {
            return;
        }
        if (transaction.getWallet().getUser() == null) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
        mentorModeAccessService.requireSelfOrAdmin(transaction.getWallet().getUser().getId());
    }

    private void requireAdminFinanceAccess() {
        if (!mentorModeAccessService.isCurrentUserAdmin()) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }
    }

    private void requirePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Financial amount must be greater than zero");
        }
    }

    private BigDecimal normalizeNonNegativeAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        return amount;
    }

    private void ensureWalletCanDebit(Wallet wallet) {
        if (!Boolean.TRUE.equals(wallet.getIsActive())) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "This wallet is frozen");
        }
    }

    private BigDecimal calculateLedgerBalance(UUID walletId) {
        return transactionRepository.findByWalletIdOrderByCreatedAt(walletId).stream()
                .filter(transaction -> transaction.getTxnStatus() == TxnStatus.COMPLETED)
                .map(transaction -> transaction.getDirection() == LedgerDirection.CREDIT
                        ? transaction.getAmountMxc()
                        : transaction.getAmountMxc().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Wallet findWalletByIdForUpdate(UUID walletId) {
        return walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AppException(ErrorCode.WALLET_NOT_FOUND));
    }

    private Wallet getOrCreateUserWallet(UUID userId, WalletAccountType type) {
        return walletRepository.findByUserIdAndAccountTypeForUpdate(userId, type).orElseGet(() -> {
            User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
            return walletRepository.save(Wallet.builder().user(user).accountType(type).build());
        });
    }

    private Wallet resolveContractEscrowWallet(UUID contractId) {
        return transactionRepository.findByReferenceId(contractId).stream()
                .filter(transaction -> transaction.getTxnType() == TxnType.JOB_PAYMENT)
                .filter(transaction -> transaction.getDirection() == LedgerDirection.CREDIT)
                .filter(transaction -> transaction.getWallet().getAccountType() == WalletAccountType.ESCROW)
                .max(Comparator.comparing(WalletTransaction::getCreatedAt))
                .map(WalletTransaction::getWallet)
                .orElseGet(() -> getSystemWallet(WalletAccountType.ESCROW));
    }

    @Override
    public org.springframework.data.domain.Page<com.mentorx.api.feature.wallet.dto.response.WithdrawalResponse> getUserWithdrawals(UUID userId, org.springframework.data.domain.Pageable pageable) {
        return withdrawalRequestRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(walletMapper::toWithdrawalResponse);
    }

    private Wallet getSystemWallet(WalletAccountType type) {
        return walletRepository.findByUserIsNullAndAccountTypeForUpdate(type)
                .orElseGet(() -> walletRepository.save(Wallet.builder().accountType(type).build()));
    }

    private boolean hasOperationLedger(UUID referenceId, String referenceType, TxnType txnType, LedgerDirection direction) {
        return transactionRepository.existsByReferenceIdAndReferenceTypeAndTxnTypeAndDirection(
                referenceId,
                referenceType,
                txnType,
                direction
        );
    }
}
