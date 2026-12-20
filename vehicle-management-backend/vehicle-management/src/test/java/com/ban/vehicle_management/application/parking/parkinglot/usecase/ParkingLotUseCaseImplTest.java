package com.ban.vehicle_management.application.parking.parkinglot.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.AdministrativeBoundaryPortOut;
import com.ban.vehicle_management.application.parking.location.port.out.ParkingLocationPortOut;
import com.ban.vehicle_management.application.parking.location.model.ParkingLocationSearchResult;
import com.ban.vehicle_management.application.parking.location.port.in.ParkingLocationFeaturePortIn;
import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.organization.model.result.ParkingLotAccessScope;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.GeocodingStatus;
import com.ban.vehicle_management.shared.enumeration.parking.AddressInputScheme;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ParkingLotUseCaseImplTest {

    @Mock
    private ParkingLotPortOut parkingLotPortOut;

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private OrganizationAccessGuard organizationAccessGuard;

    @Mock
    private ParkingLocationPortOut parkingLocationPortOut;

    @Mock
    private ParkingLocationFeaturePortIn featurePortIn;

    @Mock
    private AdministrativeBoundaryPortOut administrativeBoundaryPortOut;

    @Mock
    private AuditLogPortOut auditLogPortOut;

    @InjectMocks
    private ParkingLotUseCaseImpl parkingLotUseCase;

    @BeforeEach
    void setUp() {
        lenient().when(currentAccountPortIn.hasPermission("PARKING_LOT_UPDATE_ALL")).thenReturn(true);
        lenient().when(organizationAccessGuard.resolveOrganizationIdForParkingLotCreation(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(organizationAccessGuard.resolveParkingLotAccessScope())
                .thenReturn(ParkingLotAccessScope.unrestrictedScope());
    }

    @Test
    void employeeCannotRequestActivationWithOnlyReadPermission() {
        when(currentAccountPortIn.hasPermission("PARKING_LOT_UPDATE_ALL")).thenReturn(false);
        org.mockito.Mockito.doNothing().when(currentAccountPortIn).requirePermission("PARKING_LOT_READ_ALL");
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("Missing topology permission"))
                .when(currentAccountPortIn).requirePermission("PARKING_TOPOLOGY_CONFIGURE_ALL");
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> parkingLotUseCase.requestParkingLotActivation(UUID.randomUUID()));
        org.mockito.Mockito.verifyNoInteractions(parkingLotPortOut);
    }

    @Test
    void shouldRejectCrossOrganizationUpdateBeforeSaving() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existing = validParkingLot();
        existing.setParkingLotId(parkingLotId);
        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existing));
        doThrow(new AccessDeniedException("cross-organization access"))
                .when(organizationAccessGuard).ensureCanManageParkingLot(existing);

        assertThrows(
                AccessDeniedException.class,
                () -> parkingLotUseCase.updateParkingLot(parkingLotId, validParkingLot())
        );
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }
    @Test
    void shouldCreateParkingLotWhenValid() {
        ParkingLot request = validParkingLot();

        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ParkingLot createdParkingLot = parkingLotUseCase.createParkingLot(request);

        assertNotNull(createdParkingLot.getParkingLotId());
        assertEquals(
                IdentifierGenerationUtils.generateParkingLotCode(createdParkingLot.getParkingLotId()),
                createdParkingLot.getCode()
        );
        assertEquals(ParkingLotStatus.SETUP, createdParkingLot.getStatus());
    }

    @Test
    void shouldRejectCreateWhenCodeAlreadyExists() {
        ParkingLot request = validParkingLot();

        when(parkingLotPortOut.existsByOrganizationIdAndCode(any(UUID.class), any(String.class))).thenReturn(true);

        assertThrows(ConflictException.class, () -> parkingLotUseCase.createParkingLot(request));
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }

    @Test
    void shouldReturnParkingLotById() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));

        ParkingLot result = parkingLotUseCase.getParkingLotById(parkingLotId);

        assertEquals(parkingLotId, result.getParkingLotId());
    }

    @Test
    void shouldThrowWhenParkingLotDoesNotExist() {
        UUID parkingLotId = UUID.randomUUID();

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> parkingLotUseCase.getParkingLotById(parkingLotId));
    }

    @Test
    void shouldReturnFilteredParkingLotsWithTrimmedKeyword() {
        when(parkingLotPortOut.findAll(ParkingLotStatus.ACTIVE, "HCMUTE", null, null))
                .thenReturn(List.of(new ParkingLot(), new ParkingLot()));

        List<ParkingLot> parkingLots = parkingLotUseCase.getParkingLots(
                ParkingLotStatus.ACTIVE,
                " HCMUTE "
        );

        assertEquals(2, parkingLots.size());
        verify(parkingLotPortOut).findAll(ParkingLotStatus.ACTIVE, "HCMUTE", null, null);
    }

    @Test
    void shouldReturnNoParkingLotsWhenManagerHasNoAssignedScope() {
        when(organizationAccessGuard.resolveParkingLotAccessScope())
                .thenReturn(new ParkingLotAccessScope(false, java.util.Set.of(), java.util.Set.of()));
        when(parkingLotPortOut.findAll(ParkingLotStatus.ACTIVE, null, null, java.util.Set.of()))
                .thenReturn(List.of());

        List<ParkingLot> parkingLots = parkingLotUseCase.getParkingLots(ParkingLotStatus.ACTIVE, null);

        assertEquals(List.of(), parkingLots);
        verify(parkingLotPortOut).findAll(ParkingLotStatus.ACTIVE, null, null, java.util.Set.of());
    }

    @Test
    void shouldUpdateParkingLotWhenValid() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setStatus(ParkingLotStatus.MAINTENANCE);

        ParkingLot request = new ParkingLot();
        request.setCode(" hcmute-main ");
        request.setName(" Bai xe HCMUTE Main ");
        request.setAddressDisplay(" Dia chi moi ");
        request.setTotalCapacity(1200);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ParkingLot updatedParkingLot = parkingLotUseCase.updateParkingLot(parkingLotId, request);

        assertEquals("HCMUTE", updatedParkingLot.getCode());
        assertEquals("Bai xe HCMUTE Main", updatedParkingLot.getName());
        assertEquals("Dia chi moi", updatedParkingLot.getAddressDisplay());
        assertEquals(1200, updatedParkingLot.getTotalCapacity());
        assertEquals(ParkingLotStatus.MAINTENANCE, updatedParkingLot.getStatus());
    }

    @Test
    void shouldCloseParkingLotOnDelete() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setStatus(ParkingLotStatus.ACTIVE);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        parkingLotUseCase.deleteParkingLot(parkingLotId);

        assertEquals(ParkingLotStatus.CLOSED, existingParkingLot.getStatus());
        verify(parkingLotPortOut).save(existingParkingLot);
    }

    @Test
    void shouldDoNothingWhenDeletingClosedParkingLot() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setStatus(ParkingLotStatus.CLOSED);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));

        parkingLotUseCase.deleteParkingLot(parkingLotId);

        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }

    @Test
    void shouldKeepLotInSetupWhenPublishedPricesAreMissing() {
        assertActivationBlocked(
                new ParkingLotActivationReadiness(false, true, true, true, true, true, true, true),
                "giá đang hiệu lực");
    }

    @Test
    void shouldKeepLotInSetupWhenSpaceLayoutIsUnpublished() {
        assertActivationBlocked(
                new ParkingLotActivationReadiness(true, true, true, true, true, false, true, true),
                "sơ đồ");
    }

    private void assertActivationBlocked(ParkingLotActivationReadiness readiness, String missingItem) {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot lot = validParkingLot();
        lot.setParkingLotId(parkingLotId);
        lot.setStatus(ParkingLotStatus.SETUP);
        lot.setAddressDisplay("So 1 Vo Van Ngan");
        lot.setCurrentWardCode("00001");
        lot.setLatitude(BigDecimal.valueOf(10.85));
        lot.setLongitude(BigDecimal.valueOf(106.77));
        lot.setGeocodingStatus(GeocodingStatus.RESOLVED);
        when(parkingLotPortOut.findByIdForUpdate(parkingLotId)).thenReturn(Optional.of(lot));
        when(parkingLotPortOut.getActivationReadiness(parkingLotId)).thenReturn(readiness);
        when(administrativeBoundaryPortOut.findCurrentWardCodes(lot.getLatitude(), lot.getLongitude()))
                .thenReturn(List.of("00001"));

        ConflictException failure = assertThrows(ConflictException.class,
                () -> parkingLotUseCase.activateParkingLot(parkingLotId));

        assertTrue(failure.getMessage().contains(missingItem));
        assertEquals(ParkingLotStatus.SETUP, lot.getStatus());
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }

    @Test
    void shouldAllowPartnerAdminToActivateParkingLotWithoutPriorManagerRequest() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setStatus(ParkingLotStatus.SETUP);
        existingParkingLot.setAddressDisplay("So 1 Vo Van Ngan");
        existingParkingLot.setCurrentWardCode("00001");
        existingParkingLot.setLatitude(BigDecimal.valueOf(10.85));
        existingParkingLot.setLongitude(BigDecimal.valueOf(106.77));
        existingParkingLot.setGeocodingStatus(GeocodingStatus.RESOLVED);

        when(parkingLotPortOut.findByIdForUpdate(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.getActivationReadiness(parkingLotId)).thenReturn(new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(true, true, true, true, true, true));
        when(administrativeBoundaryPortOut.findCurrentWardCodes(
                existingParkingLot.getLatitude(),
                existingParkingLot.getLongitude()
        )).thenReturn(List.of("00001"));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ParkingLot activatedParkingLot = parkingLotUseCase.activateParkingLot(parkingLotId);

        assertEquals(ParkingLotStatus.ACTIVE, activatedParkingLot.getStatus());
    }

    @Test
    void shouldMarkParkingLotMaintenance() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ParkingLot parkingLot = parkingLotUseCase.markParkingLotMaintenance(parkingLotId);

        assertEquals(ParkingLotStatus.MAINTENANCE, parkingLot.getStatus());
    }

    @Test
    void shouldCloseParkingLot() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ParkingLot parkingLot = parkingLotUseCase.closeParkingLot(parkingLotId);

        assertEquals(ParkingLotStatus.CLOSED, parkingLot.getStatus());
    }

    @Test
    void shouldResolveLegacyAddressToCurrentWardAndKeepLegacyWard() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setAddressInputScheme(AddressInputScheme.LEGACY);
        existingParkingLot.setAddressDisplay("Phường 5, Quận 3, TP. Hồ Chí Minh");
        existingParkingLot.setLegacyWardCode("27145");
        existingParkingLot.setStatus(ParkingLotStatus.SETUP);
        existingParkingLot.setGeocodingStatus(GeocodingStatus.NOT_REQUESTED);
        BigDecimal latitude = new BigDecimal("10.776889");
        BigDecimal longitude = new BigDecimal("106.700806");

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLocationPortOut.search(existingParkingLot.getAddressDisplay())).thenReturn(List.of(
                new ParkingLocationSearchResult(existingParkingLot.getAddressDisplay(), latitude, longitude)
        ));
        when(administrativeBoundaryPortOut.findCurrentWardCodes(latitude, longitude))
                .thenReturn(List.of("26734"));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());

        ParkingLot resolved = parkingLotUseCase.geocodeParkingLot(parkingLotId);

        assertEquals("27145", resolved.getLegacyWardCode());
        assertEquals("26734", resolved.getCurrentWardCode());
        assertEquals(GeocodingStatus.RESOLVED, resolved.getGeocodingStatus());
        assertNotNull(resolved.getGeocodedAt());
        verify(auditLogPortOut).save(any());
    }

    @Test
    void shouldSetManualConfirmedOnlyThroughConfirmationUseCase() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setAddressDisplay("Số 1 Võ Văn Ngân, TP. Hồ Chí Minh");
        existingParkingLot.setAddressInputScheme(AddressInputScheme.CURRENT);
        existingParkingLot.setStatus(ParkingLotStatus.SETUP);
        existingParkingLot.setGeocodingStatus(GeocodingStatus.NEEDS_REVIEW);
        BigDecimal latitude = new BigDecimal("10.850000");
        BigDecimal longitude = new BigDecimal("106.771000");

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(administrativeBoundaryPortOut.findCurrentWardCodes(latitude, longitude))
                .thenReturn(List.of("26824"));
        when(parkingLotPortOut.save(any(ParkingLot.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());

        ParkingLot confirmed = parkingLotUseCase.confirmParkingLotLocation(
                parkingLotId,
                latitude,
                longitude
        );

        assertEquals("26824", confirmed.getCurrentWardCode());
        assertEquals(GeocodingStatus.MANUAL_CONFIRMED, confirmed.getGeocodingStatus());
        assertNotNull(confirmed.getGeocodedAt());
        verify(auditLogPortOut).save(any());
    }

    @Test
    void shouldRejectActivationWhenLocationNeedsReview() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot parkingLot = validParkingLot();
        parkingLot.setParkingLotId(parkingLotId);
        parkingLot.setStatus(ParkingLotStatus.SETUP);
        parkingLot.setActivationRequestedAt(Instant.now());
        parkingLot.setAddressDisplay("Số 1 Võ Văn Ngân");
        parkingLot.setCurrentWardCode("26824");
        parkingLot.setLatitude(new BigDecimal("10.850000"));
        parkingLot.setLongitude(new BigDecimal("106.771000"));
        parkingLot.setGeocodingStatus(GeocodingStatus.NEEDS_REVIEW);

        when(parkingLotPortOut.findByIdForUpdate(parkingLotId)).thenReturn(Optional.of(parkingLot));
        when(parkingLotPortOut.getActivationReadiness(parkingLotId)).thenReturn(new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(true, true, true, true, true, true));

        assertThrows(ConflictException.class, () -> parkingLotUseCase.activateParkingLot(parkingLotId));
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }

    @Test
    void missingPublishedPricingMustBlockActivationAndAppearInReadiness() {
        ParkingLot lot = validParkingLot();
        UUID id = UUID.randomUUID();
        lot.setParkingLotId(id);
        lot.setStatus(ParkingLotStatus.SETUP);
        when(parkingLotPortOut.findById(id)).thenReturn(Optional.of(lot));
        when(parkingLotPortOut.getActivationReadiness(id)).thenReturn(
                new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(false, true, true, true, true, true));
        when(parkingLotPortOut.findByIdForUpdate(id)).thenReturn(Optional.of(lot));
        var readiness = parkingLotUseCase.getActivationReadiness(id);
        org.junit.jupiter.api.Assertions.assertFalse(readiness.ready());
        org.junit.jupiter.api.Assertions.assertTrue(readiness.missingItems().stream().anyMatch(item -> item.contains("giá đang hiệu lực")));
        ConflictException error = assertThrows(ConflictException.class, () -> parkingLotUseCase.activateParkingLot(id));
        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("giá đang hiệu lực"));
        verify(parkingLotPortOut, never()).save(any());
    }

    @Test
    void assignedOperatorActivatesDirectlyAndClearsLegacyRequest() {
        UUID id = UUID.randomUUID();
        ParkingLot lot = validParkingLot();
        lot.setParkingLotId(id);
        lot.setStatus(ParkingLotStatus.SETUP);
        lot.setActivationRequestedAt(Instant.now());
        lot.setActivationRequestedBy(UUID.randomUUID());
        lot.setCurrentWardCode("00001");
        lot.setLatitude(BigDecimal.valueOf(10.85));
        lot.setLongitude(BigDecimal.valueOf(106.77));
        lot.setGeocodingStatus(GeocodingStatus.RESOLVED);
        when(currentAccountPortIn.hasPermission("PARKING_LOT_UPDATE_ALL")).thenReturn(false);
        when(parkingLotPortOut.findByIdForUpdate(id)).thenReturn(Optional.of(lot));
        when(parkingLotPortOut.getActivationReadiness(id)).thenReturn(new com.ban.vehicle_management.application.parking.parkinglot.model.result.ParkingLotActivationReadiness(true, true, true, true, true, true));
        when(administrativeBoundaryPortOut.findCurrentWardCodes(lot.getLatitude(), lot.getLongitude())).thenReturn(List.of("00001"));
        when(parkingLotPortOut.save(any())).thenAnswer(call -> call.getArgument(0));
        ParkingLot activated = parkingLotUseCase.requestParkingLotActivation(id);
        assertEquals(ParkingLotStatus.ACTIVE, activated.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(activated.getActivationRequestedAt());
        org.junit.jupiter.api.Assertions.assertNull(activated.getActivationRequestedBy());
        verify(currentAccountPortIn).requirePermission("PARKING_TOPOLOGY_CONFIGURE_ALL");
        verify(currentAccountPortIn, never()).requirePermission("PARKING_LOT_UPDATE_ALL");
        verify(organizationAccessGuard).ensureCanActivateParkingLot(lot);
    }

    @Test
    void deniedActivationScopeStopsBeforeReadinessOrSaving() {
        UUID id = UUID.randomUUID();
        ParkingLot lot = validParkingLot(); lot.setParkingLotId(id);
        when(parkingLotPortOut.findByIdForUpdate(id)).thenReturn(Optional.of(lot));
        doThrow(new AccessDeniedException("Outside assigned scope")).when(organizationAccessGuard).ensureCanActivateParkingLot(lot);
        assertThrows(AccessDeniedException.class, () -> parkingLotUseCase.activateParkingLot(id));
        verify(parkingLotPortOut, never()).getActivationReadiness(any());
        verify(parkingLotPortOut, never()).save(any());
    }

    private ParkingLot validParkingLot() {
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setOrganizationId(UUID.randomUUID());
        parkingLot.setCode("HCMUTE");
        parkingLot.setName("Bai xe HCMUTE");
        parkingLot.setAddressDisplay("So 1 Vo Van Ngan");
        parkingLot.setTotalCapacity(1000);
        return parkingLot;
    }

    @Test
    void shouldRejectDeleteWhenParkingLotHasActiveZones() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);
        existingParkingLot.setStatus(ParkingLotStatus.ACTIVE);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.hasActiveZones(parkingLotId)).thenReturn(true);

        assertThrows(ConflictException.class, () -> parkingLotUseCase.deleteParkingLot(parkingLotId));
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }

    @Test
    void shouldRejectCloseWhenParkingLotHasActiveZones() {
        UUID parkingLotId = UUID.randomUUID();
        ParkingLot existingParkingLot = validParkingLot();
        existingParkingLot.setParkingLotId(parkingLotId);

        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(existingParkingLot));
        when(parkingLotPortOut.hasActiveZones(parkingLotId)).thenReturn(true);

        assertThrows(ConflictException.class, () -> parkingLotUseCase.closeParkingLot(parkingLotId));
        verify(parkingLotPortOut, never()).save(any(ParkingLot.class));
    }
}
