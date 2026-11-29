package com.mentorx.api.common.event;

import com.mentorx.api.common.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class EmailDeliveryEventListener {

    private final EmailService emailService;

    @Async("mailTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliver(EmailDeliveryEvent event) {
        switch (event.type()) {
            case VERIFICATION -> emailService.sendVerificationEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue(),
                    event.secondaryValue()
            );
            case PASSWORD_RESET -> emailService.sendPasswordResetEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue()
            );
            case MENTOR_APPROVAL -> emailService.sendMentorApprovalEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue()
            );
            case MENTOR_MORE_INFO -> emailService.sendMentorMoreInfoRequestEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue(),
                    event.secondaryValue()
            );
            case MENTOR_SUSPENSION -> emailService.sendMentorSuspensionEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue(),
                    event.secondaryValue()
            );
            case MENTOR_REINSTATED -> emailService.sendMentorReinstatedEmail(
                    event.recipient(),
                    event.recipientName(),
                    event.primaryValue()
            );
        }
    }
}
