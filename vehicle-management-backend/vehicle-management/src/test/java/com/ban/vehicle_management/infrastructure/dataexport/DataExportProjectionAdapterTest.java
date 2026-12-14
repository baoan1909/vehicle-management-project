package com.ban.vehicle_management.infrastructure.dataexport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.in.PriceRulePortIn;
import com.ban.vehicle_management.application.people.customervehicle.port.in.CustomerVehiclePortIn;
import com.ban.vehicle_management.application.catalog.availability.port.in.ParkingLotCatalogAvailabilityPortIn;
import com.ban.vehicle_management.application.operations.supportticket.port.in.SupportTicketPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.port.in.SupportTicketEscalationPortIn;
import com.ban.vehicle_management.application.ai.port.in.AiModelAdminPortIn;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.reference.DataExportReferenceRepository;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DataExportProjectionAdapterTest {
    @Mock DataExportReferenceRepository references;
    @Mock CurrentAccountPortIn currentAccount;
    @Mock PriceRulePortIn priceRules;
    @Mock CustomerVehiclePortIn customerVehicles;
    @Mock PermissionMatrixExportAdapter matrix;
    @Mock ParkingLotCatalogAvailabilityPortIn availability;
    @Mock SupportTicketPortIn supportTickets;
    @Mock SupportTicketEscalationPortIn escalations;
    @Mock AiModelAdminPortIn aiModels;
    @Spy DataExportReferenceMapper referenceMapper = Mappers.getMapper(DataExportReferenceMapper.class);
    @InjectMocks DataExportProjectionAdapter adapter;

    @Test void enrichesOnlyAuthorizedRowIdentifiersWithoutMutatingInput() {
        UUID lot = UUID.randomUUID();
        var value = mock(DataExportReferenceRepository.ReferenceValue.class);
        when(value.getId()).thenReturn(lot); when(value.getName()).thenReturn("Authorized lot");
        when(references.findParkingLotNameByParkingLotIds(List.of(lot))).thenReturn(List.of(value));
        Map<String, Object> source = Map.of("parkingLotId", lot, "status", "AVAILABLE");
        var result = adapter.enrich("cards", List.of(source), List.of());
        assertEquals("Authorized lot", result.getFirst().get("parkingLotName"));
        assertFalse(source.containsKey("parkingLotName"));
        verify(references).findParkingLotNameByParkingLotIds(List.of(lot));
        verifyNoMoreInteractions(references);
    }

    @Test void keepsBoundedLookupBatchesAndSkipsEmptyIdentifiers() {
        List<Map<String, Object>> rows = IntStream.range(0, 501)
                .mapToObj(index -> Map.<String, Object>of("parkingLotId", UUID.randomUUID())).toList();
        when(references.findParkingLotNameByParkingLotIds(anyCollection())).thenReturn(List.of());
        assertEquals(501, adapter.enrich("cards", rows, List.of()).size());
        @SuppressWarnings("unchecked") ArgumentCaptor<Collection<UUID>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(references, times(2)).findParkingLotNameByParkingLotIds(ids.capture());
        assertEquals(List.of(500, 1), ids.getAllValues().stream().map(Collection::size).toList());
        verifyNoMoreInteractions(references);
    }

    @Test void mapsEffectiveFeeTimestampAndRateIntoExistingExportShape() {
        UUID type = UUID.randomUUID(); Instant from = Instant.parse("2026-01-01T00:00:00Z");
        var value = mock(DataExportReferenceRepository.EffectiveFeeValue.class);
        when(value.getId()).thenReturn(type); when(value.getFeeRate()).thenReturn(new BigDecimal("0.10")); when(value.getEffectiveFrom()).thenReturn(from);
        when(references.findEffectiveFeeVersions(List.of(type))).thenReturn(List.of(value));
        var result = adapter.enrich("platform-fees", List.of(Map.of("platformFeeTypeId", type)), List.of());
        assertEquals(Map.of("feeRate", new BigDecimal("0.10"), "effectiveFrom", DateTimeUtils.formatInstant(from)), result.getFirst().get("effectiveVersion"));
    }
}
