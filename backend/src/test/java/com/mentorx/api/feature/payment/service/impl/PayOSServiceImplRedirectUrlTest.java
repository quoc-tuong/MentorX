package com.mentorx.api.feature.payment.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mentorx.api.feature.payment.config.PayOSProperties;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.wallet.repository.DepositOrderRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PayOSServiceImplRedirectUrlTest {

    private PayOSServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PayOSServiceImpl(
                new PayOSProperties(null, null, null, null, null, null, null, null),
                mock(DepositOrderRepository.class),
                mock(UserRepository.class),
                mock(WalletService.class),
                mock(RestTemplate.class),
                new ObjectMapper()
        );
        ReflectionTestUtils.setField(service, "frontendBaseUrl", "https://mentorx.io.vn");
    }

    @Test
    void keepsRedirectUrlOnCanonicalOrigin() {
        String result = service.resolveTrustedRedirectUrl(
                "https://mentorx.io.vn/payment/payos-return?source=wallet",
                "https://mentorx.io.vn/payment/payos-return"
        );

        assertThat(result).isEqualTo("https://mentorx.io.vn/payment/payos-return?source=wallet");
    }

    @Test
    void rejectsVercelPreviewRedirectUrl() {
        String result = service.resolveTrustedRedirectUrl(
                "https://mentorx-git-feature-user.vercel.app/payment/payos-return",
                "https://mentorx.io.vn/payment/payos-return"
        );

        assertThat(result).isEqualTo("https://mentorx.io.vn/payment/payos-return");
    }

    @Test
    void fallsBackToFrontendBaseUrlWhenPayosUrlIsNotConfigured() {
        String result = service.resolveTrustedRedirectUrl(null, null);

        assertThat(result).isEqualTo("https://mentorx.io.vn/payment/payos-return");
    }
}
