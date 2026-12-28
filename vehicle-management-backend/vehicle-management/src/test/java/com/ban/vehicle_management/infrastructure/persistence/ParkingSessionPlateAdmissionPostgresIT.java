package com.ban.vehicle_management.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.application.parking.customerreservation.port.out.CustomerReservationPortOut;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.util.UUID;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class ParkingSessionPlateAdmissionPostgresIT extends PostgresIntegrationTestSupport {

    private static final String PLATE = "51A12345";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ParkingSessionPortOut sessions;
    @Autowired private CustomerReservationPortOut reservations;
    @Autowired private PlatformTransactionManager transactionManager;

    private final UUID lotId = UUID.randomUUID();
    private final UUID otherLotId = UUID.randomUUID();
    private final UUID zoneId = UUID.randomUUID();
    private final UUID otherZoneId = UUID.randomUUID();
    private final UUID otherLotZoneId = UUID.randomUUID();
    private UUID vehicleTypeId;

    @BeforeEach
    void setUp() {
        UUID organizationId = jdbc.queryForObject(
                "select organization_id from iam.organizations order by created_at limit 1", UUID.class);
        vehicleTypeId = jdbc.queryForObject(
                "select vehicle_type_id from catalog.vehicle_types order by code limit 1", UUID.class);
        for (UUID id : new UUID[] {lotId, otherLotId}) {
            jdbc.update("""
                    insert into parking.parking_lots(parking_lot_id, organization_id, code, name, status)
                    values (?, ?, ?, 'Plate admission test', 'SETUP')
                    """, id, organizationId, "PLATE-" + id);
        }
        insertZone(zoneId, lotId, "SPACE");
        insertZone(otherZoneId, lotId, "CAPACITY");
        insertZone(otherLotZoneId, otherLotId, "CAPACITY");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from parking.customer_reservations where parking_lot_id in (?, ?)", lotId, otherLotId);
        jdbc.update("delete from billing.invoices where parking_lot_id in (?, ?)", lotId, otherLotId);
        jdbc.update("delete from parking.parking_sessions where parking_lot_id in (?, ?)", lotId, otherLotId);
        jdbc.update("delete from parking.zones where parking_lot_id in (?, ?)", lotId, otherLotId);
        jdbc.update("delete from parking.parking_lots where parking_lot_id in (?, ?)", lotId, otherLotId);
    }

    @ParameterizedTest
    @EnumSource(ParkingSessionStatus.class)
    void shouldMatchOnlyOpenNormalizedPlatesInTheRequestedLot(ParkingSessionStatus status) {
        insertSession(lotId, zoneId, status.name());

        assertEquals(status == ParkingSessionStatus.OPEN,
                sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, PLATE));
        assertFalse(sessions.existsOpenByParkingLotIdAndLicensePlate(otherLotId, PLATE));
        assertFalse(sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, "51A99999"));
        assertEquals(status == ParkingSessionStatus.OPEN ? 1 : 0,
                sessions.findOpenByParkingLotIdAndLicensePlate(lotId, PLATE).size());
        assertTrue(sessions.findOpenByParkingLotIdAndLicensePlate(otherLotId, PLATE).isEmpty());
    }

    @Test
    void shouldScopeBothLookupQueriesToTheLotAndPreserveHistoricalDuplicateSessions() {
        insertSession(lotId, zoneId, "OPEN");
        insertSession(lotId, otherZoneId, "OPEN");
        insertSession(otherLotId, otherLotZoneId, "OPEN");
        Instant now = Instant.now();
        insertReservation(lotId, zoneId, "HELD", now.plusSeconds(3600));
        insertReservation(otherLotId, otherLotZoneId, "HELD", now.plusSeconds(3600));
        insertReservation(lotId, zoneId, "HELD", now.minusSeconds(60));
        insertReservation(lotId, zoneId, "PENDING_PAYMENT", now.plusSeconds(3600));

        assertEquals(2, sessions.findOpenByParkingLotIdAndLicensePlate(lotId, PLATE).size());
        assertEquals(1, sessions.findOpenByParkingLotIdAndLicensePlate(otherLotId, PLATE).size());
        assertEquals(1, reservations.findHeldByPlateAndLot(lotId, PLATE, now).size());
        assertEquals(1, reservations.findHeldByPlateAndLot(otherLotId, PLATE, now).size());
        assertTrue(reservations.findHeldByPlateAndLot(lotId, "51A99999", now).isEmpty());
        assertEquals(3L, jdbc.queryForObject(
                "select count(*) from parking.parking_sessions where parking_lot_id in (?, ?)",
                Long.class, lotId, otherLotId));
    }

    @Test
    void shouldSerializeSamePlateAcrossSpaceAndCapacityZonesUntilCommit() throws Exception {
        var firstInserted = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transaction().execute(status -> {
                sessions.lockCheckInPlate(lotId, PLATE);
                assertFalse(sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, PLATE));
                insertSession(lotId, zoneId, "OPEN");
                firstInserted.countDown();
                await(releaseFirst);
                return true;
            }));
            try {
                assertTrue(firstInserted.await(10, TimeUnit.SECONDS));
                var second = workers.submit(() -> transaction().execute(status -> {
                    secondStarted.countDown();
                    sessions.lockCheckInPlate(lotId, PLATE);
                    if (sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, PLATE)) {
                        return false;
                    }
                    insertSession(lotId, otherZoneId, "OPEN");
                    return true;
                }));
                assertTrue(secondStarted.await(10, TimeUnit.SECONDS));
                assertThrows(TimeoutException.class, () -> second.get(300, TimeUnit.MILLISECONDS));
                releaseFirst.countDown();

                assertTrue(first.get(10, TimeUnit.SECONDS));
                assertFalse(second.get(10, TimeUnit.SECONDS));
                assertEquals(1L, jdbc.queryForObject("""
                        select count(*) from parking.parking_sessions
                        where parking_lot_id = ? and license_plate_in_normalized = ? and status = 'OPEN'
                        """, Long.class, lotId, PLATE));
            } finally {
                releaseFirst.countDown();
            }
        }
    }

    @Test
    void shouldNotBlockTheSamePlateInAnotherLot() throws Exception {
        var locked = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transaction().execute(status -> {
                sessions.lockCheckInPlate(lotId, PLATE);
                locked.countDown();
                await(release);
                return true;
            }));
            try {
                assertTrue(locked.await(10, TimeUnit.SECONDS));
                var otherLot = workers.submit(() -> transaction().execute(status -> {
                    sessions.lockCheckInPlate(otherLotId, PLATE);
                    insertSession(otherLotId, otherLotZoneId, "OPEN");
                    return true;
                }));
                assertTrue(otherLot.get(10, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
            assertTrue(first.get(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldReleaseThePlateLockAndSessionAfterRollback() {
        transaction().executeWithoutResult(status -> {
            sessions.lockCheckInPlate(lotId, PLATE);
            insertSession(lotId, zoneId, "OPEN");
            status.setRollbackOnly();
        });
        transaction().executeWithoutResult(status -> {
            sessions.lockCheckInPlate(lotId, PLATE);
            assertFalse(sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, PLATE));
            insertSession(lotId, otherZoneId, "OPEN");
        });
        assertTrue(sessions.existsOpenByParkingLotIdAndLicensePlate(lotId, PLATE));
    }

    private TransactionTemplate transaction() {
        var template = new TransactionTemplate(transactionManager);
        template.setTimeout(15);
        return template;
    }

    private void insertZone(UUID id, UUID parkingLotId, String trackingMode) {
        jdbc.update("""
                insert into parking.zones(zone_id, parking_lot_id, code, name, capacity, status, tracking_mode)
                values (?, ?, ?, 'Plate admission zone', 10, 'ACTIVE', ?)
                """, id, parkingLotId, "Z-" + id, trackingMode);
    }

    private void insertSession(UUID parkingLotId, UUID parkingZoneId, String status) {
        jdbc.update("""
                insert into parking.parking_sessions(parking_session_id, parking_lot_id, zone_id,
                    vehicle_type_id, license_plate_in, check_in_time, status)
                values (?, ?, ?, ?, '51a-123.45', now(), ?)
                """, UUID.randomUUID(), parkingLotId, parkingZoneId, vehicleTypeId, status);
    }

    private void insertReservation(UUID parkingLotId, UUID parkingZoneId, String status, Instant deadline) {
        UUID id = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        jdbc.update("""
                insert into billing.invoices(invoice_id, invoice_no, parking_lot_id, amount, final_amount)
                values (?, ?, ?, 10000, 10000)
                """, invoiceId, "LOOKUP-" + invoiceId, parkingLotId);
        jdbc.update("""
                insert into parking.customer_reservations(reservation_id, parking_lot_id, zone_id,
                    vehicle_type_id, license_plate, qr_token, invoice_id, status, payment_hold_expires_at,
                    check_in_deadline, prepaid_amount, day_price, night_price, day_start, day_end)
                values (?, ?, ?, ?, ?, ?, ?, ?, now() + interval '15 minutes', ?,
                    10000, 10000, 10000, '06:00', '18:00')
                """, id, parkingLotId, parkingZoneId, vehicleTypeId, PLATE,
                id.toString().replace("-", "") + "LOOKUPTOKEN", invoiceId, status, Timestamp.from(deadline));
    }

    private void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}
