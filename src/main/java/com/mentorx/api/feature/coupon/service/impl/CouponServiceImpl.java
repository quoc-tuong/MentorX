package com.mentorx.api.feature.coupon.service.impl;

import com.mentorx.api.common.enums.CouponDiscountType;
import com.mentorx.api.common.enums.CouponEffectiveStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.coupon.dto.request.CouponCreateRequest;
import com.mentorx.api.feature.coupon.dto.request.CouponUpdateRequest;
import com.mentorx.api.feature.coupon.dto.response.CouponCourseSummaryResponse;
import com.mentorx.api.feature.coupon.dto.response.CouponResponse;
import com.mentorx.api.feature.coupon.dto.response.CouponValidationResponse;
import com.mentorx.api.feature.coupon.entity.Coupon;
import com.mentorx.api.feature.coupon.entity.CouponRedemption;
import com.mentorx.api.feature.coupon.repository.CouponRedemptionRepository;
import com.mentorx.api.feature.coupon.repository.CouponRepository;
import com.mentorx.api.feature.coupon.service.CouponApplication;
import com.mentorx.api.feature.coupon.service.CouponService;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.entity.CourseEnrollment;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CouponServiceImpl implements CouponService {

    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final UserRepository userRepository;
    private final MentorModeAccessService mentorModeAccessService;

    @Override
    @Transactional
    public CouponResponse createCoupon(UUID mentorId, CouponCreateRequest request) {
        mentorModeAccessService.requireApprovedMentorContentAccess(mentorId);
        User instructor = userRepository.findById(mentorId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String normalizedCode = normalizeCode(request.getCode());
        if (couponRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new AppException(ErrorCode.COUPON_CODE_ALREADY_EXISTS);
        }

        boolean appliesToAll = Boolean.TRUE.equals(request.getAppliesToAllCourses());
        List<Course> courses = appliesToAll
                ? new ArrayList<>()
                : resolveOwnedCourses(mentorId, request.getCourseIds());

        Coupon coupon = Coupon.builder()
                .instructor(instructor)
                .code(normalizedCode)
                .description(request.getDescription())
                .discountType(request.getDiscountType())
                .discountPercent(request.getDiscountPercent())
                .discountAmountMxc(request.getDiscountAmountMxc())
                .maxDiscountAmountMxc(request.getMaxDiscountAmountMxc())
                .minPurchaseAmountMxc(request.getMinPurchaseAmountMxc())
                .appliesToAllCourses(appliesToAll)
                .courses(courses)
                .usageLimitTotal(request.getUsageLimitTotal())
                .usageLimitPerUser(request.getUsageLimitPerUser() != null ? request.getUsageLimitPerUser() : 1)
                .startsAt(request.getStartsAt())
                .expiresAt(request.getExpiresAt())
                .active(request.getActive() == null || request.getActive())
                .build();

        validateDiscountFields(coupon);
        validateDateRange(coupon.getStartsAt(), coupon.getExpiresAt());
        if (!appliesToAll && coupon.getCourses().isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Select at least one course/document or apply to all");
        }

        return toResponse(couponRepository.save(coupon));
    }

    @Override
    @Transactional
    public CouponResponse updateCoupon(UUID mentorId, UUID couponId, CouponUpdateRequest request) {
        Coupon coupon = findOwnedCoupon(mentorId, couponId);

        if (request.getCode() != null) {
            String normalizedCode = normalizeCode(request.getCode());
            if (couponRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, couponId)) {
                throw new AppException(ErrorCode.COUPON_CODE_ALREADY_EXISTS);
            }
            coupon.setCode(normalizedCode);
        }
        if (request.getDescription() != null) coupon.setDescription(request.getDescription());
        if (request.getDiscountType() != null) coupon.setDiscountType(request.getDiscountType());
        if (request.getDiscountPercent() != null) coupon.setDiscountPercent(request.getDiscountPercent());
        if (request.getDiscountAmountMxc() != null) coupon.setDiscountAmountMxc(request.getDiscountAmountMxc());
        if (Boolean.TRUE.equals(request.getClearMaxDiscountAmount())) {
            coupon.setMaxDiscountAmountMxc(null);
        } else if (request.getMaxDiscountAmountMxc() != null) {
            coupon.setMaxDiscountAmountMxc(request.getMaxDiscountAmountMxc());
        }
        if (Boolean.TRUE.equals(request.getClearMinPurchaseAmount())) {
            coupon.setMinPurchaseAmountMxc(null);
        } else if (request.getMinPurchaseAmountMxc() != null) {
            coupon.setMinPurchaseAmountMxc(request.getMinPurchaseAmountMxc());
        }
        if (request.getAppliesToAllCourses() != null) {
            coupon.setAppliesToAllCourses(request.getAppliesToAllCourses());
        }
        if (Boolean.TRUE.equals(coupon.getAppliesToAllCourses())) {
            coupon.setCourses(new ArrayList<>());
        } else if (request.getCourseIds() != null) {
            coupon.setCourses(resolveOwnedCourses(mentorId, request.getCourseIds()));
        }
        if (Boolean.TRUE.equals(request.getClearUsageLimitTotal())) {
            coupon.setUsageLimitTotal(null);
        } else if (request.getUsageLimitTotal() != null) {
            coupon.setUsageLimitTotal(request.getUsageLimitTotal());
        }
        if (request.getUsageLimitPerUser() != null) coupon.setUsageLimitPerUser(request.getUsageLimitPerUser());
        if (Boolean.TRUE.equals(request.getClearStartsAt())) {
            coupon.setStartsAt(null);
        } else if (request.getStartsAt() != null) {
            coupon.setStartsAt(request.getStartsAt());
        }
        if (Boolean.TRUE.equals(request.getClearExpiresAt())) {
            coupon.setExpiresAt(null);
        } else if (request.getExpiresAt() != null) {
            coupon.setExpiresAt(request.getExpiresAt());
        }
        if (request.getActive() != null) coupon.setActive(request.getActive());

        validateDiscountFields(coupon);
        validateDateRange(coupon.getStartsAt(), coupon.getExpiresAt());
        if (!Boolean.TRUE.equals(coupon.getAppliesToAllCourses()) && coupon.getCourses().isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Select at least one course/document or apply to all");
        }

        return toResponse(coupon);
    }

    @Override
    @Transactional
    public void deleteCoupon(UUID mentorId, UUID couponId) {
        Coupon coupon = findOwnedCoupon(mentorId, couponId);
        coupon.setDeletedAt(LocalDateTime.now());
    }

    @Override
    public CouponResponse getCouponById(UUID mentorId, UUID couponId) {
        return toResponse(findOwnedCoupon(mentorId, couponId));
    }

    @Override
    public Page<CouponResponse> getCouponsByMentor(UUID mentorId, Pageable pageable) {
        mentorModeAccessService.requireApprovedMentorContentAccess(mentorId);
        return couponRepository.findByInstructorIdAndDeletedAtIsNull(mentorId, pageable).map(this::toResponse);
    }

    @Override
    public CouponValidationResponse previewCoupon(UUID buyerId, String code, UUID courseId) {
        Course course = courseRepository.findByIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        BigDecimal basePrice = normalizeMoney(effectivePrice(course));
        CouponApplication application = resolveApplication(code, courseId, buyerId, basePrice);
        return CouponValidationResponse.builder()
                .coupon(toResponse(application.coupon()))
                .basePriceMxc(basePrice)
                .discountAmountMxc(application.discountAmountMxc())
                .finalPriceMxc(application.finalPriceMxc())
                .build();
    }

    @Override
    public CouponApplication resolveApplication(String code, UUID courseId, UUID buyerId, BigDecimal basePrice) {
        if (code == null || code.isBlank()) {
            throw new AppException(ErrorCode.COUPON_NOT_FOUND);
        }
        Coupon coupon = couponRepository.findByCodeIgnoreCaseAndDeletedAtIsNull(normalizeCode(code))
                .orElseThrow(() -> new AppException(ErrorCode.COUPON_NOT_FOUND));

        if (!Boolean.TRUE.equals(coupon.getActive())) {
            throw new AppException(ErrorCode.COUPON_INACTIVE);
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartsAt() != null && now.isBefore(coupon.getStartsAt())) {
            throw new AppException(ErrorCode.COUPON_NOT_STARTED);
        }
        if (coupon.getExpiresAt() != null && now.isAfter(coupon.getExpiresAt())) {
            throw new AppException(ErrorCode.COUPON_EXPIRED);
        }
        boolean appliesToCourse = Boolean.TRUE.equals(coupon.getAppliesToAllCourses())
                || coupon.getCourses().stream().anyMatch(c -> c.getId().equals(courseId));
        if (!appliesToCourse) {
            throw new AppException(ErrorCode.COUPON_NOT_APPLICABLE_TO_COURSE);
        }
        if (coupon.getMinPurchaseAmountMxc() != null && basePrice.compareTo(coupon.getMinPurchaseAmountMxc()) < 0) {
            throw new AppException(ErrorCode.COUPON_MIN_PURCHASE_NOT_MET);
        }
        if (coupon.getUsageLimitTotal() != null
                && coupon.getTimesUsed() != null
                && coupon.getTimesUsed() >= coupon.getUsageLimitTotal()) {
            throw new AppException(ErrorCode.COUPON_USAGE_LIMIT_REACHED);
        }
        long usedByBuyer = couponRedemptionRepository.countByCouponIdAndUserId(coupon.getId(), buyerId);
        int perUserLimit = coupon.getUsageLimitPerUser() != null ? coupon.getUsageLimitPerUser() : 1;
        if (usedByBuyer >= perUserLimit) {
            throw new AppException(ErrorCode.COUPON_ALREADY_USED_BY_USER);
        }

        BigDecimal discount = computeDiscount(coupon, basePrice);
        BigDecimal finalPrice = basePrice.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        discount = basePrice.subtract(finalPrice).setScale(2, RoundingMode.HALF_UP);
        return new CouponApplication(coupon, discount, finalPrice);
    }

    @Override
    @Transactional
    public CouponRedemption recordRedemption(Coupon coupon, UUID buyerId, UUID courseId, UUID enrollmentId, BigDecimal discountAmountMxc) {
        User buyer = userRepository.findById(buyerId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Course course = courseRepository.findByIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        CourseEnrollment enrollment = courseEnrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new AppException(ErrorCode.ENROLLMENT_NOT_FOUND));

        CouponRedemption redemption = CouponRedemption.builder()
                .coupon(coupon)
                .user(buyer)
                .course(course)
                .enrollment(enrollment)
                .discountAmountMxc(normalizeMoney(discountAmountMxc))
                .build();
        coupon.setTimesUsed(coupon.getTimesUsed() == null ? 1 : coupon.getTimesUsed() + 1);
        return couponRedemptionRepository.save(redemption);
    }

    private BigDecimal computeDiscount(Coupon coupon, BigDecimal basePrice) {
        BigDecimal discount;
        if (coupon.getDiscountType() == CouponDiscountType.PERCENTAGE) {
            BigDecimal percent = coupon.getDiscountPercent() != null ? coupon.getDiscountPercent() : BigDecimal.ZERO;
            discount = basePrice.multiply(percent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmountMxc() != null) {
                discount = discount.min(coupon.getMaxDiscountAmountMxc());
            }
        } else {
            discount = coupon.getDiscountAmountMxc() != null ? coupon.getDiscountAmountMxc() : BigDecimal.ZERO;
        }
        return discount.max(BigDecimal.ZERO);
    }

    private void validateDiscountFields(Coupon coupon) {
        if (coupon.getDiscountType() == null) {
            throw new AppException(ErrorCode.COUPON_INVALID_DISCOUNT_VALUE, "Discount type is required");
        }
        if (coupon.getDiscountType() == CouponDiscountType.PERCENTAGE) {
            if (coupon.getDiscountPercent() == null
                    || coupon.getDiscountPercent().compareTo(BigDecimal.ONE) < 0
                    || coupon.getDiscountPercent().compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new AppException(ErrorCode.COUPON_INVALID_DISCOUNT_VALUE, "Discount percent must be between 1 and 100");
            }
        } else if (coupon.getDiscountType() == CouponDiscountType.FIXED) {
            if (coupon.getDiscountAmountMxc() == null || coupon.getDiscountAmountMxc().compareTo(BigDecimal.ZERO) <= 0) {
                throw new AppException(ErrorCode.COUPON_INVALID_DISCOUNT_VALUE, "Discount amount must be greater than 0");
            }
            validateFixedDiscountAgainstCoursePrices(coupon);
        }
    }

    private void validateFixedDiscountAgainstCoursePrices(Coupon coupon) {
        List<Course> targetCourses = Boolean.TRUE.equals(coupon.getAppliesToAllCourses())
                ? courseRepository.findAllByInstructorIdAndDeletedAtIsNull(coupon.getInstructor().getId())
                : coupon.getCourses();
        BigDecimal cheapestPrice = targetCourses.stream()
                .map(Course::getPriceMxc)
                .filter(java.util.Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(null);
        if (cheapestPrice != null && coupon.getDiscountAmountMxc().compareTo(cheapestPrice) > 0) {
            throw new AppException(ErrorCode.COUPON_INVALID_DISCOUNT_VALUE,
                    "Discount amount cannot be higher than the price of the course(s) it applies to (cheapest: "
                            + cheapestPrice + " MXC)");
        }
    }

    private void validateDateRange(LocalDateTime startsAt, LocalDateTime expiresAt) {
        if (startsAt != null && expiresAt != null && !startsAt.isBefore(expiresAt)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Start date must be before expiry date");
        }
    }

    private List<Course> resolveOwnedCourses(UUID mentorId, List<UUID> courseIds) {
        if (courseIds == null) {
            return new ArrayList<>();
        }
        LinkedHashSet<UUID> deduped = new LinkedHashSet<>();
        for (UUID id : courseIds) {
            if (id != null) deduped.add(id);
        }
        if (deduped.isEmpty()) {
            return new ArrayList<>();
        }
        List<Course> courses = courseRepository.findAllById(deduped);
        if (courses.size() != deduped.size()) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND, "One or more selected courses/documents were not found");
        }
        for (Course course : courses) {
            if (course.getInstructor() == null || !course.getInstructor().getId().equals(mentorId)) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "You can only add your own courses/documents to a coupon");
            }
        }
        return courses;
    }

    private Coupon findOwnedCoupon(UUID mentorId, UUID couponId) {
        Coupon coupon = couponRepository.findByIdAndDeletedAtIsNull(couponId)
                .orElseThrow(() -> new AppException(ErrorCode.COUPON_NOT_FOUND));
        if (!mentorModeAccessService.isCurrentUserAdmin()
                && !coupon.getInstructor().getId().equals(mentorId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You can only manage your own coupons");
        }
        mentorModeAccessService.requireApprovedMentorContentAccess(mentorId);
        return coupon;
    }

    private String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    private BigDecimal normalizeMoney(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isCourseDiscountActive(Course course) {
        LocalDateTime now = LocalDateTime.now();
        return course.getDiscountPriceMxc() != null
                && course.getDiscountStartAt() != null
                && course.getDiscountEndAt() != null
                && !now.isBefore(course.getDiscountStartAt())
                && now.isBefore(course.getDiscountEndAt());
    }

    private BigDecimal effectivePrice(Course course) {
        return isCourseDiscountActive(course) ? course.getDiscountPriceMxc() : course.getPriceMxc();
    }

    private CouponEffectiveStatus computeEffectiveStatus(Coupon coupon) {
        if (!Boolean.TRUE.equals(coupon.getActive())) {
            return CouponEffectiveStatus.DISABLED;
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartsAt() != null && now.isBefore(coupon.getStartsAt())) {
            return CouponEffectiveStatus.SCHEDULED;
        }
        if (coupon.getExpiresAt() != null && now.isAfter(coupon.getExpiresAt())) {
            return CouponEffectiveStatus.EXPIRED;
        }
        if (coupon.getUsageLimitTotal() != null
                && coupon.getTimesUsed() != null
                && coupon.getTimesUsed() >= coupon.getUsageLimitTotal()) {
            return CouponEffectiveStatus.LIMIT_REACHED;
        }
        return CouponEffectiveStatus.ACTIVE;
    }

    private CouponResponse toResponse(Coupon coupon) {
        List<CouponCourseSummaryResponse> courseSummaries = coupon.getCourses().stream()
                .map(course -> CouponCourseSummaryResponse.builder()
                        .id(course.getId())
                        .title(course.getTitle())
                        .thumbnailUrl(course.getThumbnailUrl())
                        .productType(course.getProductType())
                        .priceMxc(course.getPriceMxc())
                        .build())
                .toList();

        return CouponResponse.builder()
                .id(coupon.getId())
                .instructorId(coupon.getInstructor().getId())
                .code(coupon.getCode())
                .description(coupon.getDescription())
                .discountType(coupon.getDiscountType())
                .discountPercent(coupon.getDiscountPercent())
                .discountAmountMxc(coupon.getDiscountAmountMxc())
                .maxDiscountAmountMxc(coupon.getMaxDiscountAmountMxc())
                .minPurchaseAmountMxc(coupon.getMinPurchaseAmountMxc())
                .appliesToAllCourses(coupon.getAppliesToAllCourses())
                .courses(courseSummaries)
                .usageLimitTotal(coupon.getUsageLimitTotal())
                .usageLimitPerUser(coupon.getUsageLimitPerUser())
                .timesUsed(coupon.getTimesUsed())
                .startsAt(coupon.getStartsAt())
                .expiresAt(coupon.getExpiresAt())
                .active(coupon.getActive())
                .effectiveStatus(computeEffectiveStatus(coupon))
                .createdAt(coupon.getCreatedAt())
                .updatedAt(coupon.getUpdatedAt())
                .build();
    }
}
