package com.mentorx.api.feature.coupon.repository;

import com.mentorx.api.feature.coupon.entity.Coupon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, UUID> {
    Page<Coupon> findByInstructorIdAndDeletedAtIsNull(UUID instructorId, Pageable pageable);
    Optional<Coupon> findByIdAndDeletedAtIsNull(UUID id);
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
    Optional<Coupon> findByCodeIgnoreCaseAndDeletedAtIsNull(String code);
}
