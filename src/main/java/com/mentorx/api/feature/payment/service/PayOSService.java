package com.mentorx.api.feature.payment.service;

import com.mentorx.api.feature.payment.dto.request.PayOSPaymentRequest;
import com.mentorx.api.feature.payment.dto.response.PayOSPaymentResponse;
import com.mentorx.api.feature.payment.dto.response.PayOSReturnResponse;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface PayOSService {
    default PayOSPaymentResponse createPayment(PayOSPaymentRequest request, HttpServletRequest httpRequest) {
        return createPayment(request, httpRequest, null);
    }

    PayOSPaymentResponse createPayment(
            PayOSPaymentRequest request,
            HttpServletRequest httpRequest,
            String idempotencyKey
    );

    PayOSPaymentResponse createPaymentForOrder(DepositOrder depositOrder, HttpServletRequest httpRequest, String returnUrl, String cancelUrl);

    PayOSReturnResponse processReturn(Map<String, String> params);

    PayOSReturnResponse checkStatus(long orderCode);

    void processWebhook(Map<String, Object> payload);
}
