package com.mentorx.api.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {
    @Test
    void rejectsArbitrarySixDigitCodesAndAcceptsGeneratedTotp() {
        TotpService service = new TotpService();
        String secret = service.generateSecret();
        long counter = System.currentTimeMillis() / 1000L / 30L;
        String valid = ReflectionTestUtils.invokeMethod(service, "generateCode", secret, counter);

        assertThat(service.verify(secret, valid)).isTrue();
        assertThat(service.verify(secret, "abcdef")).isFalse();
        assertThat(service.verify(null, "123456")).isFalse();
    }
}
