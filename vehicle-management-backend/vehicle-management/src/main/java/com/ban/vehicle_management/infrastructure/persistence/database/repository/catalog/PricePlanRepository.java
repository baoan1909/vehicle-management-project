package com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog;

import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.PricePlanEntity;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import java.time.LocalDate;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PricePlanRepository extends JpaRepository<PricePlanEntity, UUID>, JpaSpecificationExecutor<PricePlanEntity> {

    @Modifying
    @Query(value = """
            insert into catalog.price_plans
                (price_plan_id, organization_id, code, name, description, applies_to,
                 effective_from, effective_to, is_active, lifecycle_status, source_catalog_id, created_at, created_by)
            select gen_random_uuid(), :organizationId, source.code, source.name, source.description,
                   source.applies_to, source.effective_from, source.effective_to, false, 'DRAFT', source.price_plan_id, now(),
                   (select created_by from iam.organizations where organization_id = :organizationId)
            from catalog.price_plans source
            join iam.organizations template on template.organization_id = source.organization_id
            where template.code = 'COPARKING_INTERNAL'
            """, nativeQuery = true)
    int copyInternalCatalog(@Param("organizationId") UUID organizationId);

    boolean existsByCode(String code);

    boolean existsByCodeAndOrganizationId(String code, UUID organizationId);

    boolean existsByCodeAndPricePlanIdNot(String code, UUID pricePlanId);

    boolean existsByCodeAndOrganizationIdAndPricePlanIdNot(String code, UUID organizationId, UUID pricePlanId);

    @Query("""
            select count(pricePlan) > 0 from PricePlanEntity pricePlan
            where pricePlan.organizationId = :organizationId
              and pricePlan.isActive = true and pricePlan.appliesTo = :appliesTo
              and (:excludedPricePlanId is null or pricePlan.pricePlanId <> :excludedPricePlanId)
              and pricePlan.effectiveFrom <= :effectiveToBoundary
              and (pricePlan.effectiveTo is null or pricePlan.effectiveTo >= :effectiveFrom)
            """)
    boolean existsActiveOverlapInOrganization(UUID organizationId, PricePlanAppliesTo appliesTo,
            LocalDate effectiveFrom, LocalDate effectiveToBoundary, UUID excludedPricePlanId);

    @Query("""
            select count(pricePlan) > 0
            from PricePlanEntity pricePlan
            where pricePlan.isActive = true
              and pricePlan.appliesTo = :appliesTo
              and (:excludedPricePlanId is null or pricePlan.pricePlanId <> :excludedPricePlanId)
              and pricePlan.effectiveFrom <= :effectiveToBoundary
              and (pricePlan.effectiveTo is null or pricePlan.effectiveTo >= :effectiveFrom)
            """)
    boolean existsActiveOverlap(
            @Param("appliesTo") PricePlanAppliesTo appliesTo,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveToBoundary") LocalDate effectiveToBoundary,
            @Param("excludedPricePlanId") UUID excludedPricePlanId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PricePlanEntity item set item.isActive = false where item.organizationId in :organizationIds and item.isActive = true")
    int deactivateAllByOrganizationIds(@Param("organizationIds") Collection<UUID> organizationIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from PricePlanEntity item where item.pricePlanId = :id")
    Optional<PricePlanEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("select item.organizationId from PricePlanEntity item where item.pricePlanId = :id")
    Optional<UUID> findOrganizationIdById(@Param("id") UUID id);
}
