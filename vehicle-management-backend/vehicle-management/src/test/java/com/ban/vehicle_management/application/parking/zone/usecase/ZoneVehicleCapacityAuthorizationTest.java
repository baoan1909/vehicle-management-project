package com.ban.vehicle_management.application.parking.zone.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkinglevel.port.out.ParkingLevelPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ZoneVehicleCapacityAuthorizationTest {
    @Mock ZonePortOut zones;
    @Mock ParkingLotPortOut lots;
    @Mock ParkingLevelPortOut levels;
    @Mock ParkingSpacePortOut spaces;
    @Mock OrganizationAccessGuard access;
    @Mock VehicleTypePortOut types;
    @InjectMocks ZoneUseCaseImpl useCase;

    @Test
    void activeTypeFromAnotherPartnerCannotBeConfiguredEvenWhenItsCanonicalTypeMatches() {
        useCase.setVehicleTypes(types);
        UUID lotId = UUID.randomUUID(), typeId = UUID.randomUUID();
        ParkingLot lot = new ParkingLot(); lot.setParkingLotId(lotId); lot.setOrganizationId(UUID.randomUUID()); lot.setStatus(ParkingLotStatus.ACTIVE);
        VehicleType foreign = new VehicleType(); foreign.setVehicleTypeId(typeId); foreign.setOrganizationId(UUID.randomUUID()); foreign.setCanonicalVehicleTypeId(UUID.randomUUID());
        when(lots.findById(lotId)).thenReturn(Optional.of(lot));
        when(zones.existsConfigurableParkingLotById(lotId)).thenReturn(true);
        when(zones.existsActiveVehicleTypeById(typeId)).thenReturn(true);
        when(types.findById(typeId)).thenReturn(Optional.of(foreign));
        Zone request = new Zone(); request.setParkingLotId(lotId); request.setName("Foreign type attempt"); request.setTrackingMode(TrackingMode.CAPACITY);
        request.setVehicleTypeIds(Set.of(typeId)); request.setVehicleTypeConfigurations(Map.of(typeId, new ZoneVehicleConfiguration(14, 0, true, null)));
        assertThrows(BadRequestException.class, () -> useCase.createZone(request));
        verify(zones, never()).save(any());
    }

    @Test
    void stoppingUnreconciledTypesKeepsTheOldPhysicalCapacityForExistingRights() {
        UUID zoneId = UUID.randomUUID(), car = UUID.randomUUID(), bike = UUID.randomUUID();
        Zone existing = new Zone(); existing.setZoneId(zoneId); existing.setName("Legacy");
        existing.setCode("ZONE-LEGACY");
        existing.setParkingLotId(UUID.randomUUID());
        existing.setTrackingMode(TrackingMode.CAPACITY); existing.setCapacity(100); existing.setUnavailableCapacity(0);
        existing.setVehicleTypeIds(Set.of(car, bike));
        Zone request = new Zone(); request.setName("Legacy"); request.setTrackingMode(TrackingMode.CAPACITY); request.setCapacity(0);
        request.setVehicleTypeConfigurations(Map.of(car, new ZoneVehicleConfiguration(null, 0, false, null),
                bike, new ZoneVehicleConfiguration(null, 0, false, null)));
        when(zones.findByIdForUpdate(zoneId)).thenReturn(Optional.of(existing));
        when(zones.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Zone updated = new ZoneUseCaseImpl(zones).updateZone(zoneId, request);
        assertEquals(100, updated.getCapacity());
        assertEquals(Set.of(car, bike), updated.getVehicleTypeIds());
    }
}
