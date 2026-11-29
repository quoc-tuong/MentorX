package com.mentorx.api.feature.coupon.service;

import com.mentorx.api.feature.coupon.dto.request.CouponCreateRequest;
import com.mentorx.api.feature.coupon.dto.request.CouponUpdateRequest;
import com.mentorx.api.feature.coupon.dto.response.CouponResponse;
import com.mentorx.api.feature.coupon.dto.response.CouponValidationResponse;
import com.mentorx.api.feature.coupon.entity.Coupon;
import com.mentorx.api.feature.coupon.entity.CouponRedemption;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.UUID;

public interface CouponService {

    CouponResponse createCoupon(UUID mentorId, CouponCreateRequest request);

    CouponResponse updateCoupon(UUID mentorId, UUID couponId, CouponUpdateRequest request);

    void deleteCoupon(UUID mentorId, UUID couponId);

    CouponResponse getCouponById(UUID mentorId, UUID couponId);

    Page<CouponResponse> getCouponsByMentor(UUID mentorId, Pageable pageable);

    CouponValidationResponse previewCoupon(UUID buyerId, String code, UUID courseId);

    /**
     * Validates a coupon code against a course/buyer and returns the resolved discount.
     * Does not record the redemption — callers that go on to charge the buyer must call
     * {@link #recordRedemption} themselves once the purchase actually succeeds.
     */
    CouponApplication resolveApplication(String code, UUID courseId, UUID buyerId, BigDecimal basePrice);

    CouponRedemption recordRedemption(Coupon coupon, UUID buyerId, UUID courseId, UUID enrollmentId, BigDecimal discountAmountMxc);
}
