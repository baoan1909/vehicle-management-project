package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.infrastructure.persistence.adapter.catalog.PartnerCatalogSeedPersistenceAdapter;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SubscriptionCapacityTopologyIT extends PostgresIntegrationTestSupport {
    private static final UUID CANONICAL_MOTORBIKE = UUID.fromString("40000000-0000-0000-0000-000000000002");
    @Autowired JdbcTemplate jdbc;
    @Autowired PartnerCatalogSeedPersistenceAdapter catalogSeed;

    private UUID organizationId;
    private UUID lotId;
    private UUID partnerMotorbike;
    private UUID partnerCar;
    private UUID subscriptionId;
    private UUID zoneId;

    @BeforeEach
    void fixture() {
        organizationId = UUID.randomUUID();
        jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?,'Capacity topology test','ACTIVE')",
                organizationId, "CT_" + organizationId);
        catalogSeed.copySharedCatalog(organizationId);
        jdbc.update("update catalog.vehicle_types set is_active=true,lifecycle_status='ACTIVE' where organization_id=?", organizationId);
        jdbc.update("update catalog.ticket_types set status='ACTIVE' where organization_id=?", organizationId);
        partnerMotorbike = type("MOTORBIKE");
        partnerCar = type("CAR");
        lotId = lot(organizationId);
        zoneId = zone(lotId, partnerMotorbike, "CAPACITY");
        UUID profileId = UUID.randomUUID(), customerId = UUID.randomUUID(), vehicleId = UUID.randomUUID();
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Capacity topology customer','ACTIVE')", profileId);
        jdbc.update("insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status) values (?,?,?,'REGISTERED','ACTIVE','APPROVED')",
                customerId, profileId, "CT_" + customerId);
        jdbc.update("insert into people.customer_vehicles(customer_vehicle_id,customer_id,vehicle_type_id,license_plate,status) values (?,?,?,?,'ACTIVE')",
                vehicleId, customerId, CANONICAL_MOTORBIKE, "T" + vehicleId.toString().replace("-", "").substring(0, 12));
        UUID ticketId = jdbc.queryForObject("select ticket_type_id from catalog.ticket_types where organization_id=? and code='MONTHLY'", UUID.class, organizationId);
        subscriptionId = UUID.randomUUID();
        jdbc.update("""
                insert into access_control.subscriptions(subscription_id,customer_id,customer_vehicle_id,ticket_type_id,parking_lot_id,
                    requested_effective_from,effective_from,effective_to,price,status,physical_card_requested,physical_card_status)
                values (?,?,?,?,?,?,?, ?,80000,'PENDING',false,'NOT_REQUESTED')
                """, subscriptionId, customerId, vehicleId, ticketId, lotId, LocalDate.now(), LocalDate.now(), LocalDate.now().plusDays(29));
    }

    @Test
    void partnerTypeCanReserveCapacityForItsCanonicalCustomerVehicle() {
        assertNotEquals(CANONICAL_MOTORBIKE, partnerMotorbike);
        UUID allocationId = allocate(zoneId, partnerMotorbike);
        assertEquals(partnerMotorbike, jdbc.queryForObject("select vehicle_type_id from parking.subscription_capacity_allocations where allocation_id=?", UUID.class, allocationId));
    }

    @Test
    void anotherCanonicalTypeIsRejectedEvenWhenTheZoneSupportsIt() {
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id) values (?,?)", zoneId, partnerCar);
        assertTopologyFailure(() -> allocate(zoneId, partnerCar));
    }

    @Test
    void aZoneInAnotherLotIsRejected() {
        UUID foreignZone = zone(lot(organizationId), partnerMotorbike, "CAPACITY");
        assertTopologyFailure(() -> allocate(foreignZone, partnerMotorbike));
    }

    @Test
    void anotherPartnersTypeCannotBeUsedEvenWithTheSameCanonicalType() {
        UUID otherOrganization = UUID.randomUUID();
        jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?,'Foreign capacity test','ACTIVE')",
                otherOrganization, "CT_" + otherOrganization);
        catalogSeed.copySharedCatalog(otherOrganization);
        UUID foreignType = jdbc.queryForObject("select vehicle_type_id from catalog.vehicle_types where organization_id=? and code='MOTORBIKE'", UUID.class, otherOrganization);
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id) values (?,?)", zoneId, foreignType);
        assertTopologyFailure(() -> allocate(zoneId, foreignType));
    }

    @Test
    void existingSelfCanonicalCatalogTypesRemainCompatible() {
        UUID canonicalOrganization = jdbc.queryForObject("select organization_id from catalog.vehicle_types where vehicle_type_id=?", UUID.class, CANONICAL_MOTORBIKE);
        UUID canonicalLot = lot(canonicalOrganization);
        UUID canonicalTicket = jdbc.queryForObject("select ticket_type_id from catalog.ticket_types where organization_id=? and code='MONTHLY'", UUID.class, canonicalOrganization);
        jdbc.update("update access_control.subscriptions set parking_lot_id=?,ticket_type_id=? where subscription_id=?", canonicalLot, canonicalTicket, subscriptionId);
        UUID canonicalZone = zone(canonicalLot, CANONICAL_MOTORBIKE, "CAPACITY");
        assertNotNull(allocate(canonicalZone, CANONICAL_MOTORBIKE));
    }

    @Test
    void anUnofferedPartnerTypeCannotUseCanonicalEquivalenceToBypassTheZone() {
        UUID otherType = UUID.randomUUID();
        jdbc.update("""
                insert into catalog.vehicle_types(vehicle_type_id,organization_id,canonical_vehicle_type_id,code,name,is_active,lifecycle_status)
                values (?,?,?,'MOTORBIKE_ALT','Unoffered motorcycle',true,'ACTIVE')
                """, otherType, organizationId, CANONICAL_MOTORBIKE);
        assertTopologyFailure(() -> allocate(zoneId, otherType));
    }

    @Test
    void aSpaceTrackedZoneCannotReceiveACapacityAllocation() {
        UUID spaceZone = zone(lotId, partnerMotorbike, "SPACE");
        assertTopologyFailure(() -> allocate(spaceZone, partnerMotorbike));
    }

    @Test
    void updatingAnAllocationStillChecksTheCanonicalType() {
        UUID allocationId = allocate(zoneId, partnerMotorbike);
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id) values (?,?)", zoneId, partnerCar);
        assertTopologyFailure(() -> jdbc.update("update parking.subscription_capacity_allocations set vehicle_type_id=? where allocation_id=?", partnerCar, allocationId));
    }

    private UUID type(String code) {
        return jdbc.queryForObject("select vehicle_type_id from catalog.vehicle_types where organization_id=? and code=?", UUID.class, organizationId, code);
    }

    private UUID lot(UUID organization) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into parking.parking_lots(parking_lot_id,organization_id,code,name,total_capacity,status) values (?,?,?,'Capacity lot',10,'SETUP')",
                id, organization, "CT_" + id.toString().substring(0, 8));
        return id;
    }

    private UUID zone(UUID lot, UUID vehicleType, String trackingMode) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into parking.zones(zone_id,parking_lot_id,vehicle_type_id,code,name,capacity,tracking_mode,status) values (?,?,?,?,'Capacity zone',10,?,'ACTIVE')",
                id, lot, vehicleType, "CT_" + id.toString().substring(0, 8), trackingMode);
        jdbc.update("insert into parking.zone_vehicle_types(zone_id,vehicle_type_id) values (?,?)", id, vehicleType);
        return id;
    }

    private UUID allocate(UUID zone, UUID vehicleType) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into parking.subscription_capacity_allocations(allocation_id,subscription_id,zone_id,vehicle_type_id,effective_from,effective_to,allocation_status,hold_expires_at)
                values (?,?,?,?,current_date,current_date+29,'HELD',now()+interval '48 hours')
                """, id, subscriptionId, zone, vehicleType);
        return id;
    }

    private void assertTopologyFailure(org.junit.jupiter.api.function.Executable action) {
        DataAccessException error = assertThrows(DataAccessException.class, action);
        assertTrue(error.getMostSpecificCause().getMessage().contains("Capacity allocation subscription, zone and vehicle type are incompatible"));
    }
}
