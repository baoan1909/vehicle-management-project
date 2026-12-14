package com.ban.vehicle_management.infrastructure.persistence.adapter.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ban.vehicle_management.infrastructure.persistence.database.repository.dashboard.VehicleTypeCountProjection;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DashboardOverviewPersistenceAdapterTest {
    private static final UUID MOTORBIKE_ID = UUID.fromString("40000000-0000-0000-0000-000000000002");
    private static final UUID CAR_ID = UUID.fromString("40000000-0000-0000-0000-000000000003");
    private static final UUID BICYCLE_ID = UUID.fromString("40000000-0000-0000-0000-000000000001");
    private static final UUID SCOOTER_ID = UUID.fromString("50000000-0000-0000-0000-000000000001");

    @Test
    void combinesPartnerVehicleTypesByCanonicalIdBeforeCalculatingPercentages() {
        var ratio = DashboardOverviewPersistenceAdapter.toVehicleTypeRatio(List.of(
                row(MOTORBIKE_ID, "MOTORBIKE", "Xe máy", 21),
                row(CAR_ID, "CAR", "Ô tô", 7),
                row(MOTORBIKE_ID, "MOTORBIKE_PARTNER", "Xe gắn máy", 3),
                row(BICYCLE_ID, "BICYCLE", "Xe đạp", 1)));

        assertEquals(32, ratio.total());
        assertEquals(3, ratio.items().size());
        assertEquals(MOTORBIKE_ID, ratio.items().get(0).vehicleTypeId());
        assertEquals("Xe máy", ratio.items().get(0).vehicleTypeName());
        assertEquals(24, ratio.items().get(0).count());
        assertEquals(new BigDecimal("75.00"), ratio.items().get(0).percentage());
        assertEquals(new BigDecimal("21.88"), ratio.items().get(1).percentage());
        assertEquals(new BigDecimal("3.13"), ratio.items().get(2).percentage());
    }

    @Test
    void distinguishesDifferentCodesThatShareTheSameDisplayName() {
        var ratio = DashboardOverviewPersistenceAdapter.toVehicleTypeRatio(List.of(
                row(MOTORBIKE_ID, "MOTORBIKE", "Xe máy", 21),
                row(SCOOTER_ID, "SCOOTER", "Xe máy", 3)));

        assertEquals("Xe máy (MOTORBIKE)", ratio.items().get(0).vehicleTypeName());
        assertEquals("Xe máy (SCOOTER)", ratio.items().get(1).vehicleTypeName());
    }

    @Test
    void distinguishesDifferentIdsWithTheSameNameAndCode() {
        var ratio = DashboardOverviewPersistenceAdapter.toVehicleTypeRatio(List.of(
                row(MOTORBIKE_ID, "MOTORBIKE", "Xe máy", 1),
                row(SCOOTER_ID, "MOTORBIKE", "Xe máy", 1)));
        assertEquals("Xe máy (MOTORBIKE · 40000000)", ratio.items().get(0).vehicleTypeName());
        assertEquals("Xe máy (MOTORBIKE · 50000000)", ratio.items().get(1).vehicleTypeName());
    }

    @Test
    void handlesEmptyAndUnnamedVehicleTypes() {
        var empty = DashboardOverviewPersistenceAdapter.toVehicleTypeRatio(List.of());
        assertEquals(0, empty.total());
        assertEquals(List.of(), empty.items());
        var unnamed = DashboardOverviewPersistenceAdapter.toVehicleTypeRatio(List.of(
                row(MOTORBIKE_ID, null, "  ", 0)));
        assertEquals(MOTORBIKE_ID, unnamed.items().getFirst().vehicleTypeId());
        assertEquals("Không xác định", unnamed.items().getFirst().vehicleTypeName());
        assertEquals(BigDecimal.ZERO, unnamed.items().getFirst().percentage());
    }

    private VehicleTypeCountProjection row(UUID id, String code, String name, long total) {
        return new VehicleTypeCountProjection() {
            @Override
            public UUID getVehicleTypeId() {
                return id;
            }

            @Override
            public String getVehicleTypeCode() {
                return code;
            }

            @Override
            public String getVehicleTypeName() {
                return name;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }
}
