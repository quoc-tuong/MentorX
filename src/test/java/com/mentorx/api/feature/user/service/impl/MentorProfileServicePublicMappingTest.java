package com.mentorx.api.feature.user.service.impl;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.service.EmailService;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.matching.repository.UserSaveRepository;
import com.mentorx.api.feature.notification.service.NotificationService;
import com.mentorx.api.feature.user.dto.response.MentorProfileResponse;
import com.mentorx.api.feature.user.entity.MentorProfile;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.mapper.UserMapper;
import com.mentorx.api.feature.user.repository.MentorProfileRepository;
import com.mentorx.api.feature.user.repository.RoleRepository;
import com.mentorx.api.feature.user.repository.UserBankAccountRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.user.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MentorProfileServicePublicMappingTest {

    @Mock private MentorProfileRepository mentorProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserMapper userMapper;
    @Mock private UserSaveRepository userSaveRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private UserBankAccountRepository userBankAccountRepository;
    @Mock private MentorModeAccessService mentorModeAccessService;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;
    @Mock private Environment environment;

    @InjectMocks
    private MentorProfileServiceImpl service;

    @Test
    void publicListDoesNotLoadRolesOrPayoutAccount() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .email("mentor@example.com")
                .fullName("Public Mentor")
                .displayName("Mentor")
                .mentorStatus(MentorStatus.APPROVED)
                .isMentor(true)
                .build();
        user.setId(userId);

        MentorProfile profile = MentorProfile.builder()
                .user(user)
                .headline("Spring mentor")
                .averageRating(new BigDecimal("4.90"))
                .totalReviews(10)
                .build();
        profile.setId(UUID.randomUUID());

        Pageable pageable = PageRequest.of(0, 20);
        when(mentorProfileRepository.findApproved(pageable))
                .thenReturn(new PageImpl<>(List.of(profile), pageable, 1));

        Page<MentorProfileResponse> result = service.getAllApprovedMentors(pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().user().fullName()).isEqualTo("Public Mentor");
        assertThat(result.getContent().getFirst().user().email()).isNull();
        assertThat(result.getContent().getFirst().payoutBankName()).isNull();
        verifyNoInteractions(userMapper, userBankAccountRepository, userRoleRepository);
    }
}
