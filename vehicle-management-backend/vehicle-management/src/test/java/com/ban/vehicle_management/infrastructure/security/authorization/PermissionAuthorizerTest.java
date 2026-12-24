package com.ban.vehicle_management.infrastructure.security.authorization;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PermissionAuthorizerTest {
    private static final String READ_ROLE = "ROLE_READ_ALL";
    private static final String UPDATE_ROLE = "ROLE_UPDATE_ALL";

    @Mock private CurrentAccountPortIn currentAccount;
    @InjectMocks private PermissionAuthorizer authorizer;

    @Test
    void matchesOneEffectiveGrantAfterNormalizingPermissionCodes() {
        when(currentAccount.getCurrentAccount()).thenReturn(Optional.of(account(AccountStatus.ACTIVE)));

        assertTrue(authorizer.hasAnyPermission(UPDATE_ROLE, null, " ", "  role_read_all  "));
        assertFalse(authorizer.hasAnyPermission(UPDATE_ROLE));
        assertFalse(authorizer.hasAnyPermission((String[]) null));
    }

    @Test
    void rejectsAnAssignedGrantWhenTheAccountIsDisabled() {
        when(currentAccount.getCurrentAccount()).thenReturn(Optional.of(account(AccountStatus.DISABLED)));

        assertFalse(authorizer.hasAnyPermission(READ_ROLE));
    }

    @Test
    void rejectsPermissionChecksWithoutAnAuthenticatedAccount() {
        assertFalse(authorizer.hasAnyPermission(READ_ROLE));
    }

    @Test
    void delegatesSinglePermissionChecksToCurrentAccount() {
        when(currentAccount.hasPermission(READ_ROLE)).thenReturn(true);

        assertTrue(authorizer.hasPermission(READ_ROLE));
        authorizer.requirePermission(READ_ROLE);

        verify(currentAccount).requirePermission(READ_ROLE);
    }

    private CurrentAccountAccess account(AccountStatus status) {
        return new CurrentAccountAccess(UUID.randomUUID(), "test-subject", "qa-role-reader",
                "role-reader@example.test", UUID.randomUUID(), "QA_ROLE_READER", status, null, Set.of(READ_ROLE));
    }
}
