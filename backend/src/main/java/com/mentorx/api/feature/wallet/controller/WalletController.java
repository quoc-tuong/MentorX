package com.mentorx.api.feature.wallet.controller;

import com.mentorx.api.common.enums.PaymentGateway;
import com.mentorx.api.common.enums.TxnType;
import com.mentorx.api.common.enums.WalletAccountType;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.wallet.dto.request.ConversionPreviewRequest;
import com.mentorx.api.feature.wallet.dto.request.DepositCreateRequest;
import com.mentorx.api.feature.wallet.dto.request.TransferRequest;
import com.mentorx.api.feature.wallet.dto.request.WithdrawCreateRequest;
import com.mentorx.api.feature.wallet.dto.response.DepositOrderResponse;
import com.mentorx.api.feature.wallet.dto.response.FinancialSummaryResponse;
import com.mentorx.api.feature.wallet.dto.response.MxcConversionResult;
import com.mentorx.api.feature.wallet.dto.response.WalletResponse;
import com.mentorx.api.feature.wallet.dto.response.WalletTransactionResponse;
import com.mentorx.api.feature.wallet.dto.response.WithdrawalResponse;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import com.mentorx.api.feature.wallet.entity.WithdrawalRequest;
import com.mentorx.api.feature.wallet.mapper.WalletMapper;
import com.mentorx.api.feature.wallet.repository.WithdrawalRequestRepository;
import com.mentorx.api.feature.wallet.service.MxcConversionService;
import com.mentorx.api.feature.wallet.service.WalletService;
import com.mentorx.api.feature.user.repository.UserBankAccountRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;
    private final MxcConversionService mxcConversionService;
    private final WalletMapper walletMapper;
    private final WithdrawalRequestRepository withdrawalRequestRepository;
    private final MentorModeAccessService mentorModeAccessService;
    private final UserBankAccountRepository userBankAccountRepository;
    private final com.mentorx.api.feature.system.service.FileStorageService fileStorageService;

    @Value("${app.wallet.withdrawal-fee-percent:2}")
    private BigDecimal withdrawalFeePercent;

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<WalletResponse>>> getUserWallets(@PathVariable UUID userId) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        return ResponseEntity.ok(ApiResponse.success(walletService.getUserWallets(userId)));
    }

    @GetMapping("/user/{userId}/type/{accountType}")
    public ResponseEntity<ApiResponse<WalletResponse>> getUserWallet(
            @PathVariable UUID userId,
            @PathVariable WalletAccountType accountType
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        return ResponseEntity.ok(ApiResponse.success(walletService.getUserWallet(userId, accountType)));
    }

    @GetMapping("/user/{userId}/balance")
    public ResponseEntity<ApiResponse<Map<String, BigDecimal>>> getUserBalance(@PathVariable UUID userId) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        Map<String, BigDecimal> balances = new HashMap<>();
        balances.put("total", walletService.getUserTotalBalance(userId));
        balances.put("available", walletService.getUserAvailableBalance(userId));
        balances.put("pending", walletService.getUserPendingBalance(userId));
        balances.put("escrow", walletService.getUserEscrowBalance(userId));
        return ResponseEntity.ok(ApiResponse.success(balances));
    }

    @GetMapping("/me/balance")
    public ResponseEntity<ApiResponse<Map<String, BigDecimal>>> getMyBalance() {
        UUID userId = mentorModeAccessService.getCurrentUserId();
        Map<String, BigDecimal> balances = new HashMap<>();
        balances.put("total", walletService.getUserTotalBalance(userId));
        balances.put("available", walletService.getUserAvailableBalance(userId));
        balances.put("pending", walletService.getUserPendingBalance(userId));
        balances.put("escrow", walletService.getUserEscrowBalance(userId));
        return ResponseEntity.ok(ApiResponse.success(balances));
    }

    @PostMapping("/conversion-preview")
    public ResponseEntity<ApiResponse<MxcConversionResult>> previewConversion(
            @Valid @RequestBody ConversionPreviewRequest request
    ) {
        MxcConversionResult result = mxcConversionService.convertToMxc(
                request.originalAmount(),
                request.originalCurrency()
        );
        return ResponseEntity.ok(ApiResponse.success("Conversion preview generated", result));
    }

    @PostMapping("/deposit")
    public ResponseEntity<ApiResponse<DepositOrderResponse>> createDeposit(
            @RequestParam UUID userId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody DepositCreateRequest request,
            jakarta.servlet.http.HttpServletRequest httpServletRequest
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        String origin = httpServletRequest.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            origin = httpServletRequest.getHeader("Referer");
            if (origin != null && origin.endsWith("/")) {
                origin = origin.substring(0, origin.length() - 1);
            }
        }
        String returnUrl = request.returnUrl() != null ? request.returnUrl() : (origin != null ? origin + "/payment/payos-return" : null);
        String cancelUrl = request.cancelUrl() != null ? request.cancelUrl() : (origin != null ? origin + "/payment/payos-return" : null);

        DepositOrder order = walletService.createDepositOrder(
                userId,
                request.resolvedAmount(),
                request.resolvedCurrency(),
                parseGateway(request.gateway()),
                returnUrl,
                cancelUrl,
                "Wallet deposit order created",
                idempotencyKey,
                com.mentorx.api.common.util.IdempotencyKeyUtil.requestHash(
                        request.resolvedAmount().stripTrailingZeros().toPlainString(),
                        request.resolvedCurrency(),
                        request.gateway()
                )
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Deposit order created", walletMapper.toDepositOrderResponse(order)));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<ApiResponse<WithdrawalResponse>> createWithdrawal(
            @RequestParam UUID userId,
            @Valid @RequestBody WithdrawCreateRequest request
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        var payoutAccount = userBankAccountRepository.findByUserIdAndIsDefaultTrue(userId)
                .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "A default payout account is required"));
        BigDecimal feeAmount = BigDecimal.ZERO;
                
                

        WithdrawalRequest withdrawalRequest = walletService.requestWithdrawal(
                userId,
                request.mxcAmount(),
                feeAmount,
                payoutAccount.getBankName(),
                payoutAccount.getAccountNumber(),
                payoutAccount.getAccountHolderName(),
                payoutAccount.getPayoutCountry(),
                payoutAccount.getPayoutMethod(),
                payoutAccount.getId().toString()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Withdrawal request created", walletMapper.toWithdrawalResponse(withdrawalRequest)));
    }

    @GetMapping("/withdraw/{requestId}")
    public ResponseEntity<ApiResponse<WithdrawalResponse>> getWithdrawalStatus(@PathVariable UUID requestId) {
        WithdrawalRequest request = withdrawalRequestRepository.findById(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.WITHDRAWAL_NOT_FOUND));
        mentorModeAccessService.requireSelfOrAdmin(request.getUser().getId());
        return ResponseEntity.ok(ApiResponse.success(walletMapper.toWithdrawalResponse(request)));
    }

    @GetMapping("/admin/financial-summary")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FinancialSummaryResponse>> getFinancialSummary() {
        return ResponseEntity.ok(ApiResponse.success(walletService.getFinancialSummary()));
    }

    @GetMapping("/admin/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<com.mentorx.api.feature.wallet.entity.WalletBalanceAuditLog>>> getAuditLogs(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(walletService.getAuditLogs(pageable)));
    }

    @GetMapping("/admin/transactions")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<WalletTransactionResponse>>> getAdminTransactions(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(walletService.getAdminTransactions(pageable)));
    }

    @PostMapping("/admin/withdraw/{requestId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> approveWithdrawal(
            @PathVariable UUID requestId
    ) {
        walletService.approveWithdrawal(requestId);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal approved and awaiting payout confirmation"));
    }

    @PostMapping("/admin/withdraw/{requestId}/complete")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> completeWithdrawal(
            @PathVariable UUID requestId,
            @RequestParam String gatewayTxnId
    ) {
        walletService.completeWithdrawal(requestId, gatewayTxnId);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal payout completed"));
    }

    @PostMapping("/admin/wallets/{walletId}/freeze")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> freezeWallet(@PathVariable UUID walletId, @RequestParam String reason) {
        walletService.freezeWallet(walletId, reason);
        return ResponseEntity.ok(ApiResponse.success("Wallet frozen", null));
    }

    @PostMapping("/admin/wallets/{walletId}/unfreeze")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> unfreezeWallet(@PathVariable UUID walletId) {
        walletService.unfreezeWallet(walletId);
        return ResponseEntity.ok(ApiResponse.success("Wallet unfrozen", null));
    }

    @PostMapping("/admin/wallets/{walletId}/reconcile")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> reconcileWallet(@PathVariable UUID walletId) {
        walletService.reconcileWallet(walletId);
        return ResponseEntity.ok(ApiResponse.success("Wallet reconciliation completed", null));
    }

    @GetMapping("/admin/wallets/reconciliation-required")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<WalletResponse>>> getWalletsRequiringReconciliation() {
        return ResponseEntity.ok(ApiResponse.success(walletService.getWalletsRequiringReconciliation()));
    }

    @PostMapping("/admin/withdraw/{requestId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> rejectWithdrawal(
            @PathVariable UUID requestId,
            @RequestParam String reason
    ) {
        walletService.rejectWithdrawal(requestId, reason);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal rejected and funds returned"));
    }

    @PostMapping("/admin/withdraw/{requestId}/upload-proof")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> uploadPayoutProof(
            @PathVariable UUID requestId,
            @RequestParam("file") MultipartFile file
    ) {
        if (file.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Proof file is required");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Only image files are allowed");
        }
        WithdrawalRequest request = withdrawalRequestRepository.findById(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.WITHDRAWAL_NOT_FOUND));

        String storedRef = fileStorageService.store(file, "payout-proofs");
        String fileUrl = (storedRef.startsWith("http://") || storedRef.startsWith("https://"))
                ? storedRef
                : ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/uploads/")
                    .path(storedRef)
                    .toUriString();

        request.setPayoutProofUrl(fileUrl);
        withdrawalRequestRepository.save(request);
        return ResponseEntity.ok(ApiResponse.success("Proof uploaded", fileUrl));
    }

    @GetMapping("/user/{userId}/transactions")
    public ResponseEntity<ApiResponse<Page<WalletTransactionResponse>>> getUserTransactions(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) TxnType type
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        Page<WalletTransactionResponse> data = type == null
                ? walletService.getUserTransactions(userId, PageRequest.of(page, size))
                : walletService.getTransactionsByType(userId, type, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(data));
    }

    @GetMapping("/user/{userId}/withdrawals")
    public ResponseEntity<ApiResponse<Page<WithdrawalResponse>>> getUserWithdrawals(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        mentorModeAccessService.requireSelfOrAdmin(userId);
        Page<WithdrawalResponse> data = walletService.getUserWithdrawals(userId, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(data));
    }

    @GetMapping("/transactions/{transactionId}")
    public ResponseEntity<ApiResponse<WalletTransactionResponse>> getTransaction(@PathVariable UUID transactionId) {
        return ResponseEntity.ok(ApiResponse.success(walletService.getTransactionById(transactionId)));
    }

    @GetMapping("/transactions/group/{groupId}")
    public ResponseEntity<ApiResponse<List<WalletTransactionResponse>>> getTransactionGroup(@PathVariable UUID groupId) {
        return ResponseEntity.ok(ApiResponse.success(walletService.getTransactionsByGroup(groupId)));
    }

    @GetMapping("/admin/withdrawals")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<WithdrawalResponse>>> listWithdrawals() {
        List<WithdrawalRequest> requests = withdrawalRequestRepository.findAllByOrderByCreatedAtDesc();
        return ResponseEntity.ok(ApiResponse.success(walletMapper.toWithdrawalResponseList(requests)));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<WalletTransactionResponse>> transfer(
            @RequestParam UUID fromUserId,
            @Valid @RequestBody TransferRequest request
    ) {
        mentorModeAccessService.requireSelfOrAdmin(fromUserId);
        return ResponseEntity.ok(ApiResponse.success(walletService.transfer(fromUserId, request)));
    }

    @PostMapping("/admin/bonus")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> giveBonus(
            @RequestParam UUID userId,
            @RequestParam BigDecimal amount
    ) {
        walletService.addWelcomeBonus(userId, amount);
        return ResponseEntity.ok(ApiResponse.success("Bonus of " + amount + " MXC granted to user"));
    }

    private PaymentGateway parseGateway(String gateway) {
        try {
            PaymentGateway parsedGateway = PaymentGateway.valueOf(gateway.trim().toUpperCase(Locale.ROOT));
            if (parsedGateway != PaymentGateway.PAYOS) {
                throw new AppException(ErrorCode.INVALID_PAYMENT_METHOD, "Only PayOS is supported for web deposits");
            }
            return parsedGateway;
        } catch (Exception ex) {
            if (ex instanceof AppException appException) {
                throw appException;
            }
            throw new AppException(ErrorCode.INVALID_PAYMENT_METHOD, "Unsupported payment gateway: " + gateway);
        }
    }
}
