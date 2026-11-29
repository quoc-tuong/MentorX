package com.mentorx.api.feature.appointment.service;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.PackageType;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.util.IdempotencyKeyUtil;
import com.mentorx.api.feature.appointment.dto.request.AppointmentCreateRequest;
import com.mentorx.api.feature.appointment.dto.response.AppointmentResponse;
import com.mentorx.api.feature.appointment.dto.response.AppointmentSlotResponse;
import com.mentorx.api.feature.appointment.entity.Appointment;
import com.mentorx.api.feature.appointment.enums.AppointmentStatus;
import com.mentorx.api.feature.appointment.mapper.AppointmentMapper;
import com.mentorx.api.feature.appointment.repository.AppointmentRepository;
import com.mentorx.api.feature.mentor.entity.MentorAvailability;
import com.mentorx.api.feature.mentor.entity.MentorBlockedDate;
import com.mentorx.api.feature.mentor.entity.MentorPackage;
import com.mentorx.api.feature.mentor.repository.MentorAvailabilityRepository;
import com.mentorx.api.feature.mentor.repository.MentorBlockedDateRepository;
import com.mentorx.api.feature.mentor.repository.MentorPackageRepository;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final int DEFAULT_BOOKABLE_DAYS = 14;
    private static final int MAX_BOOKABLE_DAYS = 21;

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final AppointmentMapper appointmentMapper;
    private final MentorProfileRepository mentorProfileRepository;
    private final MentorPackageRepository mentorPackageRepository;
    private final MentorAvailabilityRepository mentorAvailabilityRepository;
    private final MentorBlockedDateRepository mentorBlockedDateRepository;
    private final WalletService walletService;
    private final MentorModeAccessService mentorModeAccessService;

    @Transactional
    public AppointmentResponse bookAppointment(UUID userId, AppointmentCreateRequest request) {
        return bookAppointment(userId, request, null);
    }

    @Transactional
    public AppointmentResponse bookAppointment(
            UUID userId,
            AppointmentCreateRequest request,
            String idempotencyKey
    ) {
        String keyHash = IdempotencyKeyUtil.hashKeyOrNull(idempotencyKey);
        LocalDateTime startTime = normalizeDateTime(request.getStartTime());
        String requestHash = IdempotencyKeyUtil.requestHash(
                request.getMentorPackageId(),
                startTime,
                trimToNull(request.getNotes())
        );
        Appointment replay = findIdempotentReplay(userId, keyHash, requestHash);
        if (replay != null) {
            return appointmentMapper.toResponse(replay);
        }

        User learner = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        MentorPackage mentorPackage = mentorPackageRepository.findById(request.getMentorPackageId())
                .orElseThrow(() -> new AppException(ErrorCode.PACKAGE_NOT_FOUND));

        MentorProfile mentorProfile = mentorProfileRepository.findById(mentorPackage.getMentorProfileId())
                .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));

        User mentor = mentorProfile.getUser();
        LocalDateTime endTime = startTime.plusHours(mentorPackage.getDurationHours());

        lockBookingParticipants(learner.getId(), mentor.getId());
        replay = findIdempotentReplay(userId, keyHash, requestHash);
        if (replay != null) {
            return appointmentMapper.toResponse(replay);
        }
        validateBookableAppointment(learner, mentor, mentorProfile, mentorPackage, startTime, endTime);

        Appointment appointment = Appointment.builder()
                .user(learner)
                .mentor(mentor)
                .mentorPackageId(mentorPackage.getId())
                .packageTitle(mentorPackage.getTitle())
                .packageType(mentorPackage.getPackageType())
                .durationHours(mentorPackage.getDurationHours())
                .priceMxc(mentorPackage.getPriceMxc())
                .startTime(startTime)
                .endTime(endTime)
                .status(AppointmentStatus.SCHEDULED)
                .notes(trimToNull(request.getNotes()))
                .idempotencyKeyHash(keyHash)
                .idempotencyRequestHash(keyHash == null ? null : requestHash)
                .build();

        appointment = appointmentRepository.save(appointment);

        UUID paymentGroupId = walletService.lockAppointmentEscrow(
                learner.getId(),
                appointment.getId(),
                mentorPackage.getPriceMxc()
        );

        appointment.setPaymentTransactionGroupId(paymentGroupId);
        appointment.setPaidAt(LocalDateTime.now());
        appointment = appointmentRepository.save(appointment);

        return appointmentMapper.toResponse(appointment);
    }

    private Appointment findIdempotentReplay(UUID userId, String keyHash, String requestHash) {
        if (keyHash == null) {
            return null;
        }
        return appointmentRepository.findByUserIdAndIdempotencyKeyHash(userId, keyHash)
                .map(existing -> {
                    if (!requestHash.equals(existing.getIdempotencyRequestHash())) {
                        throw new AppException(
                                ErrorCode.BAD_REQUEST,
                                "This Idempotency-Key was already used with a different booking request."
                        );
                    }
                    return existing;
                })
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getMyAppointments(UUID userId) {
        return appointmentRepository.findByUserIdOrderByStartTimeDesc(userId)
                .stream()
                .map(appointmentMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getMyMentorAppointments(UUID mentorId) {
        return appointmentRepository.findByMentorIdOrderByStartTimeDesc(mentorId)
                .stream()
                .map(appointmentMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AppointmentSlotResponse> getBookableSlots(UUID mentorUserId, UUID mentorPackageId, Integer days) {
        MentorProfile mentorProfile = mentorProfileRepository.findByUserId(mentorUserId)
                .orElseThrow(() -> new AppException(ErrorCode.MENTOR_PROFILE_NOT_FOUND));

        MentorPackage mentorPackage = mentorPackageRepository.findById(mentorPackageId)
                .orElseThrow(() -> new AppException(ErrorCode.PACKAGE_NOT_FOUND));

        if (!mentorProfile.getId().equals(mentorPackage.getMentorProfileId())) {
            throw new AppException(ErrorCode.PACKAGE_NOT_FOUND);
        }

        validatePackageBookable(mentorProfile.getUser(), mentorPackage);

        int rangeDays = sanitizeRangeDays(days);
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(rangeDays - 1L);
        LocalDateTime now = LocalDateTime.now();

        List<MentorAvailability> weeklyAvailability = mentorAvailabilityRepository
                .findByMentorProfileIdAndIsActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorProfile.getId());
        Set<LocalDate> blockedDates = mentorBlockedDateRepository
                .findByMentorProfileIdAndBlockedDateBetweenOrderByBlockedDateAsc(mentorProfile.getId(), today, endDate)
                .stream()
                .map(MentorBlockedDate::getBlockedDate)
                .collect(Collectors.toSet());
        List<Appointment> scheduledAppointments = appointmentRepository.findScheduledByMentorIdInRange(
                mentorUserId,
                today.atStartOfDay(),
                endDate.plusDays(1L).atStartOfDay()
        );

        List<AppointmentSlotResponse> slots = new ArrayList<>();
        for (int offset = 0; offset < rangeDays; offset += 1) {
            LocalDate date = today.plusDays(offset);
            if (blockedDates.contains(date)) {
                continue;
            }

            int dayOfWeek = date.getDayOfWeek().getValue();
            weeklyAvailability.stream()
                    .filter(slot -> slot.getDayOfWeek() == dayOfWeek)
                    .forEach(slot -> slots.addAll(buildSlotsForDate(
                            date,
                            slot,
                            mentorPackage.getDurationHours(),
                            now,
                            scheduledAppointments
                    )));
        }

        return slots.stream()
                .sorted(Comparator.comparing(AppointmentSlotResponse::getStartTime))
                .toList();
    }

    @Transactional
    public AppointmentResponse cancelAppointment(UUID id, UUID currentUserId, String cancellationReason) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.APPOINTMENT_NOT_FOUND));

        if (!appointment.getUser().getId().equals(currentUserId) && !appointment.getMentor().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You are not allowed to cancel this appointment.");
        }

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new AppException(ErrorCode.APPOINTMENT_CANNOT_CANCEL);
        }

        if (!LocalDateTime.now().isBefore(appointment.getStartTime())) {
            throw new AppException(ErrorCode.APPOINTMENT_CANNOT_CANCEL, "Appointments can only be cancelled before they start.");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledAt(LocalDateTime.now());
        appointment.setCancellationReason(trimToNull(cancellationReason));

        BigDecimal amount = appointment.getPriceMxc();
        if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0 && appointment.getRefundTransactionGroupId() == null) {
            UUID refundGroupId = walletService.refundAppointmentEscrow(
                    appointment.getId(),
                    appointment.getUser().getId(),
                    amount
            );
            appointment.setRefundTransactionGroupId(refundGroupId);
        }

        appointment = appointmentRepository.save(appointment);
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional
    public AppointmentResponse updateMeetingUrl(UUID id, UUID mentorId, String meetingUrl) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.APPOINTMENT_NOT_FOUND));

        if (!appointment.getMentor().getId().equals(mentorId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You are not allowed to update this appointment.");
        }

        appointment.setMeetingUrl(trimToNull(meetingUrl));
        appointment = appointmentRepository.save(appointment);
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional
    public AppointmentResponse completeAppointment(UUID id, UUID mentorId) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AppException(ErrorCode.APPOINTMENT_NOT_FOUND));

        if (!appointment.getMentor().getId().equals(mentorId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "You are not allowed to complete this appointment.");
        }

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new AppException(ErrorCode.APPOINTMENT_CANNOT_COMPLETE);
        }

        if (LocalDateTime.now().isBefore(appointment.getEndTime())) {
            throw new AppException(ErrorCode.APPOINTMENT_CANNOT_COMPLETE, "Appointments can only be completed after the scheduled end time.");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointment.setCompletedAt(LocalDateTime.now());

        BigDecimal amount = appointment.getPriceMxc();
        if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0 && appointment.getReleaseTransactionGroupId() == null) {
            UUID releaseGroupId = walletService.releaseAppointmentEscrow(
                    appointment.getId(),
                    appointment.getMentor().getId(),
                    amount
            );
            appointment.setReleaseTransactionGroupId(releaseGroupId);
        }

        appointment = appointmentRepository.save(appointment);
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getUserAppointments(UUID targetUserId) {
        mentorModeAccessService.requireSelfOrAdmin(targetUserId);
        return getMyAppointments(targetUserId);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getMentorAppointments(UUID targetMentorId) {
        mentorModeAccessService.requireSelfOrAdmin(targetMentorId);
        return getMyMentorAppointments(targetMentorId);
    }

    private void validateBookableAppointment(
            User learner,
            User mentor,
            MentorProfile mentorProfile,
            MentorPackage mentorPackage,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        if (learner.getId().equals(mentor.getId())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "You cannot book a session with yourself.");
        }

        validatePackageBookable(mentor, mentorPackage);

        if (!startTime.toLocalDate().equals(endTime.toLocalDate())) {
            throw new AppException(ErrorCode.APPOINTMENT_NOT_BOOKABLE, "Session duration must fit within a single day.");
        }

        if (!isWithinRecurringAvailability(mentorProfile.getId(), startTime, endTime)) {
            throw new AppException(ErrorCode.APPOINTMENT_SLOT_UNAVAILABLE);
        }

        if (appointmentRepository.existsByMentorIdAndStatusAndTimeOverlap(
                mentor.getId(),
                AppointmentStatus.SCHEDULED,
                startTime,
                endTime
        )) {
            throw new AppException(ErrorCode.APPOINTMENT_SLOT_UNAVAILABLE);
        }

        if (appointmentRepository.existsByUserIdAndStatusAndTimeOverlap(
                learner.getId(),
                AppointmentStatus.SCHEDULED,
                startTime,
                endTime
        )) {
            throw new AppException(ErrorCode.APPOINTMENT_SLOT_UNAVAILABLE, "You already have another session in this time range.");
        }
    }

    private void lockBookingParticipants(UUID learnerId, UUID mentorId) {
        List.of(learnerId, mentorId).stream()
                .distinct()
                .sorted()
                .forEach(participantId -> userRepository.findByIdForUpdate(participantId)
                        .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND)));
    }

    private void validatePackageBookable(User mentor, MentorPackage mentorPackage) {
        if (mentor.getMentorStatus() != MentorStatus.APPROVED) {
            throw new AppException(ErrorCode.MENTOR_NOT_APPROVED);
        }
        if (!Boolean.TRUE.equals(mentorPackage.getIsActive())) {
            throw new AppException(ErrorCode.APPOINTMENT_NOT_BOOKABLE, "This mentor package is currently inactive.");
        }
        if (mentorPackage.getPackageType() != PackageType.SINGLE_SESSION) {
            throw new AppException(ErrorCode.APPOINTMENT_NOT_BOOKABLE, "Only single-session packages support direct booking.");
        }
        if (mentorPackage.getDurationHours() == null || mentorPackage.getDurationHours() <= 0) {
            throw new AppException(ErrorCode.APPOINTMENT_NOT_BOOKABLE, "This mentor package has an invalid duration.");
        }
        if (mentorPackage.getPriceMxc() == null || mentorPackage.getPriceMxc().compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException(ErrorCode.APPOINTMENT_NOT_BOOKABLE, "This mentor package has an invalid price.");
        }
    }

    private boolean isWithinRecurringAvailability(UUID mentorProfileId, LocalDateTime startTime, LocalDateTime endTime) {
        if (mentorBlockedDateRepository.existsByMentorProfileIdAndBlockedDate(mentorProfileId, startTime.toLocalDate())) {
            return false;
        }

        int dayOfWeek = startTime.getDayOfWeek().getValue();
        LocalTime start = startTime.toLocalTime();
        LocalTime end = endTime.toLocalTime();

        return mentorAvailabilityRepository.findByMentorProfileIdAndIsActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorProfileId)
                .stream()
                .filter(slot -> slot.getDayOfWeek() == dayOfWeek)
                .anyMatch(slot -> !start.isBefore(slot.getStartTime()) && !end.isAfter(slot.getEndTime()));
    }

    private List<AppointmentSlotResponse> buildSlotsForDate(
            LocalDate date,
            MentorAvailability availability,
            int durationHours,
            LocalDateTime now,
            List<Appointment> scheduledAppointments
    ) {
        List<AppointmentSlotResponse> slots = new ArrayList<>();
        LocalDateTime windowStart = date.atTime(availability.getStartTime());
        LocalDateTime windowEnd = date.atTime(availability.getEndTime());
        LocalDateTime candidateStart = windowStart;

        while (!candidateStart.plusHours(durationHours).isAfter(windowEnd)) {
            LocalDateTime slotStart = candidateStart;
            LocalDateTime slotEnd = candidateStart.plusHours(durationHours);
            boolean inFuture = slotStart.isAfter(now);
            boolean hasConflict = scheduledAppointments.stream()
                    .anyMatch(appointment -> appointment.getStartTime().isBefore(slotEnd)
                            && appointment.getEndTime().isAfter(slotStart));

            if (inFuture && !hasConflict) {
                slots.add(AppointmentSlotResponse.builder()
                        .startTime(slotStart)
                        .endTime(slotEnd)
                        .build());
            }

            candidateStart = candidateStart.plusHours(durationHours);
        }

        return slots;
    }

    private LocalDateTime normalizeDateTime(LocalDateTime value) {
        return value.withSecond(0).withNano(0);
    }

    private int sanitizeRangeDays(Integer days) {
        if (days == null) {
            return DEFAULT_BOOKABLE_DAYS;
        }
        return Math.max(1, Math.min(days, MAX_BOOKABLE_DAYS));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
