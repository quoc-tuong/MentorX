package com.mentorx.api.feature.wallet.service.impl;

import com.mentorx.api.common.enums.PaymentGateway;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.dto.response.MxcConversionResult;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import com.mentorx.api.feature.wallet.repository.DepositOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositOrderPersistenceServiceTest {

    private final UUID userId = UUID.randomUUID();
    private UserRepository userRepository;
    private DepositOrderRepository depositOrderRepository;
    private DepositOrderPersistenceService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        depositOrderRepository = mock(DepositOrderRepository.class);
        service = new DepositOrderPersistenceService(userRepository, depositOrderRepository);
        User user = new User();
        user.setId(userId);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
    }

    @Test
    void sameKeyAndPayloadReturnsExistingOrderWithoutInsert() {
        DepositOrder existing = DepositOrder.builder()
                .idempotencyKeyHash("key-hash")
                .idempotencyRequestHash("request-hash")
                .build();
        when(depositOrderRepository.findByUserIdAndGatewayAndIdempotencyKeyHash(
                userId,
                PaymentGateway.VNPAY,
                "key-hash"
        )).thenReturn(Optional.of(existing));

        DepositOrder result = service.create(
                userId,
                conversion(),
                PaymentGateway.VNPAY,
                "new-gateway-order",
                null,
                "key-hash",
                "request-hash"
        );

        assertThat(result).isSameAs(existing);
        assertThat(result.isIdempotencyReplay()).isTrue();
        verify(depositOrderRepository, never()).save(any());
    }

    @Test
    void sameKeyWithDifferentPayloadIsRejected() {
        DepositOrder existing = DepositOrder.builder()
                .idempotencyKeyHash("key-hash")
                .idempotencyRequestHash("original-request")
                .build();
        when(depositOrderRepository.findByUserIdAndGatewayAndIdempotencyKeyHash(
                userId,
                PaymentGateway.MOMO,
                "key-hash"
        )).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(
                userId,
                conversion(),
                PaymentGateway.MOMO,
                "new-gateway-order",
                null,
                "key-hash",
                "different-request"
        ))
                .isInstanceOf(AppException.class)
                .satisfies(error -> assertThat(((AppException) error).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
        verify(depositOrderRepository, never()).save(any());
    }

    private MxcConversionResult conversion() {
        return new MxcConversionResult(
                new BigDecimal("100000"),
                "VND",
                BigDecimal.ONE,
                new BigDecimal("100000"),
                new BigDecimal("100")
        );
    }
}
