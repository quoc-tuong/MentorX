package com.mentorx.api.feature.appointment.entity;

import com.mentorx.api.common.enums.PackageType;
import com.mentorx.api.common.entity.BaseEntity;
import com.mentorx.api.feature.appointment.enums.AppointmentStatus;
import com.mentorx.api.feature.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "appointments", uniqueConstraints = {
        @UniqueConstraint(
                name = "ux_appointments_user_idempotency",
                columnNames = {"user_id", "idempotency_key_hash"}
        )
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id", nullable = false)
    private User mentor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "mentor_package_id")
    private UUID mentorPackageId;

    @Column(name = "package_title", length = 200)
    private String packageTitle;

    @Enumerated(EnumType.STRING)
    @Column(name = "package_type", length = 50)
    private PackageType packageType;

    @Column(name = "duration_hours")
    private Integer durationHours;

    @Column(name = "price_mxc", precision = 10, scale = 2)
    private BigDecimal priceMxc;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(length = 255)
    private String meetingUrl;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "payment_transaction_group_id")
    private UUID paymentTransactionGroupId;

    @Column(name = "release_transaction_group_id")
    private UUID releaseTransactionGroupId;

    @Column(name = "refund_transaction_group_id")
    private UUID refundTransactionGroupId;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "idempotency_key_hash", length = 64)
    private String idempotencyKeyHash;

    @Column(name = "idempotency_request_hash", length = 64)
    private String idempotencyRequestHash;
}
