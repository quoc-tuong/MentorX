package com.mentorx.api.common.service.impl;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.mail.internet.AddressException;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class EmailServiceImplTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailServiceImpl service = new EmailServiceImpl(mailSender, new SimpleMeterRegistry());

    @Test
    void prefersAppMailFromWhenConfigured() throws Exception {
        ReflectionTestUtils.setField(service, "appMailFrom", " support@mentorx.test ");
        ReflectionTestUtils.setField(service, "mailUsername", "smtp-user@mentorx.test");

        assertThat(service.resolveFromAddress()).isEqualTo("support@mentorx.test");
    }

    @Test
    void fallsBackToSmtpUsernameWhenAppMailFromIsBlank() throws Exception {
        ReflectionTestUtils.setField(service, "appMailFrom", "  ");
        ReflectionTestUtils.setField(service, "smtpUsername", "smtp-user@mentorx.test");
        ReflectionTestUtils.setField(service, "mailUsername", " ");

        assertThat(service.resolveFromAddress()).isEqualTo("smtp-user@mentorx.test");
    }

    @Test
    void rejectsBlankOrInvalidConfiguredFromAddress() {
        ReflectionTestUtils.setField(service, "appMailFrom", "invalid-address");
        ReflectionTestUtils.setField(service, "mailUsername", " ");

        assertThatThrownBy(service::resolveFromAddress)
                .isInstanceOf(AddressException.class);
    }

    @Test
    void verificationTemplateEscapesDisplayNameAndLink() {
        String html = ReflectionTestUtils.invokeMethod(
                service,
                "buildVerificationTemplate",
                "<Thanh>",
                "http://mentorx.test/verify-email?token=abc&next=<script>"
        );

        assertThat(html)
                .contains("Hi &lt;Thanh&gt;,")
                .contains("token=abc&amp;next=&lt;script&gt;")
                .doesNotContain("Hi <Thanh>,")
                .doesNotContain("next=<script>");
    }

    @Test
    void verificationTextIncludesFallbackLink() {
        String text = ReflectionTestUtils.invokeMethod(
                service,
                "buildVerificationText",
                " Thanh ",
                "http://mentorx.test/verify-email?token=abc"
        );

        assertThat(text)
                .contains("Hi Thanh,")
                .contains("http://mentorx.test/verify-email?token=abc")
                .contains("This link expires in 24 hours.");
    }
}
