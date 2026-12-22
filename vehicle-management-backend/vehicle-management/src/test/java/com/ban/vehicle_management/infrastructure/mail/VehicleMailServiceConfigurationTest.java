package com.ban.vehicle_management.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableAsync;

@ExtendWith(MockitoExtension.class)
class VehicleMailServiceConfigurationTest {

    @Mock private JavaMailSender mailSender;
    @Mock private MailTemplateRenderer templateRenderer;

    @Test
    void enabledMailSelectsOnlySmtpService() {
        assertSelectedService(SmtpVehicleMailService.class, "app.mail.enabled=true");
    }

    @Test
    void disabledMailSelectsOnlyNoOpService() {
        assertSelectedService(NoOpVehicleMailService.class, "app.mail.enabled=false");
    }

    @Test
    void missingMailPropertySelectsOnlyNoOpService() {
        assertSelectedService(NoOpVehicleMailService.class);
    }

    private void assertSelectedService(Class<? extends VehicleMailService> expected, String... properties) {
        new ApplicationContextRunner()
                .withUserConfiguration(MailConfiguration.class)
                .withBean(JavaMailSender.class, () -> mailSender)
                .withBean(MailTemplateRenderer.class, () -> templateRenderer)
                .withPropertyValues(properties)
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(VehicleMailService.class);
                    VehicleMailService service = context.getBean(VehicleMailService.class);
                    assertThat(AopUtils.isAopProxy(service)).isTrue();
                    assertThat(AopUtils.getTargetClass(service)).isEqualTo(expected);
                    verifyNoInteractions(mailSender, templateRenderer);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAsync
    @EnableConfigurationProperties(VehicleMailProperties.class)
    @Import({NoOpVehicleMailService.class, SmtpVehicleMailService.class})
    static class MailConfiguration { }
}
