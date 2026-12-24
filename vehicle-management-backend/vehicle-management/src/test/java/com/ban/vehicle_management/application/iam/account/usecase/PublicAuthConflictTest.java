package com.ban.vehicle_management.application.iam.account.usecase;

import com.ban.vehicle_management.application.iam.account.model.command.RegisterAccountCommand;
import com.ban.vehicle_management.application.iam.account.port.out.AccountRegistrationPortOut;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.iam.account.port.out.VerificationEmailRateLimitPortOut;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.domain.iam.account.policy.PublicAuthPolicy;
import com.ban.vehicle_management.domain.iam.account.policy.VerificationEmailResendPolicy;
import com.ban.vehicle_management.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicAuthConflictTest {
    @Mock private AccountRegistrationPortOut accounts;
    @Mock private IdentityProviderAdminPortOut identityProvider;
    @Mock private VerificationEmailRateLimitPortOut rateLimit;
    @Mock private VerificationEmailResendPolicy resendPolicy;
    @Mock private PublicAuthPolicy policy;
    @Mock private NotificationPortIn notifications;
    @InjectMocks private PublicAuthUseCaseImpl useCase;

    private final RegisterAccountCommand command = new RegisterAccountCommand(
            "customer01", "customer01@example.com", "Example123!", "Nguyen Van An");

    @Test
    void localEmailConflictHasTheSameCodeAndFieldAsTheIdentityProviderConflict() {
        when(policy.normalizeRegisterCommand(command)).thenReturn(command);
        when(accounts.existsByEmail(command.email())).thenReturn(true);
        ConflictException error = assertThrows(ConflictException.class, () -> useCase.register(command));
        assertEquals("EMAIL_ALREADY_EXISTS", error.code());
        assertEquals("email", error.field());
        assertEquals("Email này đã được sử dụng. Vui lòng dùng email khác hoặc đăng nhập.", error.getMessage());
        verifyNoInteractions(identityProvider);
    }

    @Test
    void localUsernameConflictIdentifiesTheUsernameFieldBeforeCreatingAnIdentity() {
        when(policy.normalizeRegisterCommand(command)).thenReturn(command);
        when(accounts.existsByUsername(command.username())).thenReturn(true);
        ConflictException error = assertThrows(ConflictException.class, () -> useCase.register(command));
        assertEquals("USERNAME_ALREADY_EXISTS", error.code());
        assertEquals("username", error.field());
        verifyNoInteractions(identityProvider);
    }
}
