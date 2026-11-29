package com.mentorx.api.feature.wallet.service.impl;

import com.mentorx.api.common.enums.PaymentGateway;
import com.mentorx.api.common.enums.TxnStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.dto.response.MxcConversionResult;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import com.mentorx.api.feature.wallet.repository.DepositOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DepositOrderPersistenceService {

    private final UserRepository userRepository;
    private final DepositOrderRepository depositOrderRepository;

    @Transactional
    public DepositOrder create(
            java.util.UUID userId,
            MxcConversionResult conversion,
            PaymentGateway gateway,
            String gatewayOrderId,
            String gatewayTxnId,
            String idempotencyKeyHash,
            String idempotencyRequestHash
    ) {
        User user = (idempotencyKeyHash == null
                ? userRepository.findById(userId)
                : userRepository.findByIdForUpdate(userId))
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        PaymentGateway resolvedGateway = gateway == null ? PaymentGateway.MANUAL : gateway;
        if (idempotencyKeyHash != null) {
            DepositOrder existing = depositOrderRepository
                    .findByUserIdAndGatewayAndIdempotencyKeyHash(
                            userId,
                            resolvedGateway,
                            idempotencyKeyHash
                    )
                    .orElse(null);
            if (existing != null) {
                if (!idempotencyRequestHash.equals(existing.getIdempotencyRequestHash())) {
                    throw new AppException(
                            ErrorCode.BAD_REQUEST,
                            "This Idempotency-Key was already used with a different payment request."
                    );
                }
                existing.setIdempotencyReplay(true);
                return existing;
            }
        }

        DepositOrder order = DepositOrder.builder()
                .user(user)
                .gateway(resolvedGateway)
                .gatewayOrderId(
                        gatewayOrderId != null && !gatewayOrderId.isBlank()
                                ? gatewayOrderId
                                : resolvedGateway.name() + "_" + System.currentTimeMillis()
                )
                .gatewayTxnId(blankToNull(gatewayTxnId))
                .realAmount(conversion.originalAmount())
                .realCurrency(conversion.originalCurrency())
                .convertedAmountVnd(conversion.convertedAmountVnd())
                .mxcAmount(conversion.amountMxc())
                .exchangeRate(conversion.exchangeRateToVnd())
                .txnStatus(TxnStatus.PENDING)
                .idempotencyKeyHash(idempotencyKeyHash)
                .idempotencyRequestHash(idempotencyKeyHash == null ? null : idempotencyRequestHash)
                .build();
        return depositOrderRepository.save(order);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
