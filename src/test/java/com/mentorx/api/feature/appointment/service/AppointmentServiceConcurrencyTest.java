package com.mentorx.api.feature.appointment.service;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.PackageType;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.util.IdempotencyKeyUtil;
import com.mentorx.api.feature.appointment.dto.request.AppointmentCreateRequest;
import com.mentorx.api.feature.appointment.entity.Appointment;
import com.mentorx.api.feature.appointment.enums.AppointmentStatus;
import com.mentorx.api.feature.appointment.mapper.AppointmentMapper;
import com.mentorx.api.feature.appointment.repository.AppointmentRepository;
import com.mentorx.api.feature.mentor.entity.MentorAvailability;
import com.mentorx.api.feature.mentor.entity.MentorPackage;
import com.mentorx.api.feature.mentor.repository.MentorAvailabilityRepository;
import com.mentorx.api.feature.mentor.repository.MentorBlockedDateRepository;
import com.mentorx.api.feature.mentor.repository.MentorPackageRepository;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppointmentServiceConcurrencyTest {

    private static final UUID LEARNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID MENTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PROFILE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PACKAGE_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private AppointmentRepository appointmentRepository;
    private UserRepository userRepository;
    private MentorPackageRepository mentorPackageRepository;
    private MentorAvailabilityRepository mentorAvailabilityRepository;
    private MentorBlockedDateRepository mentorBlockedDateRepository;
    private WalletService walletService;
    private AppointmentService service;
    private AppointmentCreateRequest request;

    @BeforeEach
    void setUp() {
        appointmentRepository = mock(AppointmentRepository.class);
        userRepository = mock(UserRepository.class);
        mentorPackageRepository = mock(MentorPackageRepository.class);
        mentorAvailabilityRepository = mock(MentorAvailabilityRepository.class);
        mentorBlockedDateRepository = mock(MentorBlockedDateRepository.class);
        walletService = mock(WalletService.class);
        MentorProfileRepository mentorProfileRepository = mock(MentorProfileRepository.class);

        service = new AppointmentService(
                appointmentRepository,
                userRepository,
                mock(AppointmentMapper.class),
                mentorProfileRepository,
                mentorPackageRepository,
                mentorAvailabilityRepository,
                mentorBlockedDateRepository,
                walletService,
                mock(MentorModeAccessService.class)
        );

        User learner = user(LEARNER_ID, MentorStatus.NONE);
        User mentor = user(MENTOR_ID, MentorStatus.APPROVED);
        MentorProfile mentorProfile = MentorProfile.builder().user(mentor).build();
        mentorProfile.setId(PROFILE_ID);

        MentorPackage mentorPackage = new MentorPackage();
        mentorPackage.setId(PACKAGE_ID);
        mentorPackage.setMentorProfileId(PROFILE_ID);
        mentorPackage.setTitle("Architecture review");
        mentorPackage.setPackageType(PackageType.SINGLE_SESSION);
        mentorPackage.setDurationHours(1);
        mentorPackage.setPriceMxc(new BigDecimal("50.00"));
        mentorPackage.setIsActive(true);

        LocalDateTime startTime = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
        request = new AppointmentCreateRequest();
        request.setMentorPackageId(PACKAGE_ID);
        request.setStartTime(startTime);

        MentorAvailability availability = new MentorAvailability();
        availability.setMentorProfileId(PROFILE_ID);
        availability.setDayOfWeek(startTime.getDayOfWeek().getValue());
        availability.setStartTime(LocalTime.of(9, 0));
        availability.setEndTime(LocalTime.of(17, 0));
        availability.setIsActive(true);

        when(userRepository.findById(LEARNER_ID)).thenReturn(Optional.of(learner));
        when(userRepository.findByIdForUpdate(LEARNER_ID)).thenReturn(Optional.of(learner));
        when(userRepository.findByIdForUpdate(MENTOR_ID)).thenReturn(Optional.of(mentor));
        when(mentorPackageRepository.findById(PACKAGE_ID)).thenReturn(Optional.of(mentorPackage));
        when(mentorProfileRepository.findById(PROFILE_ID)).thenReturn(Optional.of(mentorProfile));
        when(mentorBlockedDateRepository.existsByMentorProfileIdAndBlockedDate(any(), any())).thenReturn(false);
        when(mentorAvailabilityRepository.findByMentorProfileIdAndIsActiveTrueOrderByDayOfWeekAscStartTimeAsc(PROFILE_ID))
                .thenReturn(List.of(availability));
    }

    @Test
    void locksBothParticipantsInStableOrderBeforeCheckingOverlap() {
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> {
            Appointment appointment = invocation.getArgument(0);
            if (appointment.getId() == null) {
                appointment.setId(UUID.randomUUID());
            }
            return appointment;
        });
        when(walletService.lockAppointmentEscrow(any(), any(), any())).thenReturn(UUID.randomUUID());

        service.bookAppointment(LEARNER_ID, request);

        InOrder order = inOrder(userRepository, appointmentRepository);
        order.verify(userRepository).findByIdForUpdate(MENTOR_ID);
        order.verify(userRepository).findByIdForUpdate(LEARNER_ID);
        order.verify(appointmentRepository).existsByMentorIdAndStatusAndTimeOverlap(
                MENTOR_ID,
                AppointmentStatus.SCHEDULED,
                request.getStartTime(),
                request.getStartTime().plusHours(1)
        );
    }

    @Test
    void overlappingAppointmentDoesNotChargeOrPersist() {
        when(appointmentRepository.existsByMentorIdAndStatusAndTimeOverlap(
                MENTOR_ID,
                AppointmentStatus.SCHEDULED,
                request.getStartTime(),
                request.getStartTime().plusHours(1)
        )).thenReturn(true);

        assertThrows(AppException.class, () -> service.bookAppointment(LEARNER_ID, request));

        verify(appointmentRepository, never()).save(any());
        verify(walletService, never()).lockAppointmentEscrow(any(), any(), any());
    }

    @Test
    void repeatedIdempotencyKeyReturnsExistingAppointmentWithoutChargingAgain() {
        String idempotencyKey = "booking-request-123";
        String keyHash = IdempotencyKeyUtil.hashKeyOrNull(idempotencyKey);
        String requestHash = IdempotencyKeyUtil.requestHash(
                request.getMentorPackageId(),
                request.getStartTime(),
                null
        );
        Appointment existing = appointment(AppointmentStatus.SCHEDULED);
        existing.setId(UUID.randomUUID());
        existing.setIdempotencyKeyHash(keyHash);
        existing.setIdempotencyRequestHash(requestHash);
        when(appointmentRepository.findByUserIdAndIdempotencyKeyHash(LEARNER_ID, keyHash))
                .thenReturn(Optional.of(existing));

        service.bookAppointment(LEARNER_ID, request, idempotencyKey);

        verify(walletService, never()).lockAppointmentEscrow(any(), any(), any());
        verify(appointmentRepository, never()).save(any());
        verify(userRepository, never()).findById(any());
    }

    @Test
    void reusedIdempotencyKeyWithDifferentPayloadIsRejected() {
        String idempotencyKey = "booking-request-456";
        String keyHash = IdempotencyKeyUtil.hashKeyOrNull(idempotencyKey);
        Appointment existing = appointment(AppointmentStatus.SCHEDULED);
        existing.setIdempotencyKeyHash(keyHash);
        existing.setIdempotencyRequestHash("different-request-hash");
        when(appointmentRepository.findByUserIdAndIdempotencyKeyHash(LEARNER_ID, keyHash))
                .thenReturn(Optional.of(existing));

        AppException exception = assertThrows(
                AppException.class,
                () -> service.bookAppointment(LEARNER_ID, request, idempotencyKey)
        );

        assertThat(exception.getErrorCode()).isEqualTo(com.mentorx.api.common.exception.ErrorCode.BAD_REQUEST);
        verify(walletService, never()).lockAppointmentEscrow(any(), any(), any());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void cancellationLocksAppointmentBeforeCheckingFinancialState() {
        UUID appointmentId = UUID.randomUUID();
        Appointment appointment = appointment(AppointmentStatus.SCHEDULED);
        appointment.setId(appointmentId);
        appointment.setStartTime(LocalDateTime.now().plusDays(1));
        when(appointmentRepository.findByIdForUpdate(appointmentId)).thenReturn(Optional.of(appointment));
        when(walletService.refundAppointmentEscrow(any(), any(), any())).thenReturn(UUID.randomUUID());
        when(appointmentRepository.save(appointment)).thenReturn(appointment);

        service.cancelAppointment(appointmentId, LEARNER_ID, "Schedule changed");

        verify(appointmentRepository).findByIdForUpdate(appointmentId);
        verify(walletService).refundAppointmentEscrow(appointmentId, LEARNER_ID, appointment.getPriceMxc());
    }

    @Test
    void completionLocksAppointmentBeforeCheckingFinancialState() {
        UUID appointmentId = UUID.randomUUID();
        Appointment appointment = appointment(AppointmentStatus.SCHEDULED);
        appointment.setId(appointmentId);
        appointment.setEndTime(LocalDateTime.now().minusMinutes(1));
        when(appointmentRepository.findByIdForUpdate(appointmentId)).thenReturn(Optional.of(appointment));
        when(walletService.releaseAppointmentEscrow(any(), any(), any())).thenReturn(UUID.randomUUID());
        when(appointmentRepository.save(appointment)).thenReturn(appointment);

        service.completeAppointment(appointmentId, MENTOR_ID);

        verify(appointmentRepository).findByIdForUpdate(appointmentId);
        verify(walletService).releaseAppointmentEscrow(appointmentId, MENTOR_ID, appointment.getPriceMxc());
    }

    private Appointment appointment(AppointmentStatus status) {
        return Appointment.builder()
                .user(user(LEARNER_ID, MentorStatus.NONE))
                .mentor(user(MENTOR_ID, MentorStatus.APPROVED))
                .priceMxc(new BigDecimal("50.00"))
                .status(status)
                .build();
    }

    private User user(UUID id, MentorStatus mentorStatus) {
        User user = new User();
        user.setId(id);
        user.setMentorStatus(mentorStatus);
        return user;
    }
}
