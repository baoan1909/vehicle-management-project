package com.ban.vehicle_management.infrastructure.persistence.database.repository.reference;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ParkingLotEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Fixed reference projections for identifiers from already authorized export rows. */
public interface DataExportReferenceRepository extends Repository<ParkingLotEntity, UUID> {
    interface ReferenceValue { UUID getId(); String getName(); }
    interface EffectiveFeeValue { UUID getId(); BigDecimal getFeeRate(); Instant getEffectiveFrom(); }

    @Query(value = """
        select parking_lot_id id, name from parking.parking_lots where parking_lot_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findParkingLotNameByParkingLotIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select card_type_id id, concat(code, ' • ', name) name from catalog.card_types where card_type_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findCardTypeNameByCardTypeIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select vehicle_type_id id, name from catalog.vehicle_types where vehicle_type_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findVehicleTypeNameByVehicleTypeIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select ticket_type_id id, name from catalog.ticket_types where ticket_type_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findTicketTypeNameByTicketTypeIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select price_plan_id id, name from catalog.price_plans where price_plan_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findPricePlanNameByPricePlanIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select price_plan_id id, code name from catalog.price_plans where price_plan_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findPricePlanCodeByPricePlanIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select price_plan_id id, is_active::text name from catalog.price_plans where price_plan_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findPlanIsActiveByPricePlanIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select price_plan_id id, effective_from::text name from catalog.price_plans where price_plan_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findPlanEffectiveFromByPricePlanIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select price_plan_id id, effective_to::text name from catalog.price_plans where price_plan_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findPlanEffectiveToByPricePlanIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select c.customer_id id, p.full_name name from people.customers c join people.user_profiles p on p.user_profile_id=c.user_profile_id where c.customer_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findCustomerNameByCustomerIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select customer_vehicle_id id, license_plate name from people.customer_vehicles where customer_vehicle_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findLicensePlateByCustomerVehicleIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select lane_id id, name from parking.lanes where lane_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findLaneNameByLaneIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select e.employee_id id, p.full_name name from people.employees e join people.user_profiles p on p.user_profile_id=e.user_profile_id where e.employee_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findEmployeeNameByEmployeeIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select shift_id id, shift_code name from operations.shifts where shift_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findShiftCodeByShiftIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select gate_id id, name from parking.gates where gate_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findGateNameByGateIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select organization_id id, name from iam.organizations where organization_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findOwnerNameByOrganizationIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select parking_level_id id, name from parking.parking_levels where parking_level_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findParkingLevelNameByParkingLevelIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select zone_id id, name from parking.zones where zone_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findZoneNameByZoneIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select zone_id id, parking_lot_id::text name from parking.zones where zone_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findParkingLotIdByZoneIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select g.gate_id id, z.parking_lot_id::text name from parking.gates g join parking.zones z on z.zone_id=g.zone_id where g.gate_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findParkingLotIdByGateIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select source_id id, title name from ai.knowledge_sources where source_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findSourceNameBySourceIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select distinct on (document_id) document_id id, concat(current_stage, ' • ', status, ' • ', progress_percent, '%') name from ai.knowledge_ingestion_jobs where document_id in (:ids) order by document_id, created_at desc, ingestion_job_id desc
        """, nativeQuery = true)
    List<ReferenceValue> findWorkflowStateByDocumentIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select document_id id, title name from ai.knowledge_documents where document_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findDocumentNameByDocumentIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select g.guide_id id, v.title name from notification.user_guides g left join notification.user_guide_versions v on v.guide_id=g.guide_id and v.version_number=g.current_version where g.guide_id in (:ids)
        """, nativeQuery = true)
    List<ReferenceValue> findGuideTitleByGuideIds(@Param("ids") Collection<UUID> ids);

    @Query(value = """
        select distinct on (platform_fee_type_id) platform_fee_type_id as id, fee_rate as "feeRate", effective_from as "effectiveFrom"
        from billing.platform_fee_rule_versions
        where platform_fee_type_id in (:ids) and status='ACTIVE'
          and effective_from <= current_timestamp and (effective_to is null or effective_to > current_timestamp)
        order by platform_fee_type_id, effective_from desc, version desc
        """, nativeQuery = true)
    List<EffectiveFeeValue> findEffectiveFeeVersions(@Param("ids") Collection<UUID> ids);
}
