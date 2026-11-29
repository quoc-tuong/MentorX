package com.mentorx.api.feature.coupon.repository;

import com.mentorx.api.feature.coupon.entity.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, UUID> {
    long countByCouponIdAndUserId(UUID couponId, UUID userId);
}
