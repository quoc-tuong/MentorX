package com.mentorx.api.common.service;

public interface EmailService {

    void sendVerificationEmail(String to, String displayName, String token, String baseUrl);

    void sendPasswordResetEmail(String to, String recipientName, String resetUrl);

    void sendMentorApprovalEmail(String to, String recipientName, String mentorDashboardUrl);

    void sendMentorMoreInfoRequestEmail(String to, String recipientName, String reason, String updateUrl);

    void sendMentorSuspensionEmail(String to, String recipientName, String reason, String appealUrl);

    void sendMentorReinstatedEmail(String to, String recipientName, String dashboardUrl);
}
