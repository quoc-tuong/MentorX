package com.mentorx.api.feature.coupon.service;

import com.mentorx.api.feature.coupon.entity.Coupon;

import java.math.BigDecimal;

public record CouponApplication(Coupon coupon, BigDecimal discountAmountMxc, BigDecimal finalPriceMxc) {
}
