package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.enums.CourseProductType;
import com.mentorx.api.common.enums.CourseStatus;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.course.dto.response.CourseEnrollmentResponse;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.entity.CourseEnrollment;
import com.mentorx.api.feature.course.mapper.CourseMapper;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.course.repository.LessonProgressRepository;
import com.mentorx.api.feature.course.service.CertificateService;
import com.mentorx.api.feature.system.service.PlatformSettingService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseEnrollmentServiceImplFreeDocumentTest {

    @Mock
    private CourseEnrollmentRepository enrollmentRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private LessonProgressRepository progressRepository;

    @Mock
    private CourseMapper mapper;

    @Mock
    private CertificateService certificateService;

    @Mock
    private WalletService walletService;

    @Mock
    private PlatformSettingService platformSettingService;

    @Mock
    private MentorModeAccessService mentorModeAccessService;

    @InjectMocks
    private CourseEnrollmentServiceImpl service;

    @Test
    void enrollCurrentUserDoesNotChargeWalletForFreeDocument() {
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID instructorId = UUID.randomUUID();
        User instructor = User.builder()
                .email("mentor@example.com")
                .fullName("Mentor")
                .build();
        instructor.setId(instructorId);
        User student = User.builder()
                .email("learner@example.com")
                .fullName("Learner")
                .build();
        student.setId(studentId);
        Course course = Course.builder()
                .instructor(instructor)
                .title("Free mentor document")
                .slug("free-mentor-document")
                .status(CourseStatus.PUBLISHED)
                .productType(CourseProductType.DOCUMENT)
                .priceMxc(BigDecimal.ZERO)
                .build();
        course.setId(courseId);

        when(enrollmentRepository.findByCourseIdAndStudentId(courseId, studentId)).thenReturn(Optional.empty());
        when(courseRepository.findByIdAndDeletedAtIsNull(courseId)).thenReturn(Optional.of(course));
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(enrollmentRepository.save(any(CourseEnrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any(CourseEnrollment.class))).thenReturn(CourseEnrollmentResponse.builder()
                .courseId(courseId)
                .studentId(studentId)
                .amountPaidMxc(BigDecimal.ZERO.setScale(2))
                .build());

        CourseEnrollmentResponse response = service.enrollCurrentUser(courseId, studentId, null);

        assertThat(response.getAmountPaidMxc()).isEqualByComparingTo(BigDecimal.ZERO);
        ArgumentCaptor<CourseEnrollment> enrollmentCaptor = ArgumentCaptor.forClass(CourseEnrollment.class);
        verify(enrollmentRepository).save(enrollmentCaptor.capture());
        assertThat(enrollmentCaptor.getValue().getAmountPaidMxc()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(walletService, never()).getUserAvailableBalance(any());
        verify(walletService, never()).processCoursePurchase(any(), any(), any(), any(), any());
    }
}
