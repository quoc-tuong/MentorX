package com.mentorx.api.feature.coupon.dto.request;

import com.mentorx.api.common.enums.CouponDiscountType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
public class CouponUpdateRequest {

    @Size(min = 6, max = 20, message = "Code must be between 6 and 20 characters")
    @Pattern(regexp = "^[A-Za-z0-9]+$", message = "Code must contain only letters and numbers")
    @Pattern(regexp = "^(?=.*[0-9]).+$", message = "Code must contain at least one number")
    private String code;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    private CouponDiscountType discountType;

    @DecimalMin(value = "1", message = "Discount percent must be at least 1")
    @DecimalMax(value = "100", message = "Discount percent must not exceed 100")
    private BigDecimal discountPercent;

    @DecimalMin(value = "0.01", message = "Discount amount must be greater than 0")
    private BigDecimal discountAmountMxc;

    @DecimalMin(value = "0.0", inclusive = true, message = "Max discount amount must be greater than or equal to 0")
    private BigDecimal maxDiscountAmountMxc;

    private Boolean clearMaxDiscountAmount;

    @DecimalMin(value = "0.0", inclusive = true, message = "Minimum purchase amount must be greater than or equal to 0")
    private BigDecimal minPurchaseAmountMxc;

    private Boolean clearMinPurchaseAmount;

    private Boolean appliesToAllCourses;

    private List<UUID> courseIds;

    @Min(value = 1, message = "Total usage limit must be at least 1")
    private Integer usageLimitTotal;

    private Boolean clearUsageLimitTotal;

    @Min(value = 1, message = "Per-user usage limit must be at least 1")
    private Integer usageLimitPerUser;

    private LocalDateTime startsAt;

    private Boolean clearStartsAt;

    private LocalDateTime expiresAt;

    private Boolean clearExpiresAt;

    private Boolean active;
}
