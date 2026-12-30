package com.ban.vehicle_management.infrastructure.persistence.database.entity.parking;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.VehicleTypeEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.common.AuditableEntity;
import com.ban.vehicle_management.shared.enumeration.parking.LayoutStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Transient;
import jakarta.persistence.Table;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "zones", schema = "parking")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ZoneEntity extends AuditableEntity {

    @Id
    @Column(name = "zone_id", nullable = false)
    private UUID zoneId;

    @Column(name = "parking_lot_id", nullable = false)
    private UUID parkingLotId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parking_lot_id", referencedColumnName = "parking_lot_id", insertable = false, updatable = false)
    private ParkingLotEntity parkingLot;

    @Column(name = "parking_level_id")
    private UUID parkingLevelId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parking_level_id", referencedColumnName = "parking_level_id", insertable = false, updatable = false)
    private ParkingLevelEntity parkingLevel;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "vehicle_type_id")
    private UUID vehicleTypeId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "zone_vehicle_types",
            schema = "parking",
            joinColumns = @JoinColumn(name = "zone_id")
    )
    @MapKeyColumn(name = "vehicle_type_id")
    @org.hibernate.annotations.Fetch(org.hibernate.annotations.FetchMode.SUBSELECT)
    private Map<UUID, ZoneVehicleConfigurationEmbeddable> vehicleTypeConfigurations = new LinkedHashMap<>();

    @Transient
    private Set<UUID> vehicleTypeIds = new HashSet<>();

    public Set<UUID> getVehicleTypeIds() {
        return vehicleTypeConfigurations == null || vehicleTypeConfigurations.isEmpty()
                ? vehicleTypeIds : vehicleTypeConfigurations.keySet();
    }

    /** Legacy callers may add membership; removing admission is a state transition, not deletion. */
    public void setVehicleTypeIds(Set<UUID> ids) {
        vehicleTypeIds = ids == null ? new HashSet<>() : new HashSet<>(ids);
        if (vehicleTypeConfigurations == null) vehicleTypeConfigurations = new LinkedHashMap<>();
        vehicleTypeIds.forEach(id -> vehicleTypeConfigurations.computeIfAbsent(id,
                ignored -> new ZoneVehicleConfigurationEmbeddable()));
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_type_id", referencedColumnName = "vehicle_type_id", insertable = false, updatable = false)
    private VehicleTypeEntity vehicleType;

    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Column(name = "unavailable_capacity", nullable = false)
    private Integer unavailableCapacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "tracking_mode", nullable = false)
    private TrackingMode trackingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "layout_status", nullable = false)
    private LayoutStatus layoutStatus;

    @Column(name = "layout_version", nullable = false)
    private Long layoutVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ZoneStatus status;
}
