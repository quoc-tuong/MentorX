package com.mentorx.api.feature.wallet.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.wallet.dto.request.DepositRequest;
import com.mentorx.api.feature.wallet.dto.response.WalletTransactionResponse;
import com.mentorx.api.feature.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Profile("dev")
@RestController
@RequestMapping("/api/v1/wallet/dev")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo.wallet-topup-enabled", havingValue = "true")
public class DevWalletController {

    private final WalletService walletService;
    private final MentorModeAccessService mentorModeAccessService;

    @PostMapping("/top-up")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<WalletTransactionResponse>> topUpCurrentUser(
            @Valid @RequestBody DepositRequest request
    ) {
        UUID userId = mentorModeAccessService.getCurrentUserId();
        WalletTransactionResponse transaction = walletService.deposit(userId, new DepositRequest(
                request.amount(),
                "Dev-only wallet top-up for job funding demo",
                "DEV_DEMO",
                null
        ));
        return ResponseEntity.ok(ApiResponse.success("Dev wallet top-up created", transaction));
    }
}
