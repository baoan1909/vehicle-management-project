package com.ban.vehicle_management.application.iam.rolepermission.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.role.port.out.RolePortOut;
import com.ban.vehicle_management.application.iam.rolepermission.model.result.RolePermissionAuditLogResult;
import com.ban.vehicle_management.domain.iam.role.model.Role;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetRolePermissionAuditLogsUseCaseImplTest {
    @Mock private RolePortOut roles;
    @Mock private AuditLogPortOut auditLogs;
    @InjectMocks private GetRolePermissionAuditLogsUseCaseImpl useCase;

    @ParameterizedTest
    @MethodSource("requestLimits")
    void returnsTheRolesAuditHistoryWithinTheAllowedPageSize(Integer requestedLimit, int effectiveLimit) {
        UUID roleId = UUID.randomUUID();
        RolePermissionAuditLogResult assignment = new RolePermissionAuditLogResult(
                UUID.randomUUID(), Instant.parse("2026-11-20T06:00:00Z"), "ASSIGN", UUID.randomUUID(),
                "qa-admin", "QA Admin", Map.of(), Map.of("permissionCode", "ROLE_READ_ALL"));
        when(roles.findById(roleId)).thenReturn(Optional.of(new Role()));
        when(auditLogs.findRolePermissionAuditLogs(roleId, effectiveLimit)).thenReturn(List.of(assignment));

        assertEquals(List.of(assignment), useCase.getRolePermissionAuditLogs(roleId, requestedLimit));
    }

    @Test
    void rejectsUnknownRoleBeforeQueryingAuditLogs() {
        UUID roleId = UUID.randomUUID();

        assertThrows(NotFoundException.class, () -> useCase.getRolePermissionAuditLogs(roleId, 10));

        verifyNoInteractions(auditLogs);
    }

    private static Stream<Arguments> requestLimits() {
        return Stream.of(Arguments.of(null, 20), Arguments.of(0, 20),
                Arguments.of(35, 35), Arguments.of(101, 100));
    }
}
