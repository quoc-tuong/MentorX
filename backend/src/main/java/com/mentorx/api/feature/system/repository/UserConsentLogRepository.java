package com.mentorx.api.feature.system.repository;

import com.mentorx.api.feature.system.entity.UserConsentLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface UserConsentLogRepository extends JpaRepository<UserConsentLog, UUID> {

    List<UserConsentLog> findByUserIdOrderByConsentedAtDesc(UUID userId);
}
