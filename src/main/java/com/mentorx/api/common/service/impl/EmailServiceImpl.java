package com.mentorx.api.common.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.mentorx.api.common.service.EmailService;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final MeterRegistry meterRegistry;

    @Value("${APP_MAIL_FROM:}")
    private String appMailFrom;

    @Value("${SMTP_USERNAME:}")
    private String smtpUsername;

    @Value("${MAIL_USERNAME:}")
    private String legacyMailUsername;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Override
    public void sendVerificationEmail(String to, String displayName, String token, String baseUrl) {
        String subject = "Verify your email for MentorX";
        String verificationLink = baseUrl + "/verify-email?token=" + token;

        String html = buildVerificationTemplate(displayName, verificationLink);
        String plainText = buildVerificationText(displayName, verificationLink);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("verification", "success");
            log.info("Verification email delivered");
        } catch (Exception e) {
            record("verification", "failure");
            log.error("Verification email delivery failed", e);
        }
    }

    @Override
    public void sendPasswordResetEmail(String to, String recipientName, String resetUrl) {
        String subject = "Reset your MentorX password";
        String html = buildPasswordResetTemplate(recipientName, resetUrl);
        String plainText = buildPasswordResetText(recipientName, resetUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("password_reset", "success");
            log.info("Password reset email delivered");
        } catch (Exception e) {
            record("password_reset", "failure");
            log.error("Password reset email delivery failed", e);
        }
    }

    private String buildPasswordResetText(String recipientName, String resetUrl) {
        String displayName = StringUtils.hasText(recipientName) ? recipientName.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "We received a request to reset your MentorX password.\n\n"
                + "Use the secure link below to create a new password:\n"
                + resetUrl + "\n\n"
                + "This link expires in 1 hour. If you did not request this change, you can ignore this email.\n\n"
                + "MentorX Team";
    }

    private String buildPasswordResetTemplate(String recipientName, String resetUrl) {
        String safeName = escapeHtml(StringUtils.hasText(recipientName) ? recipientName.trim() : "there");
        String escapedResetUrl = escapeHtml(resetUrl);

        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Reset your password</title>
                </head>
                <body style="margin:0;padding:0;background:#f4f7fb;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f7fb;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:620px;background:#ffffff;border:1px solid #e2e8f0;border-radius:24px;overflow:hidden;box-shadow:0 18px 50px rgba(15,23,42,0.08);">
                          <tr>
                            <td style="padding:24px 32px;background:linear-gradient(135deg,#0f172a 0%%,#312e81 58%%,#4f46e5 100%%);">
                              <div style="display:inline-flex;align-items:center;gap:12px;">
                                <div style="width:44px;height:44px;border-radius:14px;background:rgba(255,255,255,0.14);text-align:center;line-height:44px;font-size:22px;font-weight:700;color:#ffffff;">M</div>
                                <div>
                                  <img src="https://mentorx.io.vn/logo.png" alt="MentorX Logo" style="height:32px;display:block;" />
                                  <div style="font-size:12px;color:rgba(255,255,255,0.78);">Account security</div>
                                </div>
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:36px 32px 12px 32px;">
                              <div style="display:inline-block;padding:6px 10px;border-radius:999px;background:#eef2ff;color:#4338ca;font-size:12px;font-weight:700;letter-spacing:0.03em;text-transform:uppercase;">Password reset</div>
                              <h1 style="margin:18px 0 12px;font-size:30px;line-height:1.15;letter-spacing:-0.03em;color:#0f172a;">Create a new password for your account</h1>
                              <p style="margin:0;font-size:16px;line-height:1.7;color:#475569;">
                                Hi <strong>%s</strong>, we received a request to reset your MentorX password. Use the secure button below to continue.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:24px 32px 8px 32px;">
                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:20px;">
                                <tr>
                                  <td style="padding:24px;">
                                    <div style="font-size:13px;font-weight:700;text-transform:uppercase;letter-spacing:0.04em;color:#6366f1;margin-bottom:10px;">Secure access</div>
                                    <p style="margin:0 0 20px;font-size:15px;line-height:1.7;color:#475569;">
                                      This reset link expires in <strong style="color:#0f172a;">1 hour</strong>. Resetting your password will sign out previous sessions.
                                    </p>
                                    <a href="%s" style="display:inline-block;padding:14px 22px;border-radius:14px;background:#111827;color:#ffffff;text-decoration:none;font-size:15px;font-weight:700;">
                                      Create a new password
                                    </a>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:20px 32px 10px 32px;">
                              <p style="margin:0 0 8px;font-size:13px;color:#64748b;">If the button does not work, copy this link into your browser:</p>
                              <p style="margin:0;word-break:break-all;font-size:13px;line-height:1.6;color:#312e81;">%s</p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:20px 32px 34px 32px;">
                              <p style="margin:0;font-size:13px;line-height:1.7;color:#64748b;">
                                If you did not request a password reset, you can ignore this email. Your password will remain unchanged.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, escapedResetUrl, escapedResetUrl);
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String buildVerificationText(String name, String link) {
        String displayName = StringUtils.hasText(name) ? name.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "Welcome to MentorX. Please verify your email address to activate your account.\n\n"
                + "Verify your email:\n"
                + link + "\n\n"
                + "This link expires in 24 hours. If you did not create a MentorX account, you can ignore this email.\n\n"
                + "MentorX Team";
    }

    private String buildVerificationTemplate(String name, String link) {
        String safeName = escapeHtml(StringUtils.hasText(name) ? name.trim() : "there");
        String safeLink = escapeHtml(link);

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <meta http-equiv="X-UA-Compatible" content="IE=edge">
                  <title>Verify your MentorX email</title>
                </head>
                <body style="margin:0;padding:0;background:#eef3f7;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#172033;">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">
                    Confirm your email address to activate your MentorX account.
                  </div>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#eef3f7;padding:40px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;width:100%%;">
                          <tr>
                            <td style="padding:0 0 18px 0;text-align:left;">
                              <img src="https://mentorx.io.vn/logo.png" alt="MentorX Logo" style="height:32px;display:block;" />
                            </td>
                          </tr>
                          <tr>
                            <td style="background:#ffffff;border:1px solid #dce5ec;border-radius:22px;overflow:hidden;box-shadow:0 18px 42px rgba(18,57,76,0.10);">
                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                                <tr>
                                  <td style="background:#12394c;padding:30px 34px;">
                                    <p style="margin:0 0 10px 0;font-size:12px;font-weight:700;letter-spacing:0.12em;text-transform:uppercase;color:#9fc4d8;">Account verification</p>
                                    <h1 style="margin:0;font-size:28px;line-height:1.2;font-weight:800;letter-spacing:-0.03em;color:#ffffff;">Activate your MentorX account</h1>
                                  </td>
                                </tr>
                                <tr>
                                  <td style="padding:34px 34px 10px 34px;">
                                    <p style="margin:0 0 14px 0;font-size:18px;line-height:1.5;font-weight:700;color:#172033;">Hi %s,</p>
                                    <p style="margin:0;font-size:15px;line-height:1.7;color:#536174;">
                                      Welcome to MentorX. Confirm this email address so your account can move from setup to active.
                                    </p>
                                  </td>
                                </tr>
                                <tr>
                                  <td align="center" style="padding:24px 34px 28px 34px;">
                                    <a href="%s" style="display:inline-block;background:#12394c;color:#ffffff;text-decoration:none;border-radius:12px;padding:15px 28px;font-size:15px;font-weight:800;letter-spacing:-0.01em;">
                                      Verify email address
                                    </a>
                                  </td>
                                </tr>
                                <tr>
                                  <td style="padding:0 34px 26px 34px;">
                                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f7fafc;border:1px solid #dce5ec;border-radius:16px;">
                                      <tr>
                                        <td style="padding:18px 20px;">
                                          <p style="margin:0 0 8px 0;font-size:13px;font-weight:700;color:#172033;">Button not working?</p>
                                          <p style="margin:0 0 10px 0;font-size:13px;line-height:1.6;color:#69778b;">Copy and paste this verification link into your browser:</p>
                                          <a href="%s" style="font-size:13px;line-height:1.6;color:#2557a7;text-decoration:underline;word-break:break-all;">%s</a>
                                        </td>
                                      </tr>
                                    </table>
                                  </td>
                                </tr>
                                <tr>
                                  <td style="padding:0 34px 34px 34px;">
                                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border-top:1px solid #e5edf3;">
                                      <tr>
                                        <td style="padding-top:18px;">
                                          <p style="margin:0;font-size:13px;line-height:1.7;color:#7a8797;">
                                            This link expires in 24 hours. If you did not create a MentorX account, you can safely ignore this email.
                                          </p>
                                        </td>
                                      </tr>
                                    </table>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:20px 12px 0 12px;">
                              <p style="margin:0;font-size:12px;line-height:1.6;color:#8a98aa;">Sent by MentorX. Please do not share this verification link.</p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, safeLink, safeLink, safeLink);
    }

    @Override
    public void sendMentorApprovalEmail(String to, String recipientName, String mentorDashboardUrl) {
        String subject = "Congratulations! You are now a Mentor on MentorX";
        String html = buildMentorApprovalTemplate(recipientName, mentorDashboardUrl);
        String plainText = buildMentorApprovalText(recipientName, mentorDashboardUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("mentor_approval", "success");
            log.info("Mentor approval email delivered");
        } catch (Exception e) {
            record("mentor_approval", "failure");
            log.error("Mentor approval email delivery failed", e);
        }
    }

    private String buildMentorApprovalText(String recipientName, String mentorDashboardUrl) {
        String displayName = StringUtils.hasText(recipientName) ? recipientName.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "Congratulations! Your mentor application has been approved.\n\n"
                + "You can now access your mentor dashboard here:\n"
                + mentorDashboardUrl + "\n\n"
                + "Welcome to the MentorX community!\n\n"
                + "MentorX Team";
    }

    private String buildMentorApprovalTemplate(String recipientName, String mentorDashboardUrl) {
        String safeName = escapeHtml(StringUtils.hasText(recipientName) ? recipientName.trim() : "there");
        String safeDashboardUrl = escapeHtml(mentorDashboardUrl);

        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Mentor Application Approved</title>
                </head>
                <body style="margin:0;padding:0;background:#f4f7fb;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f7fb;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:620px;background:#ffffff;border:1px solid #e2e8f0;border-radius:24px;overflow:hidden;box-shadow:0 18px 50px rgba(15,23,42,0.08);">
                          <tr>
                            <td style="padding:24px 32px;background:linear-gradient(135deg,#0f172a 0%%,#10b981 58%%,#059669 100%%);">
                              <div style="display:inline-flex;align-items:center;gap:12px;">
                                <div style="width:44px;height:44px;border-radius:14px;background:rgba(255,255,255,0.14);text-align:center;line-height:44px;font-size:22px;font-weight:700;color:#ffffff;">M</div>
                                <div>
                                  <img src="https://mentorx.io.vn/logo.png" alt="MentorX Logo" style="height:32px;display:block;" />
                                  <div style="font-size:12px;color:rgba(255,255,255,0.78);">Application Approved</div>
                                </div>
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:36px 32px 12px 32px;">
                              <h1 style="margin:18px 0 12px;font-size:30px;line-height:1.15;letter-spacing:-0.03em;color:#0f172a;">Welcome to MentorX!</h1>
                              <p style="margin:0;font-size:16px;line-height:1.7;color:#475569;">
                                Hi <strong>%s</strong>, congratulations! Your mentor application has been approved. You are now an official mentor on MentorX.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:24px 32px 8px 32px;">
                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:20px;">
                                <tr>
                                  <td style="padding:24px;">
                                    <div style="font-size:13px;font-weight:700;text-transform:uppercase;letter-spacing:0.04em;color:#10b981;margin-bottom:10px;">Get Started</div>
                                    <p style="margin:0 0 20px;font-size:15px;line-height:1.7;color:#475569;">
                                      Head over to your mentor dashboard to set up your availability, update your profile, and start accepting mentees.
                                    </p>
                                    <a href="%s" style="display:inline-block;padding:14px 22px;border-radius:14px;background:#111827;color:#ffffff;text-decoration:none;font-size:15px;font-weight:700;">
                                      Go to Dashboard
                                    </a>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, safeDashboardUrl);
    }

    @Override
    public void sendMentorMoreInfoRequestEmail(String to, String recipientName, String reason, String updateUrl) {
        String subject = "Action Required: Update your MentorX Application";
        String html = buildMentorMoreInfoTemplate(recipientName, reason, updateUrl);
        String plainText = buildMentorMoreInfoText(recipientName, reason, updateUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("mentor_more_info", "success");
            log.info("Mentor information-request email delivered");
        } catch (Exception e) {
            record("mentor_more_info", "failure");
            log.error("Mentor information-request email delivery failed", e);
        }
    }

    private void record(String type, String outcome) {
        meterRegistry.counter(
                "mentorx.background.tasks",
                "task", "email",
                "type", type,
                "outcome", outcome
        ).increment();
    }

    String resolveFromAddress() throws AddressException {
        String candidate = firstNonBlank(
                appMailFrom,
                smtpUsername,
                legacyMailUsername,
                mailUsername
        );
        if (!StringUtils.hasText(candidate)) {
            throw new AddressException("Configure APP_MAIL_FROM, SMTP_USERNAME, MAIL_USERNAME, or spring.mail.username before sending email");
        }
        InternetAddress[] parsed = InternetAddress.parse(candidate, true);
        if (parsed.length != 1 || !StringUtils.hasText(parsed[0].getAddress())) {
            throw new AddressException("Invalid mail from address");
        }
        parsed[0].validate();
        return parsed[0].getAddress();
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (StringUtils.hasText(candidate)) {
                return candidate.trim();
            }
        }
        return "";
    }

    private String buildMentorMoreInfoText(String recipientName, String reason, String updateUrl) {
        String displayName = StringUtils.hasText(recipientName) ? recipientName.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "Our moderation team has reviewed your mentor application and needs a little more information before we can approve it.\n\n"
                + "Moderator note:\n" + reason + "\n\n"
                + "Please update your profile here:\n"
                + updateUrl + "\n\n"
                + "MentorX Team";
    }

    private String buildMentorMoreInfoTemplate(String recipientName, String reason, String updateUrl) {
        String safeName = escapeHtml(StringUtils.hasText(recipientName) ? recipientName.trim() : "there");
        String safeReason = escapeHtml(reason != null ? reason : "Please review and update your application details.");
        String safeUpdateUrl = escapeHtml(updateUrl);

        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Application Update Required</title>
                </head>
                <body style="margin:0;padding:0;background:#f4f7fb;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f7fb;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:620px;background:#ffffff;border:1px solid #e2e8f0;border-radius:24px;overflow:hidden;box-shadow:0 18px 50px rgba(15,23,42,0.08);">
                          <tr>
                            <td style="padding:24px 32px;background:linear-gradient(135deg,#0f172a 0%%,#f59e0b 58%%,#d97706 100%%);">
                              <div style="display:inline-flex;align-items:center;gap:12px;">
                                <div style="width:44px;height:44px;border-radius:14px;background:rgba(255,255,255,0.14);text-align:center;line-height:44px;font-size:22px;font-weight:700;color:#ffffff;">M</div>
                                <div>
                                  <img src="https://mentorx.io.vn/logo.png" alt="MentorX Logo" style="height:32px;display:block;" />
                                  <div style="font-size:12px;color:rgba(255,255,255,0.78);">Application Update Required</div>
                                </div>
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:36px 32px 12px 32px;">
                              <h1 style="margin:18px 0 12px;font-size:30px;line-height:1.15;letter-spacing:-0.03em;color:#0f172a;">Action required on your application</h1>
                              <p style="margin:0;font-size:16px;line-height:1.7;color:#475569;">
                                Hi <strong>%s</strong>, our moderation team needs a little more information before we can approve your mentor application.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:24px 32px 8px 32px;">
                              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#fffbeb;border:1px solid #fde68a;border-radius:12px;">
                                <tr>
                                  <td style="padding:16px;">
                                    <div style="font-size:13px;font-weight:700;color:#d97706;margin-bottom:8px;">Moderator Note</div>
                                    <p style="margin:0;font-size:14px;line-height:1.6;color:#92400e;">
                                      %s
                                    </p>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 32px 24px 32px;">
                              <a href="%s" style="display:inline-block;padding:14px 22px;border-radius:14px;background:#111827;color:#ffffff;text-decoration:none;font-size:15px;font-weight:700;">
                                Update your application
                              </a>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:20px 32px 32px 32px;">
                              <p style="margin:0;font-size:13px;line-height:1.7;color:#64748b;">
                                If you have any questions, reply directly to this email to contact MentorX support.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, safeReason, safeUpdateUrl);
    }

    @Override
    public void sendMentorSuspensionEmail(String to, String recipientName, String reason, String appealUrl) {
        String subject = "MentorX: Notice of Mentor Privilege Suspension";
        String html = buildMentorSuspensionTemplate(recipientName, reason, appealUrl);
        String plainText = buildMentorSuspensionText(recipientName, reason, appealUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("mentor_suspension", "success");
            log.info("Mentor suspension email delivered");
        } catch (Exception e) {
            record("mentor_suspension", "failure");
            log.error("Mentor suspension email delivery failed", e);
        }
    }

    private String buildMentorSuspensionText(String recipientName, String reason, String appealUrl) {
        String displayName = StringUtils.hasText(recipientName) ? recipientName.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "We are writing to inform you that your Mentor privileges on MentorX have been suspended.\n\n"
                + "Reason provided by moderation: " + reason + "\n\n"
                + "If you believe this is an error, you can submit an appeal here:\n"
                + appealUrl + "\n\n"
                + "MentorX Team";
    }

    private String buildMentorSuspensionTemplate(String recipientName, String reason, String appealUrl) {
        String safeName = escapeHtml(StringUtils.hasText(recipientName) ? recipientName.trim() : "there");
        String safeReason = escapeHtml(reason);
        String safeAppealUrl = escapeHtml(appealUrl);

        return """
                <!DOCTYPE html>
                <html>
                <body style="margin:0;padding:0;background:#eef3f7;font-family:-apple-system,BlinkMacSystemFont,sans-serif;color:#172033;">
                  <table role="presentation" width="100%%" style="padding:40px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" style="max-width:560px;background:#ffffff;border-radius:22px;overflow:hidden;">
                          <tr>
                            <td style="background:#ef4444;padding:30px 34px;">
                              <h1 style="margin:0;font-size:24px;color:#ffffff;">Notice of Mentor Suspension</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:34px 34px 10px 34px;">
                              <p style="margin:0 0 14px 0;font-size:18px;font-weight:700;">Hi %s,</p>
                              <p style="margin:0 0 14px 0;font-size:15px;line-height:1.7;">
                                We are writing to inform you that your Mentor privileges on MentorX have been temporarily suspended due to a violation of our policies.
                              </p>
                              <div style="background:#fef2f2;border-left:4px solid #ef4444;padding:16px;margin:20px 0;">
                                <p style="margin:0;font-size:14px;color:#991b1b;">
                                  <strong>Reason:</strong> %s
                                </p>
                              </div>
                              <p style="margin:0;font-size:15px;line-height:1.7;">
                                You can appeal this decision by providing more context to our moderation team.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:24px 34px 28px 34px;">
                              <a href="%s" style="display:inline-block;background:#ef4444;color:#ffffff;text-decoration:none;border-radius:12px;padding:15px 28px;font-size:15px;font-weight:700;">
                                Submit Appeal
                              </a>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, safeReason, safeAppealUrl);
    }

    @Override
    public void sendMentorReinstatedEmail(String to, String recipientName, String dashboardUrl) {
        String subject = "MentorX: Mentor Privileges Reinstated";
        String html = buildMentorReinstatedTemplate(recipientName, dashboardUrl);
        String plainText = buildMentorReinstatedText(recipientName, dashboardUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(resolveFromAddress());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(message);
            record("mentor_reinstated", "success");
            log.info("Mentor reinstated email delivered");
        } catch (Exception e) {
            record("mentor_reinstated", "failure");
            log.error("Mentor reinstated email delivery failed", e);
        }
    }

    private String buildMentorReinstatedText(String recipientName, String dashboardUrl) {
        String displayName = StringUtils.hasText(recipientName) ? recipientName.trim() : "there";
        return "Hi " + displayName + ",\n\n"
                + "Good news! Your appeal was successful and your Mentor privileges on MentorX have been fully reinstated.\n\n"
                + "Access your dashboard here:\n"
                + dashboardUrl + "\n\n"
                + "MentorX Team";
    }

    private String buildMentorReinstatedTemplate(String recipientName, String dashboardUrl) {
        String safeName = escapeHtml(StringUtils.hasText(recipientName) ? recipientName.trim() : "there");
        String safeDashboardUrl = escapeHtml(dashboardUrl);

        return """
                <!DOCTYPE html>
                <html>
                <body style="margin:0;padding:0;background:#eef3f7;font-family:-apple-system,BlinkMacSystemFont,sans-serif;color:#172033;">
                  <table role="presentation" width="100%%" style="padding:40px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" style="max-width:560px;background:#ffffff;border-radius:22px;overflow:hidden;">
                          <tr>
                            <td style="background:#10b981;padding:30px 34px;">
                              <h1 style="margin:0;font-size:24px;color:#ffffff;">Privileges Reinstated</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:34px 34px 10px 34px;">
                              <p style="margin:0 0 14px 0;font-size:18px;font-weight:700;">Hi %s,</p>
                              <p style="margin:0 0 14px 0;font-size:15px;line-height:1.7;">
                                Good news! Your appeal was successful and your Mentor privileges on MentorX have been fully reinstated.
                              </p>
                              <p style="margin:0;font-size:15px;line-height:1.7;">
                                You can now access all mentor features and your profile is active again.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:24px 34px 28px 34px;">
                              <a href="%s" style="display:inline-block;background:#10b981;color:#ffffff;text-decoration:none;border-radius:12px;padding:15px 28px;font-size:15px;font-weight:700;">
                                Go to Dashboard
                              </a>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, safeDashboardUrl);
    }
}
