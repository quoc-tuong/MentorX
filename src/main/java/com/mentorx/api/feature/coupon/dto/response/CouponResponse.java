package com.mentorx.api.feature.coupon.dto.response;

import com.mentorx.api.common.enums.CouponDiscountType;
import com.mentorx.api.common.enums.CouponEffectiveStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponResponse {
    private UUID id;
    private UUID instructorId;
    private String code;
    private String description;
    private CouponDiscountType discountType;
    private BigDecimal discountPercent;
    private BigDecimal discountAmountMxc;
    private BigDecimal maxDiscountAmountMxc;
    private BigDecimal minPurchaseAmountMxc;
    private Boolean appliesToAllCourses;
    private List<CouponCourseSummaryResponse> courses;
    private Integer usageLimitTotal;
    private Integer usageLimitPerUser;
    private Integer timesUsed;
    private LocalDateTime startsAt;
    private LocalDateTime expiresAt;
    private Boolean active;
    private CouponEffectiveStatus effectiveStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
