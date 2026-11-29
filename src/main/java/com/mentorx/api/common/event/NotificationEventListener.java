package com.mentorx.api.common.event;

import com.mentorx.api.feature.notification.dto.request.NotificationCreateRequest;
import com.mentorx.api.feature.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Async listener that creates notifications after the originating
 * transaction has committed. Uses a dedicated executor so notification
 * failures do not block business request threads or roll back
 * completed transactions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;

    @Async("notificationTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliver(NotificationEvent event) {
        try {
            notificationService.sendNotification(new NotificationCreateRequest(
                    event.userId(),
                    event.notificationType(),
                    event.title(),
                    event.message(),
                    event.referenceId(),
                    event.referenceType(),
                    event.actionUrl(),
                    event.iconUrl(),
                    event.priorityLevel(),
                    event.data(),
                    event.category(),
                    event.groupId(),
                    event.senderUserId()
            ));
        } catch (Exception e) {
            log.error("Failed to deliver notification [type={}, userId={}]: {}",
                    event.notificationType(), event.userId(), e.getMessage(), e);
        }
    }
}
