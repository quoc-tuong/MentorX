package com.mentorx.api.feature.coupon.dto.response;

import com.mentorx.api.common.enums.CourseProductType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponCourseSummaryResponse {
    private UUID id;
    private String title;
    private String thumbnailUrl;
    private CourseProductType productType;
    private BigDecimal priceMxc;
}
