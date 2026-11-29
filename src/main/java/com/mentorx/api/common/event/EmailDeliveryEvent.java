package com.mentorx.api.common.event;

public record EmailDeliveryEvent(
        Type type,
        String recipient,
        String recipientName,
        String primaryValue,
        String secondaryValue
) {
    public enum Type {
        VERIFICATION,
        PASSWORD_RESET,
        MENTOR_APPROVAL,
        MENTOR_MORE_INFO,
        MENTOR_SUSPENSION,
        MENTOR_REINSTATED
    }

    public static EmailDeliveryEvent verification(
            String recipient,
            String recipientName,
            String token,
            String baseUrl
    ) {
        return new EmailDeliveryEvent(Type.VERIFICATION, recipient, recipientName, token, baseUrl);
    }

    public static EmailDeliveryEvent passwordReset(String recipient, String recipientName, String resetUrl) {
        return new EmailDeliveryEvent(Type.PASSWORD_RESET, recipient, recipientName, resetUrl, null);
    }

    public static EmailDeliveryEvent mentorApproval(String recipient, String recipientName, String dashboardUrl) {
        return new EmailDeliveryEvent(Type.MENTOR_APPROVAL, recipient, recipientName, dashboardUrl, null);
    }

    public static EmailDeliveryEvent mentorMoreInfo(
            String recipient,
            String recipientName,
            String reason,
            String updateUrl
    ) {
        return new EmailDeliveryEvent(Type.MENTOR_MORE_INFO, recipient, recipientName, reason, updateUrl);
    }

    public static EmailDeliveryEvent mentorSuspension(
            String recipient,
            String recipientName,
            String reason,
            String appealUrl
    ) {
        return new EmailDeliveryEvent(Type.MENTOR_SUSPENSION, recipient, recipientName, reason, appealUrl);
    }

    public static EmailDeliveryEvent mentorReinstated(
            String recipient,
            String recipientName,
            String dashboardUrl
    ) {
        return new EmailDeliveryEvent(Type.MENTOR_REINSTATED, recipient, recipientName, dashboardUrl, null);
    }
}
