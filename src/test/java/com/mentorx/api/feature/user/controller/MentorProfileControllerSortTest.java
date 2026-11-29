package com.mentorx.api.feature.user.controller;

import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.feature.user.service.MentorProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MentorProfileControllerSortTest {

    @Mock
    private MentorProfileService mentorProfileService;

    @Mock
    private MentorModeAccessService mentorModeAccessService;

    @InjectMocks
    private MentorProfileController controller;

    @Test
    void searchUsesDatabaseColumnForNativeQuerySort() {
        when(mentorProfileService.getMentorsWithFilters(
                isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenReturn(Page.empty());

        controller.searchMentors(null, null, null, null, null, 0, 20, "averageRating", "desc");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(mentorProfileService).getMentorsWithFilters(
                isNull(), isNull(), isNull(), isNull(), isNull(), pageable.capture()
        );
        Sort.Order order = pageable.getValue().getSort().getOrderFor("average_rating");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void publicListFallsBackToAllowedSortForUnknownInput() {
        when(mentorProfileService.getAllApprovedMentors(any(Pageable.class))).thenReturn(Page.empty());

        controller.getAllApprovedMentors(0, 20, "unknownField", "invalidDirection");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(mentorProfileService).getAllApprovedMentors(pageable.capture());
        Sort.Order order = pageable.getValue().getSort().getOrderFor("averageRating");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.DESC);
    }
}
