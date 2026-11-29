package com.mentorx.api.feature.coupon.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.util.SecurityUtils;
import com.mentorx.api.feature.coupon.dto.request.CouponCreateRequest;
import com.mentorx.api.feature.coupon.dto.request.CouponUpdateRequest;
import com.mentorx.api.feature.coupon.dto.request.CouponValidateRequest;
import com.mentorx.api.feature.coupon.dto.response.CouponResponse;
import com.mentorx.api.feature.coupon.dto.response.CouponValidationResponse;
import com.mentorx.api.feature.coupon.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @PostMapping
    @PreAuthorize("hasAnyRole('MENTOR', 'INSTRUCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<CouponResponse>> create(@Valid @RequestBody CouponCreateRequest request) {
        UUID mentorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(couponService.createCoupon(mentorId, request)));
    }

    @PutMapping("/{couponId}")
    @PreAuthorize("hasAnyRole('MENTOR', 'INSTRUCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<CouponResponse>> update(@PathVariable UUID couponId,
                                                               @Valid @RequestBody CouponUpdateRequest request) {
        UUID mentorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.success(couponService.updateCoupon(mentorId, couponId, request)));
    }

    @DeleteMapping("/{couponId}")
    @PreAuthorize("hasAnyRole('MENTOR', 'INSTRUCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID couponId) {
        UUID mentorId = SecurityUtils.getCurrentUserId();
        couponService.deleteCoupon(mentorId, couponId);
        return ResponseEntity.ok(ApiResponse.success("Coupon deleted", null));
    }

    @GetMapping("/{couponId}")
    @PreAuthorize("hasAnyRole('MENTOR', 'INSTRUCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<CouponResponse>> getById(@PathVariable UUID couponId) {
        UUID mentorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.success(couponService.getCouponById(mentorId, couponId)));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('MENTOR', 'INSTRUCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Page<CouponResponse>>> getMine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        UUID mentorId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.success(couponService.getCouponsByMentor(mentorId, PageRequest.of(page, size))));
    }

    @PostMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CouponValidationResponse>> validate(@Valid @RequestBody CouponValidateRequest request) {
        UUID buyerId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.success(couponService.previewCoupon(buyerId, request.getCode(), request.getCourseId())));
    }
}
