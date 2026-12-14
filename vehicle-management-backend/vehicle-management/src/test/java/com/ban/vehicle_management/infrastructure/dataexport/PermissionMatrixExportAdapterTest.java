package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.permission.port.in.PermissionPortIn;
import com.ban.vehicle_management.domain.iam.permission.model.Permission;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.PermissionRepository;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionMatrixExportAdapterTest {
    @Mock PermissionRepository repository;
    @Mock PermissionPortIn permissionPort;
    @Mock CurrentAccountPortIn account;
    PermissionMatrixExportAdapter adapter;
    @BeforeEach void setup() throws Exception {
        adapter = new PermissionMatrixExportAdapter(repository, permissionPort, account, JsonMapper.builder().findAndAddModules().build());
    }
    Permission permission(String code) { var value = new Permission(); value.setPermissionCode(code); return value; }
    @Test void groupsByTheSameModuleAndScopeKeysAsTheUiAndKeepsUnassignedActions() {
        when(account.hasPermission("PERMISSION_READ_ALL")).thenReturn(true);
        when(permissionPort.getPermissions(null)).thenReturn(List.of(permission("CARD_READ_ALL"), permission("CARD_CREATE_ALL"), permission("CARD_READ_OWN")));
        var rows = adapter.rows(List.of(Map.of("permissionCode", "CARD_READ_ALL")));
        var all = rows.stream().filter(row -> row.get("moduleKey").equals("CARD:ALL")).findFirst().orElseThrow();
        assertEquals("Thẻ gửi xe", all.get("moduleLabel"));
        assertEquals("Có", all.get("read"));
        assertEquals("Không", all.get("create"));
        assertTrue(rows.stream().anyMatch(row -> row.get("moduleKey").equals("CARD:OWN")));
    }
    @Test void readerWithoutCatalogPermissionExportsOnlyTheAssignedProjection() {
        var rows = adapter.rows(List.of(Map.of("permissionCode", "CARD_READ_OWN")));
        assertEquals(1, rows.size());
        assertEquals("CARD:OWN", rows.getFirst().get("moduleKey"));
        verifyNoInteractions(permissionPort);
    }
    @Test void emptyRoleWithCatalogPermissionStillExportsTheVisibleEmptyMatrix() {
        when(account.hasPermission("PERMISSION_READ_ALL")).thenReturn(true);
        when(permissionPort.getPermissions(null)).thenReturn(List.of(permission("CARD_READ_ALL")));
        assertEquals("Không", adapter.rows(List.of()).getFirst().get("read"));
    }
}
