package com.ban.vehicle_management.domain.parking.zone.policy;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ZoneVehicleCapacityPolicyTest {
    private final UUID car = UUID.randomUUID(), bike = UUID.randomUUID();
    private final ZoneVehicleCapacityPolicy policy = new ZoneVehicleCapacityPolicy();
    private final Instant stopTime = Instant.parse("2026-12-30T02:00:00Z");

    @Test
    void stoppingKeepsMembershipQuotaAndOriginalCutoff() {
        Zone zone = zone(TrackingMode.CAPACITY, Map.of(car, config(14, true), bike, config(14, true)));
        Zone request = zone(TrackingMode.CAPACITY, Map.of(bike, config(14, true)));
        policy.configure(zone, request, stopTime);
        assertEquals(Set.of(car, bike), zone.getVehicleTypeIds());
        assertEquals(28, zone.getCapacity());
        assertEquals(14, zone.getVehicleTypeConfigurations().get(car).getConfiguredCapacity());
        assertEquals(stopTime, zone.getVehicleTypeConfigurations().get(car).getStoppedAt());
        assertFalse(policy.acceptsNew(zone, car));
        assertTrue(policy.acceptsNew(zone, bike));
        policy.configure(zone, request, stopTime.plusSeconds(600));
        assertEquals(stopTime, zone.getVehicleTypeConfigurations().get(car).getStoppedAt());
    }

    @Test
    void ambiguousLegacyCapacityIsNotSplitAndNewRightsStayClosed() {
        Zone zone = new Zone();
        zone.setTrackingMode(TrackingMode.CAPACITY);
        zone.setCapacity(100);
        zone.setVehicleTypeIds(Set.of(car, bike));
        policy.initializeLegacy(zone);
        assertNull(zone.getVehicleTypeConfigurations().get(car).getConfiguredCapacity());
        assertNull(zone.getVehicleTypeConfigurations().get(bike).getConfiguredCapacity());
        assertThrows(ConflictException.class, () -> policy.requireNewAdmission(zone, car));
        assertEquals(100, zone.getCapacity());
    }

    @Test
    void partialCapacityReconciliationCannotOpenNewAdmissionBesideAnUnknownOldQuota() {
        Zone zone = zone(TrackingMode.CAPACITY, Map.of(car, config(14, true),
                bike, new ZoneVehicleConfiguration(null, 0, false, stopTime)));
        assertFalse(policy.acceptsNew(zone, car));
        zone.getVehicleTypeConfigurations().get(bike).setConfiguredCapacity(86);
        assertTrue(policy.acceptsNew(zone, car));
        assertFalse(policy.acceptsNew(zone, bike));
    }

    @Test
    void legacySingleTypeCapacityUpdatesStillUpdateThatTypesQuota() {
        Zone zone = zone(TrackingMode.CAPACITY, Map.of(car, config(14, true)));
        Zone request = new Zone(); request.setVehicleTypeIds(Set.of(car)); request.setCapacity(20);
        policy.configure(zone, request, stopTime);
        assertEquals(20, zone.getVehicleTypeConfigurations().get(car).getConfiguredCapacity());
        assertEquals(20, zone.getCapacity());
    }

    @Test
    void quotaMustBePositiveForNewServingTypesAndNoNegativeUnavailable() {
        Zone zone = zone(TrackingMode.CAPACITY, Map.of(car, config(14, true)));
        assertThrows(BadRequestException.class, () -> policy.configure(zone,
                zone(TrackingMode.CAPACITY, Map.of(car, config(0, true))), stopTime));
        var invalid = config(10, true); invalid.setUnavailableCapacity(11);
        assertThrows(BadRequestException.class, () -> policy.configure(zone,
                zone(TrackingMode.CAPACITY, Map.of(car, invalid)), stopTime));
    }

    @Test
    void fiftyPublishedSpacesAreAllowedBelowHundredQuotaButOneHundredAndOneAreRejected() {
        Zone zone = zone(TrackingMode.SPACE, Map.of(car, config(100, true)));
        var layout = new ZoneLayoutVehiclePolicy();
        assertDoesNotThrow(() -> layout.validate(zone, items(car, 50)));
        assertThrows(ConflictException.class, () -> layout.validate(zone, items(car, 101)));
    }

    @Test
    void publishedLayoutMustHaveEveryServingTypeAndNoSharedOrForeignType() {
        Zone zone = zone(TrackingMode.SPACE, Map.of(car, config(14, true), bike, config(14, true)));
        var layout = new ZoneLayoutVehiclePolicy();
        assertThrows(ConflictException.class, () -> layout.validate(zone, items(car, 14)));
        assertThrows(ConflictException.class, () -> layout.validate(zone, items(null, 14)));
        List<ParkingSpaceLayoutItem> valid = new ArrayList<>(items(car, 14)); valid.addAll(items(bike, 14));
        assertDoesNotThrow(() -> layout.validate(zone, valid));
        valid.addAll(items(UUID.randomUUID(), 1));
        assertThrows(ConflictException.class, () -> layout.validate(zone, valid));
    }

    private ZoneVehicleConfiguration config(int count, boolean accepting) {
        return new ZoneVehicleConfiguration(count, 0, accepting, null);
    }
    private Zone zone(TrackingMode mode, Map<UUID, ZoneVehicleConfiguration> configurations) {
        Zone zone = new Zone(); zone.setTrackingMode(mode); zone.setVehicleTypeConfigurations(new LinkedHashMap<>(configurations));
        zone.setVehicleTypeIds(configurations.keySet()); zone.setCapacity(0); return zone;
    }
    private List<ParkingSpaceLayoutItem> items(UUID type, int count) {
        List<ParkingSpaceLayoutItem> result = new ArrayList<>();
        for (int i = 0; i < count; i++) { var item = new ParkingSpaceLayoutItem(); item.setVehicleTypeId(type); result.add(item); }
        return result;
    }
}
