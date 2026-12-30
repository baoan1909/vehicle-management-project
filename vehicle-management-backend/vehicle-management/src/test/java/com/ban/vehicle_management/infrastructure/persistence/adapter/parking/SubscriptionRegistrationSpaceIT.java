package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.application.parking.allocation.SubscriptionParkingAllocationService;
import com.ban.vehicle_management.application.parking.allocation.SubscriptionRegistrationHoldService;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.infrastructure.persistence.adapter.catalog.PartnerCatalogSeedPersistenceAdapter;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class SubscriptionRegistrationSpaceIT extends PostgresIntegrationTestSupport {
    private static final UUID CANONICAL_TYPE = UUID.fromString("40000000-0000-0000-0000-000000000002");
    @Autowired JdbcTemplate jdbc;
    @Autowired PartnerCatalogSeedPersistenceAdapter catalogSeed;
    @Autowired SubscriptionParkingAllocationService allocationService;
    @Autowired SubscriptionRegistrationHoldService holdService;
    @Autowired com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.SubscriptionRepository subscriptions;
    @Autowired com.ban.vehicle_management.infrastructure.mapper.accesscontrol.SubscriptionPersistenceMapper subscriptionMapper;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut catalogAvailability;
    private UUID lotId;
    private UUID zoneId;
    private UUID typeId;
    private UUID ticketId;
    private UUID layoutVersionId;

    @BeforeEach
    void fixture() {
        UUID organizationId = UUID.randomUUID();
        jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?,'Registration space test','ACTIVE')",
                organizationId, "RS_" + organizationId);
        catalogSeed.copySharedCatalog(organizationId);
        typeId = jdbc.queryForObject("select vehicle_type_id from catalog.vehicle_types where organization_id=? and code='MOTORBIKE'", UUID.class, organizationId);
        ticketId = jdbc.queryForObject("select ticket_type_id from catalog.ticket_types where organization_id=? and code='MONTHLY'", UUID.class, organizationId);
        jdbc.update("update catalog.vehicle_types set is_active=true,lifecycle_status='ACTIVE' where vehicle_type_id=?", typeId);
        jdbc.update("update catalog.ticket_types set status='ACTIVE' where ticket_type_id=?", ticketId);
        lotId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_lots(parking_lot_id,organization_id,code,name,total_capacity,status) values (?,?,?,'Registration lot',20,'SETUP')",
                lotId, organizationId, "RS_" + lotId);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            catalogAvailability.setVehicleTypeEnabled(organizationId, lotId, typeId, true);
            catalogAvailability.setTicketTypeEnabled(organizationId, lotId, ticketId, true);
        });
        zoneId = UUID.randomUUID();
        jdbc.update("insert into parking.zones(zone_id,parking_lot_id,vehicle_type_id,code,name,capacity,tracking_mode,status) values (?,?,?,?,'Registration zone',0,'SPACE','ACTIVE')",
                zoneId, lotId, typeId, "RS_" + zoneId);
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id,configured_capacity,accepting_new) values (?,?,20,true)", zoneId, typeId);
        layoutVersionId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_layout_versions(layout_version_id,zone_id,version,status) values (?,?,1,'DRAFT')", layoutVersionId, zoneId);
    }

    @Test
    void twoCustomersSelectingTheSameSpaceCannotBothReserveIt() throws Exception {
        UUID space = space("A01");
        List<Boolean> outcomes = race(List.of(subscription(LocalDate.now()), subscription(LocalDate.now())), space);
        assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, heldCount());
    }

    @Test
    void simultaneousAutomaticRegistrationsUseDifferentAvailableSpaces() throws Exception {
        space("A01"); space("A02"); space("A03");
        List<Boolean> outcomes = race(List.of(subscription(LocalDate.now()), subscription(LocalDate.now()), subscription(LocalDate.now())), null);
        assertTrue(outcomes.stream().allMatch(Boolean::booleanValue));
        assertEquals(3, heldCount());
        assertEquals(3, jdbc.queryForObject("select count(distinct a.parking_space_id) from parking.parking_space_allocations a join parking.parking_spaces s using(parking_space_id) where s.zone_id=? and a.allocation_status='HELD'", Integer.class, zoneId));
        Subscription next = subscription(LocalDate.now());
        assertThrows(ConflictException.class, () -> hold(next, null));
        assertEquals(3, heldCount());
    }

    @Test
    void theSameSpaceCanServeNonOverlappingTicketPeriods() {
        UUID space = space("A01");
        assertTrue(hold(subscription(LocalDate.now()), space));
        assertTrue(hold(subscription(LocalDate.now().plusDays(30)), space));
        assertEquals(2, heldCount());
    }

    @Test
    void previewDoesNotReserveAndShowsAConcurrentHoldAsUnavailable() {
        UUID space = space("A01");
        Subscription first = subscription(LocalDate.now());
        var before = allocationService.previewRegistrationSpaces(first, typeId);
        assertTrue(before.spaceSelectionRequired());
        assertTrue(before.zones().getFirst().spaces().getFirst().selectable());
        assertEquals(0, heldCount());
        assertTrue(hold(first, space));
        var after = allocationService.previewRegistrationSpaces(subscription(LocalDate.now()), typeId);
        assertFalse(after.zones().getFirst().spaces().getFirst().selectable());
        assertEquals(1, heldCount());
    }

    @Test
    void databaseExclusionAlsoRejectsOverlappingReservationsWithoutApplicationLocks() {
        UUID space = space("A01");
        assertTrue(hold(subscription(LocalDate.now()), space));
        Subscription second = subscription(LocalDate.now());
        var error = assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update("""
                insert into parking.parking_space_allocations(allocation_id,subscription_id,parking_space_id,effective_from,effective_to,allocation_status,hold_expires_at)
                values (?,?,?,?,?,'HELD',now()+interval '2 hours')
                """, UUID.randomUUID(), second.getSubscriptionId(), space, second.getEffectiveFrom(), second.getEffectiveTo()));
        assertTrue(error.getMostSpecificCause().getMessage().contains("exclusion constraint"));
        assertEquals(1, heldCount());
    }

    @Test
    void openingTheFormAutoHoldsAnActualSpaceWithoutCreatingATicket() {
        space("A01"); space("A02");
        Subscription request = draft();
        UUID key = UUID.randomUUID();
        var result = holdService.hold(request, typeId, key, null, Instant.now().plusSeconds(300));
        assertNotNull(result.holdId());
        assertEquals("A01", result.selectedParkingSpaceCode());
        assertEquals(1, heldCount());
        assertNull(jdbc.queryForObject("select subscription_id from parking.parking_space_allocations where allocation_id=?", UUID.class, result.holdId()));
        assertEquals(0, jdbc.queryForObject("select count(*) from access_control.subscriptions where customer_id=?", Integer.class, request.getCustomerId()));
        var other = allocationService.previewRegistrationSpaces(draft(), typeId);
        assertFalse(other.zones().getFirst().spaces().getFirst().selectable());
        var repeated = holdService.hold(request, typeId, key, null, Instant.now().plusSeconds(300));
        assertEquals(result.holdId(), repeated.holdId());
        assertEquals(result.selectedParkingSpaceId(), repeated.selectedParkingSpaceId());
        assertEquals(1, heldCount());
    }

    @Test
    void anotherCustomersAutomaticSelectionSkipsTheFormHold() {
        space("A01"); space("A02");
        var first = holdService.hold(draft(), typeId, UUID.randomUUID(), null, Instant.now().plusSeconds(300));
        var second = holdService.hold(draft(), typeId, UUID.randomUUID(), null, Instant.now().plusSeconds(300));
        assertNotEquals(first.selectedParkingSpaceId(), second.selectedParkingSpaceId());
        assertEquals(2, heldCount());
    }

    @Test
    void concurrentDraftFormsCannotHoldTheSameSpace() throws Exception {
        UUID slot = space("A01");
        var results = race(List.of(draft(), draft()), slot, true);
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, heldCount());
    }

    @Test
    void releasingOrMovingAFormHoldMakesItsPreviousSpaceAvailable() {
        UUID firstSpace = space("A01"), secondSpace = space("A02");
        Subscription request = draft();
        UUID key = UUID.randomUUID();
        var first = holdService.hold(request, typeId, key, firstSpace, Instant.now().plusSeconds(300));
        var moved = holdService.hold(request, typeId, key, secondSpace, Instant.now().plusSeconds(300));
        assertEquals(first.holdId(), moved.holdId());
        assertEquals(secondSpace, moved.selectedParkingSpaceId());
        assertEquals("AVAILABLE", jdbc.queryForObject("select status from parking.parking_spaces where parking_space_id=?", String.class, firstSpace));
        holdService.release(request.getCustomerId(), moved.holdId());
        assertEquals(0, heldCount());
        assertEquals("AVAILABLE", jdbc.queryForObject("select status from parking.parking_spaces where parking_space_id=?", String.class, secondSpace));
    }

    @Test
    void expiredFormHoldsCanBeReclaimedByAnotherCustomer() {
        UUID slot = space("A01");
        var first = holdService.hold(draft(), typeId, UUID.randomUUID(), slot, Instant.now().plusSeconds(300));
        jdbc.update("update parking.parking_space_allocations set hold_expires_at=now()-interval '1 second' where allocation_id=?", first.holdId());
        var next = holdService.hold(draft(), typeId, UUID.randomUUID(), slot, Instant.now().plusSeconds(300));
        assertEquals(slot, next.selectedParkingSpaceId());
        assertEquals(1, heldCount());
    }

    @Test
    void otherCustomersCannotReleaseOrClaimAHoldAndFailedMovesKeepTheOriginalSpace() {
        UUID first = space("A01"), second = space("A02");
        Subscription owner = draft(), other = draft();
        UUID key = UUID.randomUUID();
        var held = holdService.hold(owner, typeId, key, first, Instant.now().plusSeconds(300));
        holdService.hold(other, typeId, UUID.randomUUID(), second, Instant.now().plusSeconds(300));
        assertThrows(com.ban.vehicle_management.shared.exception.NotFoundException.class, () -> holdService.release(other.getCustomerId(), held.holdId()));
        assertThrows(com.ban.vehicle_management.shared.exception.NotFoundException.class, () -> holdService.claim(other, held.holdId(), first, Instant.now().plusSeconds(300)));
        assertThrows(ConflictException.class, () -> holdService.hold(owner, typeId, key, second, Instant.now().plusSeconds(300)));
        assertEquals(first, jdbc.queryForObject("select parking_space_id from parking.parking_space_allocations where allocation_id=?", UUID.class, held.holdId()));
        assertEquals(2, heldCount());
    }

    @Test
    void submissionTransfersTheSameHoldRowToTheTicketWithoutReleasingTheSpace() {
        UUID slot = space("A01");
        Subscription request = draft();
        var held = holdService.hold(request, typeId, UUID.randomUUID(), slot, Instant.now().plusSeconds(300));
        request.setSubscriptionId(UUID.randomUUID());
        jdbc.update("insert into access_control.subscriptions(subscription_id,customer_id,customer_vehicle_id,ticket_type_id,parking_lot_id,requested_effective_from,effective_from,effective_to,price,status,physical_card_requested,physical_card_status) values (?,?,?,?,?,?,?,?,80000,'PENDING',false,'NOT_REQUESTED')",
                request.getSubscriptionId(), request.getCustomerId(), request.getCustomerVehicleId(), request.getTicketTypeId(), lotId,
                request.getEffectiveFrom(), request.getEffectiveFrom(), request.getEffectiveTo());
        holdService.claim(request, held.holdId(), slot, Instant.now().plusSeconds(7200));
        assertEquals(request.getSubscriptionId(), jdbc.queryForObject("select subscription_id from parking.parking_space_allocations where allocation_id=?", UUID.class, held.holdId()));
        assertNull(jdbc.queryForObject("select registration_request_id from parking.parking_space_allocations where allocation_id=?", UUID.class, held.holdId()));
        assertEquals(1, heldCount());
        holdService.release(request.getCustomerId(), held.holdId());
        assertEquals(1, heldCount());
        assertEquals("RESERVED", jdbc.queryForObject("select status from parking.parking_spaces where parking_space_id=?", String.class, slot));
    }

    @Test
    void concurrentRetriesAndRenewalsOfOneFormKeepOneHold() throws Exception {
        space("A01"); space("A02");
        Subscription request = draft();
        UUID key = UUID.randomUUID();
        UUID holdId;
        try (var executor = Executors.newFixedThreadPool(3)) {
            for (int round = 0; round < 2; round++) {
                CountDownLatch ready = new CountDownLatch(3), start = new CountDownLatch(1);
                var futures = new ArrayList<java.util.concurrent.Future<UUID>>();
                for (int i = 0; i < 3; i++) futures.add(executor.submit(() -> {
                    ready.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    return holdService.hold(request, typeId, key, null, Instant.now().plusSeconds(300)).holdId();
                }));
                assertTrue(ready.await(10, TimeUnit.SECONDS));
                start.countDown();
                holdId = futures.getFirst().get(20, TimeUnit.SECONDS);
                for (var future : futures) assertEquals(holdId, future.get(20, TimeUnit.SECONDS));
                assertEquals(1, heldCount());
            }
        }
    }

    private Subscription draft() {
        UUID profile = UUID.randomUUID(), customer = UUID.randomUUID(), vehicle = UUID.randomUUID();
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Draft customer','ACTIVE')", profile);
        jdbc.update("insert into iam.accounts(account_id,user_profile_id,username,email,role_id,status) values (?,?,?,?,(select role_id from iam.roles where code='CUSTOMER'),'ACTIVE')",
                UUID.randomUUID(), profile, "draft_" + customer, customer + "@draft.example.test");
        jdbc.update("insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','ACTIVE','APPROVED')", customer, profile, "DR_" + customer);
        jdbc.update("insert into people.customer_vehicles(customer_vehicle_id,customer_id,vehicle_type_id,license_plate,status) values (?,?,?,?,'ACTIVE')", vehicle, customer, CANONICAL_TYPE, "D" + vehicle.toString().replace("-", "").substring(0, 12));
        Subscription request = new Subscription();
        request.setCustomerId(customer); request.setCustomerVehicleId(vehicle); request.setTicketTypeId(ticketId);
        request.setParkingLotId(lotId); request.setEffectiveFrom(LocalDate.now()); request.setEffectiveTo(LocalDate.now().plusDays(29));
        return request;
    }

    private List<Boolean> race(List<Subscription> subscriptions, UUID space) throws Exception {
        return race(subscriptions, space, false);
    }

    private List<Boolean> race(List<Subscription> subscriptions, UUID space, boolean draft) throws Exception {
        CountDownLatch ready = new CountDownLatch(subscriptions.size());
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(subscriptions.size())) {
            var futures = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (Subscription subscription : subscriptions) futures.add(executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                try {
                    if (draft) return holdService.hold(subscription, typeId, UUID.randomUUID(), space, Instant.now().plusSeconds(300)).holdId() != null;
                    return hold(subscription, space);
                }
                catch (ConflictException expected) { return false; }
            }));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<Boolean> results = new ArrayList<>();
            for (var future : futures) results.add(future.get(20, TimeUnit.SECONDS));
            return results;
        }
    }

    private boolean hold(Subscription subscription, UUID space) {
        return Boolean.TRUE.equals(new TransactionTemplate(transactionManager).execute(status -> allocationService.holdForRegistration(
                subscription, typeId, space, Instant.now().plusSeconds(3600))));
    }

    private int heldCount() {
        return jdbc.queryForObject("select count(*) from parking.parking_space_allocations a join parking.parking_spaces s using(parking_space_id) where s.zone_id=? and a.allocation_status='HELD'", Integer.class, zoneId);
    }

    @Test
    void ticketLocationUsesItsCurrentAllocationAndKeepsCustomerScope() {
        UUID firstSpace = space("A-01"), futureSpace = space("B-02"), level = UUID.randomUUID();
        jdbc.update("insert into parking.parking_levels(parking_level_id,parking_lot_id,code,name,status) values (?,?,'GROUND','Tầng trệt','ACTIVE')", level, lotId);
        jdbc.update("update parking.zones set parking_level_id=? where zone_id=?", level, zoneId);
        Subscription subscription = subscription(LocalDate.now());
        assertTrue(hold(subscription, firstSpace));
        jdbc.update("update parking.parking_space_allocations set allocation_status='ACTIVE' where subscription_id=?", subscription.getSubscriptionId());
        jdbc.update("insert into parking.parking_space_allocations(parking_space_id,subscription_id,effective_from,effective_to,hold_expires_at,allocation_status) values (?,?,current_date+30,current_date+59,now()+interval '10 minutes','RELEASED')", futureSpace, subscription.getSubscriptionId());
        UUID customer = jdbc.queryForObject("select customer_id from access_control.subscriptions where subscription_id=?", UUID.class, subscription.getSubscriptionId());
        var locations = subscriptions.findParkingLocations(customer, List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now());
        assertEquals(1, locations.size());
        assertEquals(1, subscriptions.findParkingLocations(null, List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now()).size());
        subscriptionMapper.enrichParkingLocation(locations.getFirst(), subscription);
        assertEquals(firstSpace, subscription.getParkingLocation().parkingSpaceId());
        assertEquals("A-01", subscription.getParkingLocation().parkingSpaceCode());
        assertEquals("Tầng trệt", subscription.getParkingLocation().parkingLevelName());
        assertEquals("Registration zone", subscription.getParkingLocation().zoneName());
        assertTrue(subscriptions.findParkingLocations(UUID.randomUUID(), List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now()).isEmpty());
    }
    @Test
    void historicalTicketKeepsTheReleasedParkingLocation() {
        UUID parkedSpace = space("A-03");
        Subscription subscription = subscription(LocalDate.now().minusDays(60));
        jdbc.update("insert into parking.parking_space_allocations(parking_space_id,subscription_id,effective_from,effective_to,allocation_status) values (?,?,current_date-60,current_date-31,'RELEASED')", parkedSpace, subscription.getSubscriptionId());
        UUID customer = jdbc.queryForObject("select customer_id from access_control.subscriptions where subscription_id=?", UUID.class, subscription.getSubscriptionId());
        var location = subscriptions.findParkingLocations(customer, List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now()).getFirst();
        assertEquals("A-03", location.getParkingSpaceCode());
        assertNull(location.getParkingLevelName());
        jdbc.update("update parking.zones set tracking_mode='CAPACITY' where zone_id=?", zoneId);
        assertTrue(subscriptions.findParkingLocations(customer, List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now()).isEmpty());
    }
    @Test
    void capacityTicketWithoutAnAllocatedSpaceHasNoInventedLocation() {
        jdbc.update("update parking.zones set tracking_mode='CAPACITY' where zone_id=?", zoneId);
        Subscription subscription = subscription(LocalDate.now());
        UUID customer = jdbc.queryForObject("select customer_id from access_control.subscriptions where subscription_id=?", UUID.class, subscription.getSubscriptionId());
        assertTrue(subscriptions.findParkingLocations(customer, List.of(subscription.getSubscriptionId()), LocalDate.now(), Instant.now()).isEmpty());
    }
    private UUID space(String code) {
        UUID id = UUID.randomUUID();
        int x = jdbc.queryForObject("select count(*)*80 from parking.parking_spaces where zone_id=?", Integer.class, zoneId);
        jdbc.update("insert into parking.parking_spaces(parking_space_id,zone_id,code,status,vehicle_type_id,lifecycle_status,x,y,width,height,rotation) values (?,?,?,'AVAILABLE',?,'ACTIVE',?,0,60,35,0)",
                id, zoneId, code, typeId, x);
        jdbc.update("insert into parking.parking_space_layout_items(layout_item_id,layout_version_id,parking_space_id,code,vehicle_type_id,x,y,width,height,rotation) values (?,?,?,?,?,?,0,60,35,0)",
                UUID.randomUUID(), layoutVersionId, id, code, typeId, x);
        jdbc.update("update parking.parking_layout_versions set status='PUBLISHED' where layout_version_id=?", layoutVersionId);
        jdbc.update("update parking.zones set layout_status='PUBLISHED',layout_version=1,capacity=(select count(*) from parking.parking_space_layout_items where layout_version_id=?) where zone_id=?", layoutVersionId, zoneId);
        return id;
    }

    private Subscription subscription(LocalDate from) {
        UUID profile = UUID.randomUUID(), customer = UUID.randomUUID(), vehicle = UUID.randomUUID(), id = UUID.randomUUID();
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Registration customer','ACTIVE')", profile);
        jdbc.update("insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','ACTIVE','APPROVED')", customer, profile, "RS_" + customer);
        jdbc.update("insert into people.customer_vehicles(customer_vehicle_id,customer_id,vehicle_type_id,license_plate,status) values (?,?,?,?,'ACTIVE')", vehicle, customer, CANONICAL_TYPE, "T" + vehicle.toString().replace("-", "").substring(0, 12));
        jdbc.update("insert into access_control.subscriptions(subscription_id,customer_id,customer_vehicle_id,ticket_type_id,parking_lot_id,requested_effective_from,effective_from,effective_to,price,status,physical_card_requested,physical_card_status) values (?,?,?,?,?,?,?,?,80000,'PENDING',false,'NOT_REQUESTED')",
                id, customer, vehicle, ticketId, lotId, from, from, from.plusDays(29));
        Subscription subscription = new Subscription();
        subscription.setSubscriptionId(id);
        subscription.setParkingLotId(lotId);
        subscription.setEffectiveFrom(from);
        subscription.setEffectiveTo(from.plusDays(29));
        return subscription;
    }
}
