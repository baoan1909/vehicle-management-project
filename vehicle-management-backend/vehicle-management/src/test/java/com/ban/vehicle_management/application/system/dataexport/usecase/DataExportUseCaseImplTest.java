package com.ban.vehicle_management.application.system.dataexport.usecase;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.system.dataexport.model.*;
import com.ban.vehicle_management.application.system.dataexport.port.out.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataExportUseCaseImplTest {
    @Mock CurrentAccountPortIn currentAccount;
    @Mock DataExportCatalogPortOut catalog;
    @Mock DataExportWriterPortOut writer;
    @Mock DataExportProjectionPortOut projection;
    @InjectMocks DataExportUseCaseImpl useCase;
    final ExportDataset dataset = new ExportDataset("cards", "Thẻ", "/api/cards", "GET",
            List.of(List.of("CARD_READ_ALL")), "id", "", List.of(
            new ExportColumn("code", "Mã thẻ", "code", "text", null),
            new ExportColumn("status", "Trạng thái", "status", "text", null)), List.of("lot"), List.of("/admin/card"), "lot");
    final List<Map<String, Object>> rows = List.of(
            Map.of("id", "1", "code", "0001", "status", "ACTIVE", "lot", "A", "secret", "hidden"),
            Map.of("id", "2", "code", "0002", "status", "LOST", "lot", "A"),
            Map.of("id", "3", "code", "0003", "status", "ACTIVE", "lot", "B"));
    @BeforeEach void setup() { when(catalog.datasets()).thenReturn(List.of(dataset)); }
    void allow() {
        when(currentAccount.hasPermission("CARD_READ_ALL")).thenReturn(true);
        when(projection.enrich(eq("cards"), anyList(), anyList())).thenAnswer(i -> i.getArgument(1));
    }
    ExportSelection selection(String scope, List<String> keys) {
        return new ExportSelection("csv", scope, List.of("code"), keys,
                List.of(new ExportSelection.Filter(List.of("status"), "eq", List.of("ACTIVE"))), List.of(),
                List.of(new ExportSelection.Filter(List.of("lot"), "eq", List.of("A"))));
    }
    @Test void filteredUsesEveryMatchingRowAndOnlySelectedColumns() {
        allow();
        var result = useCase.select(dataset, selection("filtered", null), rows);
        assertEquals(List.of(List.of("0001")), result.rows());
        assertEquals(1, result.columns().size());
    }
    @Test void allIgnoresUserFiltersAndRetainsParentScope() {
        allow();
        assertEquals(List.of(List.of("0001"), List.of("0002")), useCase.select(dataset, selection("all", null), rows).rows());
    }
    @Test void pageRejectsForeignAndFilteredOutKeysAndHandlesEmptyPage() {
        allow();
        assertEquals(List.of(List.of("0001")), useCase.select(dataset, selection("page", List.of("3", "2", "1", "foreign")), rows).rows());
        assertTrue(useCase.select(dataset, selection("page", List.of()), rows).rows().isEmpty());
    }
    @Test void backendRejectsMissingReadPermissionBeforeProjectionOrFileGeneration() {
        assertThrows(AccessDeniedException.class, () -> useCase.select(dataset, selection("all", null), rows));
        verifyNoInteractions(projection, writer);
    }
    @Test void rejectsClientSuppliedSecretColumnsAndFilterPaths() {
        when(currentAccount.hasPermission("CARD_READ_ALL")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> useCase.select(dataset,
                new ExportSelection("csv", "all", List.of("secret"), null, List.of(), List.of(), List.of()), rows));
        assertThrows(IllegalArgumentException.class, () -> useCase.select(dataset,
                new ExportSelection("csv", "filtered", List.of("code"), null,
                        List.of(new ExportSelection.Filter(List.of("secret"), "eq", List.of("hidden"))), List.of(), List.of()), rows));
        verifyNoInteractions(projection, writer);
    }
}
