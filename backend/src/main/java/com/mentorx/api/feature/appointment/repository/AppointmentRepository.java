package com.mentorx.api.feature.appointment.repository;

import com.mentorx.api.feature.appointment.entity.Appointment;
import com.mentorx.api.feature.appointment.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :appointmentId")
    Optional<Appointment> findByIdForUpdate(@Param("appointmentId") UUID appointmentId);

    Optional<Appointment> findByUserIdAndIdempotencyKeyHash(UUID userId, String idempotencyKeyHash);

    List<Appointment> findByUserIdOrderByStartTimeDesc(UUID userId);

    List<Appointment> findByMentorIdOrderByStartTimeDesc(UUID mentorId);

    @Query("SELECT COUNT(a) > 0 FROM Appointment a " +
            "WHERE a.mentor.id = :mentorId " +
            "AND a.status = :status " +
            "AND a.startTime < :endTime " +
            "AND a.endTime > :startTime")
    boolean existsByMentorIdAndStatusAndTimeOverlap(
            @Param("mentorId") UUID mentorId,
            @Param("status") AppointmentStatus status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    @Query("SELECT COUNT(a) > 0 FROM Appointment a " +
            "WHERE a.user.id = :userId " +
            "AND a.status = :status " +
            "AND a.startTime < :endTime " +
            "AND a.endTime > :startTime")
    boolean existsByUserIdAndStatusAndTimeOverlap(
            @Param("userId") UUID userId,
            @Param("status") AppointmentStatus status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    @Query("SELECT a FROM Appointment a " +
            "WHERE a.mentor.id = :mentorId " +
            "AND a.status = 'SCHEDULED' " +
            "AND a.startTime < :rangeEnd " +
            "AND a.endTime > :rangeStart " +
            "ORDER BY a.startTime ASC")
    List<Appointment> findScheduledByMentorIdInRange(
            @Param("mentorId") UUID mentorId,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd
    );
}
