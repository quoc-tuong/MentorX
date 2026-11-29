package com.mentorx.api.common.event;

import com.mentorx.api.feature.notification.enums.NotificationType;

import java.util.Map;
import java.util.UUID;

/**
 * Event published after a business transaction commits to trigger
 * asynchronous notification delivery. Notification creation failure
 * must never roll back the originating business transaction.
 */
public record NotificationEvent(
        UUID userId,
        NotificationType notificationType,
        String title,
        String message,
        UUID referenceId,
        String referenceType,
        String actionUrl,
        String iconUrl,
        Integer priorityLevel,
        Map<String, Object> data,
        String category,
        String groupId,
        UUID senderUserId
) {
}
