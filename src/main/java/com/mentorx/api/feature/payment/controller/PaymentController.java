package com.mentorx.api.feature.payment.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.feature.payment.dto.request.PayOSPaymentRequest;
import com.mentorx.api.feature.payment.dto.response.PayOSPaymentResponse;
import com.mentorx.api.feature.payment.dto.response.PayOSReturnResponse;
import com.mentorx.api.feature.payment.service.PayOSService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payment")
@RequiredArgsConstructor
@Tag(name = "Payment", description = "Payment APIs")
@Slf4j
public class PaymentController {

    private final PayOSService payOSService;

    @PostMapping("/payos/create")
    @Operation(summary = "Create PayOS payment URL")
    public ResponseEntity<ApiResponse<PayOSPaymentResponse>> createPayOSPayment(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PayOSPaymentRequest request,
            HttpServletRequest httpRequest) {

        log.info("Creating PayOS payment for amount: {}", request.getAmount());
        PayOSPaymentResponse response = payOSService.createPayment(request, httpRequest, idempotencyKey);

        return ResponseEntity.ok(ApiResponse.success("Payment URL created successfully", response));
    }

    @GetMapping("/payos/return")
    @Operation(summary = "PayOS payment return URL (for frontend redirect)")
    public ResponseEntity<ApiResponse<PayOSReturnResponse>> payOSReturn(
            @RequestParam Map<String, String> params) {

        log.info("Received PayOS return with params: {}", params.keySet());
        PayOSReturnResponse response = payOSService.processReturn(params);

        return ResponseEntity.ok(ApiResponse.success("Payment processed", response));
    }

    @GetMapping("/payos/status/{orderCode}")
    @Operation(summary = "Check PayOS payment status for the authenticated deposit owner")
    public ResponseEntity<ApiResponse<PayOSReturnResponse>> payOSStatus(
            @PathVariable Long orderCode) {

        log.info("Checking PayOS status for order: {}", orderCode);
        PayOSReturnResponse response = payOSService.checkStatus(orderCode);

        return ResponseEntity.ok(ApiResponse.success("Payment status checked", response));
    }

    @PostMapping("/payos/webhook")
    @Operation(summary = "PayOS payment webhook")
    public ResponseEntity<ApiResponse<Void>> payOSWebhook(
            @RequestBody Map<String, Object> payload) {

        log.info("Received PayOS webhook with keys: {}", payload.keySet());
        payOSService.processWebhook(payload);

        return ResponseEntity.ok(ApiResponse.success("Webhook received", null));
    }

}
