package com.mentorx.api.feature.wallet.repository;

import com.mentorx.api.feature.wallet.entity.WithdrawalRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WithdrawalRequestRepository extends JpaRepository<WithdrawalRequest, UUID> {
    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(w.mxcAmount), 0) FROM WithdrawalRequest w WHERE w.createdAt >= :startOfDay AND w.status = 'COMPLETED'")
    java.math.BigDecimal getTodayTotalWithdrawals(@org.springframework.data.repository.query.Param("startOfDay") java.time.LocalDateTime startOfDay);

    long countByStatus(com.mentorx.api.common.enums.WithdrawalStatus status);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user"})
    List<WithdrawalRequest> findAllByOrderByCreatedAtDesc();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user"})
    org.springframework.data.domain.Page<WithdrawalRequest> findByUserIdOrderByCreatedAtDesc(UUID userId, org.springframework.data.domain.Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WithdrawalRequest w WHERE w.id = :requestId")
    Optional<WithdrawalRequest> findByIdForUpdate(@Param("requestId") UUID requestId);
}
