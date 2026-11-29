package com.mentorx.api.feature.coupon.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponValidationResponse {
    private CouponResponse coupon;
    private BigDecimal basePriceMxc;
    private BigDecimal discountAmountMxc;
    private BigDecimal finalPriceMxc;
}
