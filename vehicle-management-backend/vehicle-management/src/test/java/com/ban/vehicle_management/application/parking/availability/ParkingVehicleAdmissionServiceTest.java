package com.ban.vehicle_management.application.parking.availability;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ParkingVehicleAdmissionServiceTest {
    @Mock ParkingAvailabilityQuery availability;
    @Mock ParkingLotCatalogAvailabilityPortOut catalog;
    @InjectMocks ParkingVehicleAdmissionService service;
    private final UUID type = UUID.randomUUID();
    private final Instant cutoff = Instant.parse("2026-12-30T03:00:00Z");

    @Test
    void preStopRightsRemainUsableButNewOrUnprovenRightsAreRejected() {
        Zone zone = zone();
        when(catalog.findVehicleTypeStoppedAt(zone.getParkingLotId(), type)).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> service.requireExistingRight(zone, type, cutoff.minusSeconds(1)));
        assertThrows(ConflictException.class, () -> service.requireExistingRight(zone, type, cutoff.plusSeconds(1)));
        assertThrows(ConflictException.class, () -> service.requireExistingRight(zone, type, null));
        assertTrue(service.stopped(zone, type));
        assertThrows(ConflictException.class, () -> service.requireNew(zone, type));
        verify(availability, never()).requireNewAdmission(any(), any());
    }

    @Test
    void lotStopAlsoAppliesToZoneWhoseLocalCheckboxIsStillOn() {
        Zone zone = zone(); zone.getVehicleTypeConfigurations().get(type).setStoppedAt(null);
        zone.getVehicleTypeConfigurations().get(type).setAcceptingNew(true);
        when(catalog.findVehicleTypeStoppedAt(zone.getParkingLotId(), type)).thenReturn(Optional.of(cutoff));
        assertDoesNotThrow(() -> service.requireExistingRight(zone, type, cutoff.minusSeconds(10)));
        assertThrows(ConflictException.class, () -> service.requireExistingRight(zone, type, cutoff.plusSeconds(10)));
    }

    private Zone zone() {
        Zone zone = new Zone(); zone.setZoneId(UUID.randomUUID()); zone.setParkingLotId(UUID.randomUUID());
        zone.setVehicleTypeConfigurations(Map.of(type, new ZoneVehicleConfiguration(14, 0, false, cutoff)));
        return zone;
    }
}
