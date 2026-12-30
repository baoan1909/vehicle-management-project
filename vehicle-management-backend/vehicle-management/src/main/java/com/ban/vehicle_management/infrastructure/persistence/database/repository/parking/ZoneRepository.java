package com.ban.vehicle_management.infrastructure.persistence.database.repository.parking;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ZoneEntity;
import com.ban.vehicle_management.shared.enumeration.parking.LayoutStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import java.util.Collection;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ZoneRepository extends JpaRepository<ZoneEntity, UUID>, JpaSpecificationExecutor<ZoneEntity> {

    @Query(value = """
        select z.zone_id from parking.zones z join parking.zone_vehicle_types c on c.zone_id=z.zone_id
        where c.vehicle_type_id=:vehicleTypeId and (cast(:parkingLotId as uuid) is null or z.parking_lot_id=cast(:parkingLotId as uuid))
        order by z.zone_id for update of z
        """, nativeQuery = true)
    List<UUID> lockVehicleTypeZones(UUID vehicleTypeId, UUID parkingLotId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
        update parking.zone_vehicle_types set accepting_new=false,stopped_at=coalesce(stopped_at,:now)
        where zone_id in (:zoneIds) and vehicle_type_id=:vehicleTypeId
        """, nativeQuery = true)
    int stopVehicleTypeForZones(Collection<UUID> zoneIds, UUID vehicleTypeId, java.time.Instant now);

    interface LockedZone {
        UUID getZoneId(); UUID getParkingLotId(); UUID getParkingLevelId(); UUID getVehicleTypeId();
        String getCode(); String getName(); Integer getCapacity(); Integer getUnavailableCapacity();
        String getTrackingMode(); String getLayoutStatus(); Long getLayoutVersion(); String getStatus();
        java.time.Instant getCreatedAt(); UUID getCreatedBy(); java.time.Instant getUpdatedAt(); UUID getUpdatedBy();
    }
    interface LockedVehicleConfiguration {
        UUID getVehicleTypeId(); Integer getConfiguredCapacity(); Integer getUnavailableCapacity();
        Boolean getAcceptingNew(); java.time.Instant getStoppedAt();
    }
    @Query(value = """
        select z.zone_id as "zoneId",z.parking_lot_id as "parkingLotId",z.parking_level_id as "parkingLevelId",
          z.vehicle_type_id as "vehicleTypeId",z.code,z.name,z.capacity,z.unavailable_capacity as "unavailableCapacity",
          z.tracking_mode as "trackingMode",z.layout_status as "layoutStatus",z.layout_version as "layoutVersion",z.status,
          z.created_at as "createdAt",z.created_by as "createdBy",z.updated_at as "updatedAt",z.updated_by as "updatedBy"
        from parking.zones z where z.zone_id=:zoneId for update
        """, nativeQuery = true)
    Optional<LockedZone> findLockedSnapshot(UUID zoneId);

    @Query(value = """
        select vehicle_type_id as "vehicleTypeId",configured_capacity as "configuredCapacity",
          unavailable_capacity as "unavailableCapacity",accepting_new as "acceptingNew",stopped_at as "stoppedAt"
        from parking.zone_vehicle_types where zone_id=:zoneId order by vehicle_type_id
        """, nativeQuery = true)
    List<LockedVehicleConfiguration> findVehicleConfigurationSnapshots(UUID zoneId);


    interface VehicleImpact {
        long getOpenSessions(); long getSubscriptionRights(); long getReservations(); long getCheckInHolds(); long getRenewalHolds();
    }
    @Query(value = """
      select
       (select count(*) from parking.parking_sessions s where s.zone_id=:zoneId and s.vehicle_type_id=:vehicleTypeId and s.status in ('OPEN','LOST_CARD')) as "openSessions",
       ((select count(*) from parking.subscription_capacity_allocations a where a.zone_id=:zoneId and a.vehicle_type_id=:vehicleTypeId
          and a.effective_to >= (now() at time zone 'Asia/Ho_Chi_Minh')::date and (a.allocation_status='ACTIVE' or (a.allocation_status='HELD' and a.hold_expires_at>now())))
        +(select count(*) from parking.parking_space_allocations a join parking.parking_spaces s on s.parking_space_id=a.parking_space_id
          where s.zone_id=:zoneId and s.vehicle_type_id=:vehicleTypeId and a.effective_to >= (now() at time zone 'Asia/Ho_Chi_Minh')::date
            and (a.allocation_status='ACTIVE' or (a.allocation_status='HELD' and a.hold_expires_at>now())))) as "subscriptionRights",
       (select count(*) from parking.customer_reservations r where r.zone_id=:zoneId and r.vehicle_type_id=:vehicleTypeId
          and ((r.status='HELD' and r.check_in_deadline>now()) or (r.status='PENDING_PAYMENT' and r.payment_hold_expires_at>now()))) as "reservations",
       (select count(*) from parking.check_in_space_holds h where h.zone_id=:zoneId and h.vehicle_type_id=:vehicleTypeId and h.status='HELD' and h.expires_at>now()) as "checkInHolds",
       (select count(*) from parking.subscription_renewal_holds h where h.zone_id=:zoneId and h.vehicle_type_id=:vehicleTypeId and h.status='HELD' and h.expires_at>now()) as "renewalHolds"
      """, nativeQuery = true)
    VehicleImpact getVehicleImpact(UUID zoneId, UUID vehicleTypeId);


    @Query("""
            select coalesce(sum(zone.capacity), 0)
            from ZoneEntity zone
            where zone.status = com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE
            """)
    long sumDashboardActiveCapacity();

    @Query("""
            select coalesce(sum(zone.capacity), 0)
            from ZoneEntity zone
            where zone.status = com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE
              and zone.parkingLotId in :parkingLotIds
            """)
    long sumDashboardActiveCapacityForParkingLots(
            @Param("parkingLotIds") Collection<UUID> parkingLotIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select zone from ZoneEntity zone where zone.zoneId = :zoneId")
    Optional<ZoneEntity> findByIdForUpdate(@Param("zoneId") UUID zoneId);

    boolean existsByParkingLotIdAndCode(UUID parkingLotId, String code);

    boolean existsByParkingLotIdAndCodeAndZoneIdNot(UUID parkingLotId, String code, UUID zoneId);

    boolean existsByParkingLotIdAndStatus(UUID parkingLotId, ZoneStatus status);

    boolean existsByParkingLotIdAndStatusAndTrackingModeAndLayoutStatusNot(
            UUID parkingLotId,
            ZoneStatus status,
            TrackingMode trackingMode,
            LayoutStatus layoutStatus
    );

    boolean existsByZoneIdAndStatus(UUID zoneId, ZoneStatus status);

    @Query("select count(z) > 0 from ZoneEntity z join z.vehicleTypeConfigurations c where key(c) = :vehicleTypeId and z.status = :status")
    boolean existsByVehicleTypeIdsContainsAndStatus(UUID vehicleTypeId, ZoneStatus status);

    @Query("select count(z) from ZoneEntity z join z.vehicleTypeConfigurations c where key(c) = :vehicleTypeId")
    long countByVehicleTypeIdsContains(UUID vehicleTypeId);

    @Query("select z from ZoneEntity z join z.vehicleTypeConfigurations c where key(c) = :vehicleTypeId")
    List<ZoneEntity> findByVehicleTypeIdsContains(UUID vehicleTypeId);

    @Query("select z from ZoneEntity z join z.vehicleTypeConfigurations c where z.parkingLotId = :parkingLotId and key(c) = :vehicleTypeId")
    List<ZoneEntity> findByParkingLotIdAndVehicleTypeIdsContains(UUID parkingLotId, UUID vehicleTypeId);

    List<ZoneEntity> findByParkingLevelId(UUID parkingLevelId);

    List<ZoneEntity> findByParkingLotIdAndTrackingMode(UUID parkingLotId, TrackingMode trackingMode);

    Optional<ZoneEntity> findByParkingLotIdAndCodeAndTrackingMode(UUID parkingLotId, String code, TrackingMode trackingMode);

    @Query(value = """
        select coalesce(sum(case when z.tracking_mode = 'CAPACITY' then greatest(0, c.configured_capacity - c.unavailable_capacity)
            else (select count(*) from parking.parking_spaces s
                  join parking.parking_space_layout_items i on i.parking_space_id = s.parking_space_id
                  join parking.parking_layout_versions v on v.layout_version_id = i.layout_version_id
                  where v.zone_id = z.zone_id and v.status = 'PUBLISHED' and s.lifecycle_status = 'ACTIVE'
                    and s.vehicle_type_id = c.vehicle_type_id and i.vehicle_type_id = c.vehicle_type_id) end), 0)
        from parking.zones z join parking.zone_vehicle_types c on c.zone_id = z.zone_id
        where z.status = 'ACTIVE' and c.vehicle_type_id = :vehicleTypeId and c.accepting_new = true
        """, nativeQuery = true)
    long sumActiveCapacityByVehicleTypeId(@Param("vehicleTypeId") UUID vehicleTypeId);

    @Query(value = """
        select coalesce(sum(case when z.tracking_mode = 'CAPACITY' then greatest(0, c.configured_capacity - c.unavailable_capacity)
            else (select count(*) from parking.parking_spaces s
                  join parking.parking_space_layout_items i on i.parking_space_id = s.parking_space_id
                  join parking.parking_layout_versions v on v.layout_version_id = i.layout_version_id
                  where v.zone_id = z.zone_id and v.status = 'PUBLISHED' and s.lifecycle_status = 'ACTIVE'
                    and s.vehicle_type_id = c.vehicle_type_id and i.vehicle_type_id = c.vehicle_type_id) end), 0)
        from parking.zones z join parking.zone_vehicle_types c on c.zone_id = z.zone_id
        where z.status = 'ACTIVE' and c.vehicle_type_id = :vehicleTypeId and c.accepting_new = true and z.parking_lot_id = :parkingLotId
        """, nativeQuery = true)
    long sumActiveCapacityByVehicleTypeIdAndParkingLotId(UUID vehicleTypeId, UUID parkingLotId);

    long countByParkingLotIdAndTrackingModeAndLayoutStatus(UUID parkingLotId, TrackingMode trackingMode, LayoutStatus layoutStatus);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        update parking.zones zone set status = 'CLOSED', updated_at = :now
          from parking.parking_lots lot
         where lot.parking_lot_id = zone.parking_lot_id
           and lot.organization_id in (:organizationIds) and zone.status <> 'CLOSED'
        """, nativeQuery = true)
    int closeAllByOrganizationIds(
            @Param("organizationIds") Collection<UUID> organizationIds,
            @Param("now") java.time.Instant now);
}
