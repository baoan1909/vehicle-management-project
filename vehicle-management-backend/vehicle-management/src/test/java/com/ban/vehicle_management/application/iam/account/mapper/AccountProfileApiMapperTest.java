package com.ban.vehicle_management.application.iam.account.mapper;

import static org.junit.jupiter.api.Assertions.*;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class AccountProfileApiMapperTest {
    @Test
    void preOnboardingCustomerProjectionSelectsClientWithoutGrantingBusinessActions() {
        var access = new CurrentAccountAccess(UUID.randomUUID(), "subject", "customer", "customer@example.test", UUID.randomUUID(),
                "CUSTOM_CLIENT", true, false, Set.of(), Set.of(), AccountStatus.ACTIVE, null, null, null, true,
                Set.of("CUSTOMER_VEHICLE_READ_OWN", "SUBSCRIPTION_CREATE_OWN"));
        var response = Mappers.getMapper(AccountProfileApiMapper.class).toCurrentAccessResponse(access, true);
        assertTrue(response.customerContext());
        assertTrue(response.onboardingRequired());
        assertEquals("ONBOARDING_REQUIRED", response.accessState());
        assertEquals("COMPLETE_PROFILE", response.requiredAction());
        assertTrue(response.permissionCodes().isEmpty());
        assertEquals(access.accountId(), response.accountId());
        assertEquals(access.accessRevision(), response.accessRevision());
    }
}
