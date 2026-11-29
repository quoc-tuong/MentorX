package com.mentorx.api.feature.wallet.repository;

import com.mentorx.api.common.enums.PaymentGateway;
import com.mentorx.api.feature.wallet.entity.DepositOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface DepositOrderRepository extends JpaRepository<DepositOrder, UUID> {
    Optional<DepositOrder> findByGatewayAndGatewayOrderId(PaymentGateway gateway, String gatewayOrderId);

    Optional<DepositOrder> findByGatewayOrderId(String gatewayOrderId);

    Optional<DepositOrder> findByUserIdAndGatewayAndIdempotencyKeyHash(
            UUID userId,
            PaymentGateway gateway,
            String idempotencyKeyHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select d from DepositOrder d where d.gateway = :gateway and d.gatewayOrderId = :orderId")
    Optional<DepositOrder> findByGatewayAndGatewayOrderIdForUpdate(
            @org.springframework.data.repository.query.Param("gateway") PaymentGateway gateway,
            @org.springframework.data.repository.query.Param("orderId") String orderId);

    boolean existsByGatewayAndGatewayTxnId(PaymentGateway gateway, String gatewayTxnId);

    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(d.mxcAmount), 0) FROM DepositOrder d WHERE d.createdAt >= :startOfDay AND d.txnStatus = 'COMPLETED'")
    java.math.BigDecimal getTodayTotalDeposits(@org.springframework.data.repository.query.Param("startOfDay") java.time.LocalDateTime startOfDay);
}
