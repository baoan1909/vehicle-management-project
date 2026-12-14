package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.PriceRuleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.VehicleTypeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingLotRepository;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerCatalogDraftPersistenceIT extends PostgresIntegrationTestSupport {
    @Autowired PartnerCatalogSeedPersistenceAdapter seed;
    @Autowired ParkingLotCatalogAvailabilityPersistenceAdapter availability;
    @Autowired VehicleTypeRepository vehicles;
    @Autowired PriceRuleRepository rules;
    @Autowired ParkingLotRepository lots;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PriceRuleApprovalPersistenceAdapter ruleApprovals;
    @Autowired PriceRulePersistenceAdapter ruleAdapter;
    @Autowired PricePlanPersistenceAdapter planAdapter;
    @Autowired VehicleTypePersistenceAdapter vehicleAdapter;
    @Autowired TicketTypePersistenceAdapter ticketAdapter;
    @Autowired CardTypePersistenceAdapter cardTypeAdapter;
    @Autowired VoucherPersistenceAdapter voucherAdapter;

    @Test
    void copiesOnlySharedCatalogAsDraftAndDoesNotReseed() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        for (String table : new String[]{"vehicle_types", "ticket_types", "price_plans"}) {
            long sourceCount = jdbc.queryForObject("select count(*) from catalog." + table
                    + " item join iam.organizations org using (organization_id) where org.code='COPARKING_INTERNAL'", Long.class);
            assertTrue(sourceCount > 0);
            assertEquals(sourceCount, count(table, organization));
            String state = table.equals("ticket_types") ? "status" : "lifecycle_status";
            assertEquals(0L, jdbc.queryForObject("select count(*) from catalog." + table
                    + " where organization_id=? and " + state + " <> 'DRAFT'", Long.class, organization));
        }
        assertEquals(0L, count("price_rules", organization));
        long before = count("price_plans", organization);
        UUID ticket = id("ticket_types", "ticket_type_id", organization, "MONTHLY");
        jdbc.update("update catalog.ticket_types set name='Partner edited draft' where ticket_type_id=?", ticket);
        seed.copySharedCatalog(organization);
        assertEquals(before, count("price_plans", organization));
        assertEquals("Partner edited draft", jdbc.queryForObject("select name from catalog.ticket_types where ticket_type_id=?", String.class, ticket));
        assertTrue(jdbc.queryForObject("select count(*) from audit.audit_logs where new_data ->> 'organization_id' = ?", Long.class, organization.toString()) > 0);
    }

    @Test
    void duplicateSourceTicketCodesDoNotMultiplyOrMislinkCopiedRules() {
        UUID internal = jdbc.queryForObject("select organization_id from iam.organizations where code='COPARKING_INTERNAL'", UUID.class);
        UUID duplicate = UUID.randomUUID();
        jdbc.update("insert into catalog.ticket_types(ticket_type_id, organization_id, code, name, duration_days, status) values (?,?,'MONTHLY','Old monthly',30,'INACTIVE')", duplicate, internal);
        UUID rule = UUID.randomUUID();
        jdbc.update("""
                insert into catalog.price_rules(price_rule_id,organization_id,price_plan_id,vehicle_type_id,ticket_type_id,
                    rule_name,base_price,unit,lost_card_fee,priority,is_active)
                select ?,organization_id,price_plan_id,vehicle_type_id,?,'Legacy monthly version',base_price,unit,lost_card_fee,priority,false
                from catalog.price_rules where organization_id=? and time_from is null limit 1
                """, rule, duplicate, internal);
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        UUID lot = createLot(organization, "Duplicate lineage lot");
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE', effective_from=current_date-1, effective_to=current_date+1 where organization_id=?", organization);
        assertTrue(rules.initializeDraftsFromInternalCatalog(organization, lot) > 0);
        assertEquals(1L, jdbc.queryForObject("""
                select count(*) from catalog.price_rules rule join catalog.ticket_types ticket using(ticket_type_id)
                where rule.organization_id=? and rule.source_catalog_id=? and ticket.source_catalog_id=?
                """, Long.class, organization, rule, duplicate));
    }

    @Test
    void priceRulesAndReadinessAreIsolatedBetweenTwoLots() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        UUID vehicle = id("vehicle_types", "vehicle_type_id", organization, "MOTORBIKE");
        UUID ticket = id("ticket_types", "ticket_type_id", organization, "DAILY");
        UUID lot = createLot(organization, "Draft test lot A");
        UUID secondLot = createLot(organization, "Draft test lot B");
        assertTrue(availability.findExcludedVehicleTypeIds(lot).contains(vehicle));
        assertFalse(availability.isVehicleTypeEnabled(lot, vehicle));
        assertFalse(lots.hasPublishedCatalogForActivation(lot));
        assertFalse(lots.hasEnabledPublishedVehicleTypes(lot));
        assertFalse(lots.hasEnabledPublishedTicketTypes(lot));
        assertTrue(rules.findActiveVisitorRuleByTimeInParkingLot(lot, vehicle, LocalDate.now(), LocalTime.NOON).isEmpty());
        jdbc.update("update catalog.vehicle_types set lifecycle_status='ACTIVE' where vehicle_type_id=?", vehicle);
        jdbc.update("update catalog.ticket_types set status='ACTIVE' where ticket_type_id=?", ticket);
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE', effective_from=current_date-1, effective_to=current_date+1 where organization_id=?", organization);
        availability.setVehicleTypeEnabled(organization, lot, vehicle, true);
        availability.setTicketTypeEnabled(organization, lot, ticket, true);
        assertTrue(lots.hasEnabledPublishedVehicleTypes(lot));
        assertTrue(lots.hasEnabledPublishedTicketTypes(lot));
        assertFalse(lots.hasEnabledPublishedVehicleTypes(secondLot));
        availability.setVehicleTypeEnabled(organization, secondLot, vehicle, true);
        availability.setTicketTypeEnabled(organization, secondLot, ticket, true);
        assertTrue(rules.initializeDraftsFromInternalCatalog(organization, lot) > 0);
        assertTrue(rules.initializeDraftsFromInternalCatalog(organization, secondLot) > 0);
        assertEquals(0, rules.initializeDraftsFromInternalCatalog(organization, lot));
        UUID canonical = jdbc.queryForObject("select canonical_vehicle_type_id from catalog.vehicle_types where vehicle_type_id=?", UUID.class, vehicle);
        assertTrue(availability.isVehicleTypeEnabled(lot, canonical));
        assertFalse(lots.hasPublishedCatalogForActivation(lot));
        jdbc.update("update catalog.price_rules set lifecycle_status='ACTIVE' where organization_id=? and parking_lot_id=? and vehicle_type_id=? and ticket_type_id=?", organization, lot, vehicle, ticket);
        assertTrue(lots.hasPublishedCatalogForActivation(lot));
        assertFalse(lots.hasPublishedCatalogForActivation(secondLot));
        assertTrue(rules.findActiveVisitorRuleByTimeInParkingLot(lot, vehicle, LocalDate.now(), LocalTime.NOON).isPresent());
        assertTrue(rules.findActiveVisitorRuleByTimeInParkingLot(secondLot, vehicle, LocalDate.now(), LocalTime.NOON).isEmpty());
        jdbc.update("update catalog.price_rules set lifecycle_status='INACTIVE' where organization_id=? and parking_lot_id=? and vehicle_type_id=? and time_from='20:00:00'", organization, lot, vehicle);
        assertFalse(lots.hasPublishedCatalogForActivation(lot));
        availability.setVehicleTypeEnabled(organization, lot, vehicle, false);
        assertFalse(lots.hasEnabledPublishedVehicleTypes(lot));
        assertTrue(lots.hasEnabledPublishedTicketTypes(lot));
        assertTrue(lots.hasEnabledPublishedVehicleTypes(secondLot));
        availability.setTicketTypeEnabled(organization, lot, ticket, false);
        assertFalse(lots.hasEnabledPublishedTicketTypes(lot));
    }

    @Test
    void defaultDatabaseInsertIsDraftAndLegacyDeactivationRemainsConsistent() {
        UUID organization = organization();
        UUID vehicle = UUID.randomUUID();
        jdbc.update("insert into catalog.vehicle_types(vehicle_type_id,organization_id,code,name) values (?,?,'CUSTOM','Custom')", vehicle, organization);
        assertEquals("DRAFT", jdbc.queryForObject("select lifecycle_status from catalog.vehicle_types where vehicle_type_id=?", String.class, vehicle));
        jdbc.update("update catalog.vehicle_types set lifecycle_status='ACTIVE' where vehicle_type_id=?", vehicle);
        assertEquals(Boolean.TRUE, jdbc.queryForObject("select is_active from catalog.vehicle_types where vehicle_type_id=?", Boolean.class, vehicle));
        jdbc.update("update catalog.vehicle_types set is_active=false where vehicle_type_id=?", vehicle);
        assertEquals("INACTIVE", jdbc.queryForObject("select lifecycle_status from catalog.vehicle_types where vehicle_type_id=?", String.class, vehicle));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentSeedRequestsCreateOneCompleteCatalog() throws Exception {
        UUID organization = organization();
        try (var workers = Executors.newFixedThreadPool(2)) {
            CountDownLatch start = new CountDownLatch(1);
            java.util.concurrent.Callable<Void> copy = () -> {
                start.await();
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> seed.copySharedCatalog(organization));
                return null;
            };
            var first = workers.submit(copy);
            var second = workers.submit(copy);
            start.countDown();
            first.get(30, java.util.concurrent.TimeUnit.SECONDS);
            second.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(0L, count("price_rules", organization));
            assertTrue(count("price_plans", organization) > 0);
        } finally {
            for (String table : new String[]{"price_rules", "price_plans", "ticket_types", "vehicle_types"}) {
                jdbc.update("delete from catalog." + table + " where organization_id=?", organization);
            }
            jdbc.update("delete from audit.audit_logs where new_data ->> 'organization_id' = ?", organization.toString());
            jdbc.update("delete from iam.organizations where organization_id=?", organization);
        }
    }

    @Test
    @Transactional(readOnly = true)
    void diagnosticManifestQueriesExecuteWithoutWriting() throws Exception {
        UUID internal = jdbc.queryForObject("select organization_id from iam.organizations where code=\'COPARKING_INTERNAL\'", UUID.class);
        String sql = java.nio.file.Files.readString(java.nio.file.Path.of("scripts/operations/partner-catalog-draft-dry-run.sql"))
                .replaceAll("(?m)^\\\\.*$", "")
                .replace("BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;", "")
                .replace("ROLLBACK;", "")
                .replace(":\'organization_id\'", "\'" + internal + "\'");
        for (String query : sql.split(";")) {
            if (!query.isBlank()) jdbc.queryForList(query);
        }
        for (String table : new String[]{"vehicle_types", "ticket_types", "price_plans"}) {
            String state = table.equals("ticket_types") ? "status" : "lifecycle_status";
            assertTrue(jdbc.queryForObject("select count(*) from catalog." + table + " where organization_id=? and " + state + "=\'ACTIVE\'", Long.class, internal) > 0);
        }
        assertTrue(count("price_rules", internal) > 0);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollbackAfterCopyLeavesNoPartialCatalogOrClaim() {
        UUID organization = organization();
        try {
            assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                seed.copySharedCatalog(organization);
                throw new IllegalStateException("Simulated failure after copying");
            }));
            for (String table : new String[]{"price_rules", "price_plans", "ticket_types", "vehicle_types"}) {
                assertEquals(0L, count(table, organization));
            }
            assertNull(jdbc.queryForObject("select catalog_seeded_at from iam.organizations where organization_id=?", java.time.OffsetDateTime.class, organization));
        } finally {
            jdbc.update("delete from iam.organizations where organization_id=?", organization);
        }
    }

    @Test
    void ruleTemplatesAreAvailableOnlyAfterPlansArePublishedAndEffective() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        UUID lot = createLot(organization, "Published plan prerequisite");
        assertEquals(0, rules.initializeDraftsFromInternalCatalog(organization, lot));
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE', effective_from=current_date+1, effective_to=current_date+2 where organization_id=?", organization);
        assertEquals(0, rules.initializeDraftsFromInternalCatalog(organization, lot));
        jdbc.update("update catalog.price_plans set effective_from=current_date-1 where organization_id=?", organization);
        assertTrue(rules.initializeDraftsFromInternalCatalog(organization, lot) > 0);
    }

    @Test
    void publishedPriceRuleGuideHasConsistentParentMetadataAfterMigration() {
        assertEquals(1L, jdbc.queryForObject("""
                select count(*) from notification.user_guides guide
                join notification.user_guide_versions version on version.guide_id=guide.guide_id
                    and version.version_number=guide.current_version
                where guide.code='PRICE_RULE_SETUP' and guide.status='PUBLISHED'
                    and guide.current_version=2 and version.published_at is not null
                """, Long.class));
    }

    @Test
    void approvalHistoryReturnsOnlyLatestRequestsForAuthorizedRuleIds() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE', effective_from=current_date-1, effective_to=current_date+1 where organization_id=?", organization);
        UUID lot = createLot(organization, "Approval storage lot");
        rules.initializeDraftsFromInternalCatalog(organization, lot);
        var ruleIds = jdbc.queryForList("select price_rule_id from catalog.price_rules where parking_lot_id=? order by price_rule_id", UUID.class, lot);
        assertTrue(ruleIds.size() >= 2);
        var old = approval(ruleIds.get(0), com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.REJECTED, java.time.Instant.now().minusSeconds(60));
        ruleApprovals.save(old);
        var pending = approval(ruleIds.get(0), com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.PENDING, java.time.Instant.now());
        ruleApprovals.save(pending);
        ruleApprovals.save(approval(ruleIds.get(1), com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.PENDING, java.time.Instant.now()));
        var visible = ruleApprovals.findLatestForRules(java.util.Set.of(ruleIds.get(0)));
        assertEquals(1, visible.size());
        assertEquals(pending.getApprovalRequestId(), visible.getFirst().getApprovalRequestId());
        assertEquals(com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.PENDING, visible.getFirst().getStatus());
        assertTrue(ruleApprovals.findLatestForRules(java.util.Set.of()).isEmpty());
    }

    @Test
    void scopeLookupDoesNotCacheRuleBeforeAcquiringLock() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE', effective_from=current_date-1, effective_to=current_date+1 where organization_id=?", organization);
        UUID lot = createLot(organization, "Rule lock refresh lot");
        rules.initializeDraftsFromInternalCatalog(organization, lot);
        UUID ruleId = jdbc.queryForObject("select price_rule_id from catalog.price_rules where parking_lot_id=? limit 1", UUID.class, lot);
        assertEquals(organization, ruleAdapter.findScopeById(ruleId).orElseThrow().organizationId());
        jdbc.update("update catalog.price_rules set base_price=123456 where price_rule_id=?", ruleId);
        assertEquals(new java.math.BigDecimal("123456.00"), ruleAdapter.findByIdForUpdate(ruleId).orElseThrow().getBasePrice());
    }

    @Test
    void catalogOwnerLookupsDoNotCacheDraftsBeforeTheLockedRead() {
        UUID organization = organization();
        seed.copySharedCatalog(organization);
        UUID plan = jdbc.queryForObject("select price_plan_id from catalog.price_plans where organization_id=? limit 1", UUID.class, organization);
        UUID vehicle = jdbc.queryForObject("select vehicle_type_id from catalog.vehicle_types where organization_id=? limit 1", UUID.class, organization);
        UUID ticket = jdbc.queryForObject("select ticket_type_id from catalog.ticket_types where organization_id=? limit 1", UUID.class, organization);
        assertEquals(organization, planAdapter.findOrganizationIdById(plan).orElseThrow());
        assertEquals(organization, vehicleAdapter.findOrganizationIdById(vehicle).orElseThrow());
        assertEquals(organization, ticketAdapter.findOrganizationIdById(ticket).orElseThrow());
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE' where price_plan_id=?", plan);
        jdbc.update("update catalog.vehicle_types set lifecycle_status='ACTIVE' where vehicle_type_id=?", vehicle);
        jdbc.update("update catalog.ticket_types set status='ACTIVE' where ticket_type_id=?", ticket);
        assertTrue(planAdapter.findByIdForUpdate(plan).orElseThrow().getIsActive());
        assertTrue(vehicleAdapter.findByIdForUpdate(vehicle).orElseThrow().getIsActive());
        assertEquals(com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus.ACTIVE,
                ticketAdapter.findByIdForUpdate(ticket).orElseThrow().getStatus());
    }

    @Test
    void globalCatalogLockQueriesReturnTheCurrentConfiguration() {
        UUID cardType = jdbc.queryForObject("select card_type_id from catalog.card_types limit 1", UUID.class);
        assertEquals(cardType, cardTypeAdapter.findByIdForUpdate(cardType).orElseThrow().getCardTypeId());
        UUID voucher = UUID.randomUUID();
        jdbc.update("insert into catalog.vouchers(voucher_id, code, name, scope_type, discount_type, discount_value, minimum_subscription_amount, max_redemptions_per_customer, valid_from, status) values (?, ?, 'Lock test', 'PLATFORM', 'FIXED_AMOUNT', 1000, 0, 1, now(), 'DRAFT')", voucher, "LOCK_" + voucher);
        assertEquals(voucher, voucherAdapter.findVoucherByIdForUpdate(voucher).orElseThrow().getVoucherId());
    }

    private com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest approval(UUID ruleId,
            com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus status, java.time.Instant createdAt) {
        var request = new com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest();
        request.setApprovalRequestId(UUID.randomUUID());
        request.setRequestType("PRICE_RULE_PUBLICATION");
        request.setTargetSchema("catalog");
        request.setTargetTable("price_rules");
        request.setTargetId(ruleId);
        request.setStatus(status);
        request.setCreatedAt(createdAt);
        request.setRequestData(java.util.Map.of());
        return request;
    }

    private UUID organization() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?, 'Draft integration test','ACTIVE')", id, "DRAFT_" + id);
        return id;
    }

    private UUID createLot(UUID organizationId, String name) {
        UUID lotId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_lots(parking_lot_id,organization_id,code,name,total_capacity,status) values (?,?,?,?,10,'SETUP')",
                lotId, organizationId, "DRAFT_" + lotId.toString().substring(0, 8), name);
        return lotId;
    }

    private long count(String table, UUID organization) {
        return jdbc.queryForObject("select count(*) from catalog." + table + " where organization_id=?", Long.class, organization);
    }

    private UUID id(String table, String idColumn, UUID organization, String code) {
        return jdbc.queryForObject("select " + idColumn + " from catalog." + table + " where organization_id=? and code=?", UUID.class, organization, code);
    }
}
