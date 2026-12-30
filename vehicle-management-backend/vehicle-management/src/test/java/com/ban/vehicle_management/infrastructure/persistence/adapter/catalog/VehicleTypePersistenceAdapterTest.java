package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.infrastructure.mapper.catalog.VehicleTypePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.VehicleTypeEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ZoneEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.PriceRuleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.VehicleTypeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.SubscriptionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.people.CustomerVehicleRepository;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VehicleTypePersistenceAdapterTest {

    @Mock
    private VehicleTypeRepository vehicleTypeRepository;

    @Mock
    private PriceRuleRepository priceRuleRepository;

    @Mock
    private CustomerVehicleRepository customerVehicleRepository;

    @Mock
    private ParkingSessionRepository parkingSessionRepository;

    @Mock
    private ZoneRepository zoneRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private VehicleTypePersistenceMapper vehicleTypePersistenceMapper;

    @InjectMocks
    private VehicleTypePersistenceAdapter vehicleTypePersistenceAdapter;



    @Test
    void shouldStopDeactivatedTypeAndRetainHistoricalMembership() {
        UUID typeId = UUID.randomUUID(), zoneId = UUID.randomUUID();
        when(zoneRepository.lockVehicleTypeZones(typeId, null)).thenReturn(List.of(zoneId));
        when(zoneRepository.stopVehicleTypeForZones(org.mockito.ArgumentMatchers.eq(List.of(zoneId)), org.mockito.ArgumentMatchers.eq(typeId), org.mockito.ArgumentMatchers.any()))
                .thenReturn(1);
        assertEquals(1, vehicleTypePersistenceAdapter.detachVehicleTypeFromZones(typeId));
        verify(zoneRepository).stopVehicleTypeForZones(org.mockito.ArgumentMatchers.eq(List.of(zoneId)), org.mockito.ArgumentMatchers.eq(typeId), org.mockito.ArgumentMatchers.any());
        verify(zoneRepository, org.mockito.Mockito.never()).saveAll(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void typeWithNoZonesDoesNotWriteOrDeleteConfiguration() {
        UUID typeId = UUID.randomUUID();
        when(zoneRepository.lockVehicleTypeZones(typeId, null)).thenReturn(List.of());
        assertEquals(0, vehicleTypePersistenceAdapter.detachVehicleTypeFromZones(typeId));
        verify(zoneRepository, org.mockito.Mockito.never()).stopVehicleTypeForZones(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldStopVehicleTypeOnlyInsideSelectedParkingLot() {
        UUID lotId = UUID.randomUUID(), typeId = UUID.randomUUID(), zoneId = UUID.randomUUID();
        when(zoneRepository.lockVehicleTypeZones(typeId, lotId)).thenReturn(List.of(zoneId));
        when(zoneRepository.stopVehicleTypeForZones(org.mockito.ArgumentMatchers.eq(List.of(zoneId)), org.mockito.ArgumentMatchers.eq(typeId), org.mockito.ArgumentMatchers.any()))
                .thenReturn(1);
        assertEquals(1, vehicleTypePersistenceAdapter.detachVehicleTypeFromZones(lotId, typeId));
        verify(zoneRepository).lockVehicleTypeZones(typeId, lotId);
        verify(zoneRepository, org.mockito.Mockito.never()).saveAll(org.mockito.ArgumentMatchers.any());
    }
}
