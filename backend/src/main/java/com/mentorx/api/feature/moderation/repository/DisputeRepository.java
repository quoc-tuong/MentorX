package com.mentorx.api.feature.moderation.repository;

import com.mentorx.api.feature.moderation.entity.Dispute;
import com.mentorx.api.feature.moderation.enums.DisputeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.UUID;

@Repository
public interface DisputeRepository extends JpaRepository<Dispute, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Dispute d WHERE d.id = :disputeId")
    java.util.Optional<Dispute> findByIdForUpdate(@Param("disputeId") UUID disputeId);

    Page<Dispute> findByInitiatorIdOrRespondentId(UUID initiatorId, UUID respondentId, Pageable pageable);
    boolean existsByContractIdAndStatusIn(UUID contractId, Collection<DisputeStatus> statuses);
}
