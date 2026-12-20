package com.ban.vehicle_management.application.accesscontrol.subscription.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@Getter
@Setter
@ConfigurationProperties(prefix = "app.subscription")
public class SubscriptionTimeProperties {

    @NotNull
    private Duration paymentTimeout = Duration.ofHours(48);

    @NotNull
    private Duration spaceSelectionTimeout = Duration.ofHours(24);
    @NotNull
    private Duration registrationHoldTimeout = Duration.ofMinutes(5);
    @AssertTrue(message = "app.subscription.registration-hold-timeout must be greater than zero")
    public boolean isRegistrationHoldTimeoutValid() {
        return registrationHoldTimeout != null && !registrationHoldTimeout.isZero() && !registrationHoldTimeout.isNegative();
    }

    @AssertTrue(message = "app.subscription.payment-timeout must be greater than zero")
    public boolean isPaymentTimeoutValid() {
        return paymentTimeout != null && !paymentTimeout.isZero() && !paymentTimeout.isNegative();
    }

    @AssertTrue(message = "app.subscription.space-selection-timeout must be greater than zero")
    public boolean isSpaceSelectionTimeoutValid() {
        return spaceSelectionTimeout != null
                && !spaceSelectionTimeout.isZero()
                && !spaceSelectionTimeout.isNegative();
    }
}
