package com.ban.vehicle_management.infrastructure.persistence.database.repository.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.CardRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.SubscriptionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.billing.InvoiceRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.billing.PlatformFeeAssessmentRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.hardware.DeviceRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingLotRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ZoneRepository;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
class DashboardScopedRepositoryIT extends PostgresIntegrationTestSupport {

    @Autowired
    private InvoiceRepository invoiceRepository;
    @Autowired
    private PlatformFeeAssessmentRepository platformFeeAssessmentRepository;
    @Autowired
    private ParkingSessionRepository parkingSessionRepository;
    @Autowired
    private ParkingLotRepository parkingLotRepository;
    @Autowired
    private ZoneRepository zoneRepository;
    @Autowired
    private CardRepository cardRepository;
    @Autowired
    private SubscriptionRepository subscriptionRepository;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @Transactional(readOnly = true)
    void scopedDashboardQueriesExecuteOnPostgres() {
        Set<UUID> parkingLotIds = Set.of(UUID.randomUUID());
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-02T00:00:00Z");

        assertEquals(0, invoiceRepository.sumPaidRevenueForParkingLots(from, to, parkingLotIds)
                .compareTo(BigDecimal.ZERO));
        assertEquals(0, platformFeeAssessmentRepository.sumAppliedFeeForParkingLots(from, to, parkingLotIds)
                .compareTo(BigDecimal.ZERO));
        assertEquals(0, parkingSessionRepository.countDashboardCheckInsForParkingLots(from, to, parkingLotIds));
        assertEquals(0, parkingSessionRepository.countDashboardCheckOutsForParkingLots(from, to, parkingLotIds));
        assertEquals(0, parkingSessionRepository.countDashboardParkingAtForParkingLots(to, parkingLotIds));
        assertNotNull(parkingSessionRepository.findDashboardVehicleTypeCountsForParkingLots(
                from, to, parkingLotIds));
        assertEquals(0, zoneRepository.sumDashboardActiveCapacityForParkingLots(parkingLotIds));
        assertNotNull(cardRepository.getDashboardStatusCountsForParkingLots(parkingLotIds));
        assertEquals(0, subscriptionRepository.countDashboardNewCustomersForParkingLots(
                from, to, parkingLotIds));
        assertNotNull(deviceRepository.findDashboardStatusCountsForParkingLots(parkingLotIds));
        assertNotNull(parkingLotRepository.findDashboardMetrics(parkingLotIds, to));
    }

    @Test
    @Transactional
    void scopedDashboardCountsOnlySelectedSessionsAndPaidRevenue() {
        UUID organizationId = UUID.randomUUID();
        jdbc.update("insert into iam.organizations (organization_id, code, name, status) values (?, ?, ?, 'ACTIVE')",
                organizationId, "QA-" + organizationId, "QA dashboard scope");
        UUID selectedLot = createLot(organizationId);
        UUID otherLot = createLot(organizationId);
        UUID typeId = jdbc.queryForObject(
                "select vehicle_type_id from catalog.vehicle_types order by vehicle_type_id limit 1", UUID.class);
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = from.plusSeconds(86400);
        Instant during = from.plusSeconds(3600);
        UUID closedSession = createSession(selectedLot, typeId, "59Q123456", from, during);
        UUID openSession = createSession(selectedLot, typeId, "59Q123457", during, null);
        UUID otherSession = createSession(otherLot, typeId, "59Q123458", from, during);
        UUID nextDaySession = createSession(selectedLot, typeId, "59Q123459", to, to.plusSeconds(60));

        createInvoice(selectedLot, closedSession, "PAID", during, 30000);
        createInvoice(selectedLot, openSession, "UNPAID", null, 45000);
        createInvoice(otherLot, otherSession, "PAID", during, 55000);
        createInvoice(selectedLot, nextDaySession, "PAID", to, 65000);
        createWalletTopUp(organizationId, during);

        Set<UUID> scope = Set.of(selectedLot);
        assertEquals(2, parkingSessionRepository.countDashboardCheckInsForParkingLots(from, to, scope));
        assertEquals(1, parkingSessionRepository.countDashboardCheckOutsForParkingLots(from, to, scope));
        assertEquals(1, parkingSessionRepository.countDashboardParkingAtForParkingLots(to, scope));
        assertEquals(0, BigDecimal.valueOf(30000)
                .compareTo(invoiceRepository.sumPaidRevenueForParkingLots(from, to, scope)));
    }

    private UUID createLot(UUID organizationId) {
        UUID lotId = UUID.randomUUID();
        jdbc.update("insert into parking.parking_lots (parking_lot_id, organization_id, code, name) values (?, ?, ?, ?)",
                lotId, organizationId, "QA-" + lotId, "QA dashboard lot");
        return lotId;
    }

    private UUID createSession(UUID lotId, UUID typeId, String plate, Instant checkIn, Instant checkOut) {
        UUID sessionId = UUID.randomUUID();
        jdbc.update("""
                insert into parking.parking_sessions (parking_session_id, vehicle_type_id, parking_lot_id,
                    license_plate_in, check_in_time, check_out_time, status)
                values (?, ?, ?, ?, ?, ?, ?)
                """, sessionId, typeId, lotId, plate, Timestamp.from(checkIn),
                checkOut == null ? null : Timestamp.from(checkOut), checkOut == null ? "OPEN" : "CLOSED");
        return sessionId;
    }

    private void createInvoice(UUID lotId, UUID sessionId, String status, Instant paidAt, int amount) {
        jdbc.update("""
                insert into billing.invoices (invoice_no, parking_lot_id, parking_session_id, amount, final_amount,
                    status, paid_at, purpose)
                values (?, ?, ?, ?, ?, ?, ?, 'PARKING_SESSION')
                """, "QA-" + UUID.randomUUID(), lotId, sessionId, amount, amount, status,
                paidAt == null ? null : Timestamp.from(paidAt));
    }

    private void createWalletTopUp(UUID organizationId, Instant completedAt) {
        UUID walletId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        jdbc.update("""
                insert into billing.wallets (wallet_id, owner_type, organization_id, available_balance)
                values (?, 'ORGANIZATION', ?, 75000)
                """, walletId, organizationId);
        jdbc.update("""
                insert into billing.wallet_topup_orders (topup_order_id, wallet_id, amount, status,
                    transaction_ref, expires_at, completed_at, idempotency_key)
                values (?, ?, 75000, 'COMPLETED', ?, ?, ?, ?)
                """, orderId, walletId, "QA-" + orderId, Timestamp.from(completedAt.plusSeconds(600)),
                Timestamp.from(completedAt), orderId.toString());
    }
}
