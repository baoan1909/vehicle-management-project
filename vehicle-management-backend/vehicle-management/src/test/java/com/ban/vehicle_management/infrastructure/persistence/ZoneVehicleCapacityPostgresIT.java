package com.ban.vehicle_management.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.parking.zone.policy.ZoneVehicleCapacityPolicy;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ZoneVehicleCapacityPostgresIT extends PostgresIntegrationTestSupport {
    @Autowired JdbcTemplate jdbc;
    @Autowired ZonePortOut zones;
    @Autowired ZoneRepository repository;
    @Autowired com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingLotRepository lotRepository;
    @Autowired EntityManager entityManager;
    @Autowired com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut catalogAvailability;
    @Autowired com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionCapacityAllocationPortOut capacities;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut vehicleTypes;
    private UUID lotId, zoneId, car, bike;

    @BeforeEach
    void fixture() {
        car = UUID.fromString("40000000-0000-0000-0000-000000000003");
        bike = UUID.fromString("40000000-0000-0000-0000-000000000002");
        UUID organization = jdbc.queryForObject("select organization_id from catalog.vehicle_types where vehicle_type_id=?", UUID.class, car);
        lotId = UUID.randomUUID(); zoneId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_lots(parking_lot_id,organization_id,code,name,total_capacity,status) values (?,?,?,'Typed capacity',28,'SETUP')",
                lotId, organization, "VC_" + lotId);
        jdbc.update("insert into parking.zones(zone_id,parking_lot_id,vehicle_type_id,code,name,capacity,tracking_mode,status) values (?,?,?,?,'Typed zone',28,'CAPACITY','ACTIVE')",
                zoneId, lotId, car, "VC_" + zoneId);
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id,configured_capacity,accepting_new) values (?,?,14,true),(?,?,14,true)",
                zoneId, car, zoneId, bike);
    }

    @Test
    void configurationRoundTripsAndStoppingDoesNotDeleteMembershipOrQuota() {
        var zone = zones.findByIdForUpdate(zoneId).orElseThrow();
        assertEquals(14, zone.getVehicleTypeConfigurations().get(car).getConfiguredCapacity());
        var request = new com.ban.vehicle_management.domain.parking.zone.model.Zone();
        request.setVehicleTypeConfigurations(Map.of(bike, new com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration(14, 0, true, null)));
        Instant cutoff = Instant.now();
        new ZoneVehicleCapacityPolicy().configure(zone, request, cutoff);
        zones.save(zone);
        entityManager.flush(); entityManager.clear();
        var reloaded = zones.findById(zoneId).orElseThrow();
        assertEquals(2, reloaded.getVehicleTypeConfigurations().size());
        assertFalse(reloaded.getVehicleTypeConfigurations().get(car).getAcceptingNew());
        assertEquals(cutoff.toEpochMilli(), reloaded.getVehicleTypeConfigurations().get(car).getStoppedAt().toEpochMilli());
        assertEquals(28, reloaded.getCapacity());
        assertEquals(2, jdbc.queryForObject("select count(*) from parking.zone_vehicle_types where zone_id=?", Integer.class, zoneId));
        assertEquals(1, zones.findAll(lotId, car, null, null).size());
        assertEquals(0, repository.sumActiveCapacityByVehicleTypeIdAndParkingLotId(car, lotId));
        assertEquals(14, repository.sumActiveCapacityByVehicleTypeIdAndParkingLotId(bike, lotId));
        assertEquals(0, zones.getVehicleImpact(zoneId, car).getOpenSessions());
    }

    @Test
    void databaseRejectsNegativeOrImpossiblePerTypeCounts() {
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update(
                "update parking.zone_vehicle_types set configured_capacity=-1 where zone_id=? and vehicle_type_id=?", zoneId, car));
    }

    @Test
    void hundredConfiguredButFiftyPublishedMeansFiftyOperationalSpaces() {
        jdbc.update("update parking.zones set tracking_mode='SPACE',layout_status='PUBLISHED',layout_version=1,capacity=50 where zone_id=?", zoneId);
        jdbc.update("update parking.zone_vehicle_types set configured_capacity=100 where zone_id=? and vehicle_type_id=?", zoneId, car);
        UUID versionId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_layout_versions(layout_version_id,zone_id,version,status) values (?,?,1,'PUBLISHED')", versionId, zoneId);
        for (int i = 0; i < 50; i++) {
            UUID spaceId = UUID.randomUUID(); String code = "VC-" + i;
            jdbc.update("insert into parking.parking_spaces(parking_space_id,zone_id,code,vehicle_type_id,status,lifecycle_status,x,y,width,height,rotation) values (?,?,?,?,'AVAILABLE','ACTIVE',?,0,50,100,0)",
                    spaceId, zoneId, code, car, i * 62);
            jdbc.update("insert into parking.parking_space_layout_items(layout_item_id,layout_version_id,parking_space_id,code,vehicle_type_id,x,y,width,height,rotation) values (?,?,?,?,?,?,0,50,100,0)",
                    UUID.randomUUID(), versionId, spaceId, code, car, i * 62);
        }
        assertEquals(50, repository.sumActiveCapacityByVehicleTypeIdAndParkingLotId(car, lotId));
        assertEquals(0, repository.sumActiveCapacityByVehicleTypeIdAndParkingLotId(bike, lotId));
    }

    @Test
    void migrationIgnoresAnOldPublishedLayoutWhenTheZoneUsesCapacityTracking() throws Exception {
        UUID versionId = UUID.randomUUID(), spaceId = UUID.randomUUID();
        jdbc.update("update parking.zones set layout_status='PUBLISHED',layout_version=1 where zone_id=?", zoneId);
        jdbc.update("insert into parking.parking_layout_versions(layout_version_id,zone_id,version,status) values (?,?,1,'PUBLISHED')", versionId, zoneId);
        jdbc.update("insert into parking.parking_spaces(parking_space_id,zone_id,code,vehicle_type_id,status,lifecycle_status,x,y,width,height,rotation) values (?,?,'LEGACY-01',?,'AVAILABLE','ACTIVE',0,0,50,100,0)", spaceId, zoneId, car);
        jdbc.update("insert into parking.parking_space_layout_items(layout_item_id,layout_version_id,parking_space_id,code,vehicle_type_id,x,y,width,height,rotation) values (?,?,?,'LEGACY-01',?,0,0,50,100,0)", UUID.randomUUID(), versionId, spaceId, car);
        String migration;
        try (var stream = getClass().getResourceAsStream("/db/migration/V20261230090000__zone_vehicle_capacity_and_admission.sql")) {
            assertNotNull(stream);
            migration = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        int statementStart = migration.indexOf("WITH published_counts AS (");
        int statementEnd = migration.indexOf(';', statementStart);
        String backfill = migration.substring(statementStart, statementEnd);
        jdbc.update(backfill);
        assertEquals(14, jdbc.queryForObject("select configured_capacity from parking.zone_vehicle_types where zone_id=? and vehicle_type_id=?", Integer.class, zoneId, car));
        jdbc.update("update parking.zones set tracking_mode='SPACE' where zone_id=?", zoneId);
        jdbc.update(backfill);
        assertEquals(1, jdbc.queryForObject("select configured_capacity from parking.zone_vehicle_types where zone_id=? and vehicle_type_id=?", Integer.class, zoneId, car));
    }
    @Test
    void lotServiceStopRetainsItsRowAndReenableDoesNotLeaveAnActiveExclusion() {
        UUID organization = jdbc.queryForObject("select organization_id from parking.parking_lots where parking_lot_id=?", UUID.class, lotId);
        catalogAvailability.setVehicleTypeEnabled(organization, lotId, car, false);
        assertFalse(catalogAvailability.isVehicleTypeEnabled(lotId, car));
        assertTrue(catalogAvailability.findExcludedVehicleTypeIds(lotId).contains(car));
        assertTrue(catalogAvailability.findVehicleTypeStoppedAt(lotId, car).isPresent());
        catalogAvailability.setVehicleTypeEnabled(organization, lotId, car, true);
        assertTrue(catalogAvailability.isVehicleTypeEnabled(lotId, car));
        assertFalse(catalogAvailability.findExcludedVehicleTypeIds(lotId).contains(car));
        assertTrue(catalogAvailability.findVehicleTypeStoppedAt(lotId, car).isEmpty());
        assertTrue(lotRepository.hasEnabledPublishedVehicleTypes(lotId));
        assertEquals(1, jdbc.queryForObject("select count(*) from catalog.parking_lot_vehicle_type_exclusions where parking_lot_id=? and vehicle_type_id=?", Integer.class, lotId, car));
    }

    @Test
    void catalogStopLocksOnlyTheSelectedLotsZonesAndPreservesTheirQuota() {
        assertEquals(1, vehicleTypes.detachVehicleTypeFromZones(lotId, car));
        var zone = zones.findByIdForUpdate(zoneId).orElseThrow();
        assertEquals(2, zone.getVehicleTypeConfigurations().size());
        assertEquals(14, zone.getVehicleTypeConfigurations().get(car).getConfiguredCapacity());
        assertFalse(zone.getVehicleTypeConfigurations().get(car).getAcceptingNew());
        assertTrue(zone.getVehicleTypeConfigurations().get(bike).getAcceptingNew());
        assertEquals(com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE, zone.getStatus());
    }

    @Test
    void activationRequiresPricesForServingTypesAndHonorsReenabledRetainedRows() {
        UUID organization = jdbc.queryForObject("select organization_id from parking.parking_lots where parking_lot_id=?", UUID.class, lotId);
        UUID ticket = jdbc.queryForObject("select ticket_type_id from catalog.ticket_types where organization_id=? and code='MONTHLY'", UUID.class, organization);
        catalogAvailability.setVehicleTypeEnabled(organization, lotId, bike, true);
        catalogAvailability.setVehicleTypeEnabled(organization, lotId, car, false);
        catalogAvailability.setTicketTypeEnabled(organization, lotId, ticket, true);
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into catalog.price_plans(price_plan_id,code,name,applies_to,effective_from,is_active,organization_id,lifecycle_status) values (?,?,'Typed catalog plan','CUSTOMER',current_date-1,true,?,'ACTIVE')", plan, "VC_" + plan, organization);
        jdbc.update("insert into catalog.price_rules(price_rule_id,price_plan_id,vehicle_type_id,ticket_type_id,rule_name,base_price,unit,is_active,organization_id,parking_lot_id,lifecycle_status) values (?,?,?,?,'Typed bike price',100,'MONTH',true,?,?,'ACTIVE')", UUID.randomUUID(), plan, bike, ticket, organization, lotId);
        assertTrue(lotRepository.hasPublishedCatalogForActivation(lotId));
        catalogAvailability.setVehicleTypeEnabled(organization, lotId, car, true);
        assertTrue(lotRepository.hasEnabledPublishedVehicleTypes(lotId));
        assertFalse(lotRepository.hasPublishedCatalogForActivation(lotId));
    }

    @Test
    void renewalHoldReservesItsFuturePeriodAndConsumptionDoesNotDoubleCount() {
        UUID profile = UUID.randomUUID(), customer = UUID.randomUUID(), vehicle = UUID.randomUUID(), subscription = UUID.randomUUID();
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Renewal capacity test','ACTIVE')", profile);
        jdbc.update("insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','ACTIVE','APPROVED')", customer, profile, "VC_" + customer);
        jdbc.update("insert into people.customer_vehicles(customer_vehicle_id,customer_id,vehicle_type_id,license_plate,status) values (?,?,?,?,'ACTIVE')", vehicle, customer, car, "VC" + vehicle.toString().replace("-", "").substring(0, 10));
        var rule = jdbc.queryForMap("select price_rule_id,ticket_type_id from catalog.price_rules where vehicle_type_id=? and unit='MONTH' and ticket_type_id is not null limit 1", car);
        UUID ticket = (UUID) rule.get("ticket_type_id");
        jdbc.update("insert into access_control.subscriptions(subscription_id,customer_id,customer_vehicle_id,ticket_type_id,parking_lot_id,requested_effective_from,effective_from,effective_to,price,status,physical_card_requested,physical_card_status) values (?,?,?,?,?,current_date,current_date,current_date+29,100,'PENDING',false,'NOT_REQUESTED')",
                subscription, customer, vehicle, ticket, lotId);
        UUID allocation = UUID.randomUUID();
        jdbc.update("insert into parking.subscription_capacity_allocations(allocation_id,subscription_id,zone_id,vehicle_type_id,effective_from,effective_to,allocation_status,hold_expires_at) values (?,?,?,?,current_date,current_date+29,'HELD',now()+interval '1 hour')", allocation, subscription, zoneId, car);
        UUID invoice = UUID.randomUUID(), renewal = UUID.randomUUID();
        jdbc.update("insert into billing.invoices(invoice_id,invoice_no,customer_id,subscription_id,parking_lot_id,amount,discount_amount,final_amount,status,purpose,issued_at) values (?,?,?,?,?,100,0,100,'UNPAID','SUBSCRIPTION_RENEWAL',now())", invoice, "VC_" + invoice, customer, subscription, lotId);
        jdbc.update("insert into access_control.subscription_renewals(renewal_id,subscription_id,invoice_id,ticket_type_id,price_rule_id,period_quantity,effective_from,effective_to,ticket_amount,final_amount,status) values (?,?,?,?,?,1,current_date+30,current_date+59,100,100,'PENDING_PAYMENT')", renewal, subscription, invoice, ticket, rule.get("price_rule_id"));
        jdbc.update("insert into parking.subscription_renewal_holds(hold_id,renewal_id,zone_id,vehicle_type_id,effective_from,effective_to,established_at,expires_at,status) values (?,?,?,?,current_date+30,current_date+59,now(),now()+interval '15 minutes','HELD')", UUID.randomUUID(), renewal, zoneId, car);
        var from = jdbc.queryForObject("select current_date+30", java.time.LocalDate.class);
        var to = from.plusDays(29);
        assertEquals(1, capacities.maxConcurrentReservations(zoneId, car, from, to, null));
        assertEquals(0, capacities.maxConcurrentReservations(zoneId, bike, from, to, null));
        assertEquals(1, zones.getVehicleImpact(zoneId, car).getRenewalHolds());
        jdbc.update("update parking.subscription_renewal_holds set status='CONSUMED' where renewal_id=?", renewal);
        jdbc.update("update access_control.subscriptions set effective_to=current_date+59 where subscription_id=?", subscription);
        jdbc.update("update parking.subscription_capacity_allocations set effective_to=current_date+59 where allocation_id=?", allocation);
        assertEquals(1, capacities.maxConcurrentReservations(zoneId, car, from, to, null));
        assertEquals(1, capacities.maxConcurrentReservations(zoneId, car));
    }

    @Test
    void reconciliationReportsExecuteWithoutChangingData() throws java.io.IOException {
        String sql = java.nio.file.Files.readString(java.nio.file.Path.of("docs/vehicle-capacity-reconciliation.sql"));
        int statements = 0;
        for (String statement : sql.lines().filter(line -> !line.stripLeading().startsWith("--"))
                .collect(java.util.stream.Collectors.joining("\n")).split(";")) {
            if (statement.isBlank()) continue;
            jdbc.queryForList(statement); statements++;
        }
        assertEquals(4, statements);
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void lockingRechecksAServiceStopCommittedAfterCandidateWasRead() throws Exception {
        var template = new org.springframework.transaction.support.TransactionTemplate(transactions);
        var read = new java.util.concurrent.CountDownLatch(1);
        var stopped = new java.util.concurrent.CountDownLatch(1);
        var executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            var result = executor.submit(() -> template.execute(status -> {
                assertTrue(zones.findById(zoneId).orElseThrow().getVehicleTypeConfigurations().get(car).getAcceptingNew());
                read.countDown();
                try { assertTrue(stopped.await(10, java.util.concurrent.TimeUnit.SECONDS)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                return zones.findByIdForUpdate(zoneId).orElseThrow().getVehicleTypeConfigurations().get(car).getAcceptingNew();
            }));
            assertTrue(read.await(10, java.util.concurrent.TimeUnit.SECONDS));
            template.executeWithoutResult(status -> {
                var zone = zones.findByIdForUpdate(zoneId).orElseThrow();
                zone.getVehicleTypeConfigurations().get(car).setAcceptingNew(false);
                zone.getVehicleTypeConfigurations().get(car).setStoppedAt(Instant.now());
                zones.save(zone);
            });
            stopped.countDown();
            assertFalse(result.get(10, java.util.concurrent.TimeUnit.SECONDS));
        } finally {
            stopped.countDown(); executor.shutdownNow();
            jdbc.update("delete from parking.zone_vehicle_types where zone_id=?", zoneId);
            jdbc.update("delete from parking.zones where zone_id=?", zoneId);
            jdbc.update("delete from parking.parking_levels where parking_lot_id=?", lotId);
            jdbc.update("delete from parking.parking_lots where parking_lot_id=?", lotId);
        }
    }
}
