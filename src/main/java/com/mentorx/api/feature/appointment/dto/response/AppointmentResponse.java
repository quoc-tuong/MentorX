package com.mentorx.api.feature.appointment.dto.response;

import com.mentorx.api.common.enums.PackageType;
import com.mentorx.api.feature.appointment.enums.AppointmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentResponse {
    private String id;
    private String mentorId;
    private String mentorName;
    private String userId;
    private String userName;
    private String mentorPackageId;
    private String packageTitle;
    private PackageType packageType;
    private Integer durationHours;
    private BigDecimal priceMxc;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private AppointmentStatus status;
    private String meetingUrl;
    private String notes;
    private String paymentTransactionGroupId;
    private String releaseTransactionGroupId;
    private String refundTransactionGroupId;
    private LocalDateTime paidAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private String cancellationReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
