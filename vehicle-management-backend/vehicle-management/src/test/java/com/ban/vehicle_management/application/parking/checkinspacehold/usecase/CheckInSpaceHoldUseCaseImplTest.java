package com.ban.vehicle_management.application.parking.checkinspacehold.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.checkinspacehold.config.CheckInSpaceHoldProperties;
import com.ban.vehicle_management.application.parking.checkinspacehold.model.command.CreateCheckInSpaceHoldCommand;
import com.ban.vehicle_management.application.parking.checkinspacehold.port.out.CheckInSpaceHoldPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.model.result.CheckInPreviewResult;
import com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingSessionPortIn;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.parking.checkinspacehold.model.CheckInSpaceHold;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.shared.enumeration.parking.CheckInSpaceHoldStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class CheckInSpaceHoldUseCaseImplTest {

    @Mock private ParkingSessionPortIn parkingSessionPortIn;
    @Mock private CheckInSpaceHoldPortOut holdPortOut;
    @Mock private ParkingSpacePortOut spacePortOut;
    @Mock private CardPortOut cardPortOut;
    @Mock private CurrentAccountPortIn currentAccountPortIn;

    @Spy private CheckInSpaceHoldProperties properties = new CheckInSpaceHoldProperties();
    @InjectMocks private CheckInSpaceHoldUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        properties.setDuration(Duration.ofSeconds(120));
    }

    @Test
    void shouldCreateServerTimedHoldForFirstCompatibleVisitorSpace() {
        UUID requestId = UUID.randomUUID();
        UUID operatorId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        UUID laneId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        UUID spaceId = UUID.randomUUID();
        Card card = new Card();
        card.setCardId(cardId);
        ParkingSpace space = new ParkingSpace();
        space.setParkingSpaceId(spaceId);
        space.setZoneId(zoneId);
        space.setVehicleTypeId(vehicleTypeId);
        space.setCode("A-01");
        space.setStatus(ParkingSpaceStatus.AVAILABLE);
        CheckInPreviewResult preview = new CheckInPreviewResult(
                lotId, zoneId, vehicleTypeId, TrackingMode.SPACE, "VISITOR",
                null, null,
                3, 3, false, null,
                List.of(new CheckInPreviewResult.EligibleSpace(
                        spaceId, "A-01", ParkingSpaceStatus.AVAILABLE)));
        CreateCheckInSpaceHoldCommand command = new CreateCheckInSpaceHoldCommand(
                requestId, " RFID-001 ", laneId, vehicleTypeId, "59A-12345",
                null, null);
        Instant before = Instant.now();

        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(operatorId);
        when(holdPortOut.findByRequestId(requestId)).thenReturn(Optional.empty());
        when(parkingSessionPortIn.previewCheckIn(any())).thenReturn(preview);
        when(cardPortOut.findByUidForUpdate("RFID-001")).thenReturn(Optional.of(card));
        when(spacePortOut.findFirstVisitorAvailableForUpdate(eq(zoneId), eq(vehicleTypeId), any()))
                .thenReturn(Optional.of(space));
        when(holdPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(spacePortOut.findById(spaceId)).thenReturn(Optional.of(space));

        var result = useCase.create(command);

        Instant after = Instant.now();
        ArgumentCaptor<CheckInSpaceHold> holdCaptor = ArgumentCaptor.forClass(CheckInSpaceHold.class);
        verify(holdPortOut).save(holdCaptor.capture());
        CheckInSpaceHold saved = holdCaptor.getValue();
        verify(holdPortOut).lockTransactionKey("check-in-hold:request:" + requestId);
        verify(holdPortOut).lockTransactionKey("check-in-hold:plate:" + lotId + ":59A12345");
        assertTrue(result.created());
        assertEquals("A-01", result.parkingSpaceCode());
        assertEquals(CheckInSpaceHoldStatus.HELD, saved.getStatus());
        assertEquals(cardId, saved.getCardId());
        assertEquals(operatorId, saved.getOperatorAccountId());
        assertEquals("59A12345", saved.getLicensePlateNormalized());
        assertEquals(64, saved.getCredentialHash().length());
        assertNotEquals("RFID-001", saved.getCredentialHash());
        assertFalse(saved.getExpiresAt().isBefore(before.plusSeconds(120)));
        assertFalse(saved.getExpiresAt().isAfter(after.plusSeconds(120)));
    }

    @Test
    void shouldRejectRepeatedRequestIdOwnedByAnotherOperator() {
        UUID requestId = UUID.randomUUID();
        CheckInSpaceHold existing = new CheckInSpaceHold();
        existing.setOperatorAccountId(UUID.randomUUID());
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(holdPortOut.findByRequestId(requestId)).thenReturn(Optional.of(existing));

        assertThrows(AccessDeniedException.class, () -> useCase.create(new CreateCheckInSpaceHoldCommand(
                requestId, null, UUID.randomUUID(), UUID.randomUUID(), "59A12345", "QA-QR", null)));
        verifyNoInteractions(parkingSessionPortIn, cardPortOut, spacePortOut);
        verify(holdPortOut, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldHoldVisitorReservationSpaceForMatchingOrUnrestrictedVehicleType(boolean unrestricted) {
        ReservedFixture fixture = reservedFixture();
        if (unrestricted) fixture.space().setVehicleTypeId(null);
        when(holdPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(spacePortOut.findById(fixture.space().getParkingSpaceId()))
                .thenReturn(Optional.of(fixture.space()));

        var result = useCase.create(fixture.command());

        assertTrue(result.created());
        assertEquals(fixture.space().getParkingSpaceId(), result.parkingSpaceId());
        assertEquals(CheckInSpaceHoldStatus.HELD, result.status());
        verify(holdPortOut).existsHeldByParkingSpaceId(fixture.space().getParkingSpaceId());
        verify(cardPortOut).findByUidForUpdate("RFID-001");
    }

    @ParameterizedTest
    @ValueSource(strings = {"wrong-type", "wrong-zone", "inactive", "occupied", "held"})
    void shouldStillRejectIneligibleOrAlreadyHeldAllocatedSpace(String conflict) {
        ReservedFixture fixture = reservedFixture();
        switch (conflict) {
            case "wrong-type" -> fixture.space().setVehicleTypeId(UUID.randomUUID());
            case "wrong-zone" -> fixture.space().setZoneId(UUID.randomUUID());
            case "inactive" -> fixture.space().setLifecycleStatus("INACTIVE");
            case "occupied" -> fixture.space().setStatus(ParkingSpaceStatus.OCCUPIED);
            case "held" -> when(holdPortOut.existsHeldByParkingSpaceId(fixture.space().getParkingSpaceId()))
                    .thenReturn(true);
            default -> throw new IllegalArgumentException(conflict);
        }

        assertThrows(ConflictException.class, () -> useCase.create(fixture.command()));
        verify(holdPortOut, never()).save(any());
    }

    private ReservedFixture reservedFixture() {
        UUID zoneId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        ParkingSpace space = new ParkingSpace();
        space.setParkingSpaceId(UUID.randomUUID());
        space.setZoneId(zoneId);
        space.setCode("A-01");
        space.setVehicleTypeId(vehicleTypeId);
        space.setStatus(ParkingSpaceStatus.RESERVED);
        space.setLifecycleStatus("ACTIVE");
        CheckInPreviewResult preview = new CheckInPreviewResult(
                UUID.randomUUID(), zoneId, vehicleTypeId, TrackingMode.SPACE, "VISITOR",
                null, UUID.randomUUID(), 1, 0, false, space.getParkingSpaceId(),
                List.of(new CheckInPreviewResult.EligibleSpace(space.getParkingSpaceId(), "A-01", ParkingSpaceStatus.RESERVED)));
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(parkingSessionPortIn.previewCheckIn(any())).thenReturn(preview);
        Card card = new Card();
        card.setCardId(UUID.randomUUID());
        when(cardPortOut.findByUidForUpdate("RFID-001")).thenReturn(Optional.of(card));
        when(spacePortOut.findByIdForUpdate(space.getParkingSpaceId())).thenReturn(Optional.of(space));
        return new ReservedFixture(space, new CreateCheckInSpaceHoldCommand(
                UUID.randomUUID(), "RFID-001", UUID.randomUUID(), vehicleTypeId, "59A12345", null, "QA-RESERVATION"));
    }

    private record ReservedFixture(ParkingSpace space, CreateCheckInSpaceHoldCommand command) {}

    @Test
    void shouldRejectTemporaryHoldForAnAllocatedSubscription() {
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(parkingSessionPortIn.previewCheckIn(any())).thenReturn(new CheckInPreviewResult(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), TrackingMode.SPACE,
                "SUBSCRIPTION", UUID.randomUUID(), null, 1, 0, false, UUID.randomUUID(), List.of()));
        var command = new CreateCheckInSpaceHoldCommand(
                UUID.randomUUID(), null, UUID.randomUUID(), null, "59A12345", "QA-QR", null);

        assertThrows(BadRequestException.class, () -> useCase.create(command));

        verify(holdPortOut, never()).save(any());
        verifyNoInteractions(spacePortOut, cardPortOut);
    }

    @Test
    void shouldReturnOwnedHoldForRepeatedRequestIdWithoutAllocatingAgain() {
        UUID requestId = UUID.randomUUID();
        UUID operatorId = UUID.randomUUID();
        UUID spaceId = UUID.randomUUID();
        CheckInSpaceHold existing = new CheckInSpaceHold();
        existing.setHoldId(UUID.randomUUID());
        existing.setRequestId(requestId);
        existing.setParkingLotId(UUID.randomUUID());
        existing.setZoneId(UUID.randomUUID());
        existing.setParkingSpaceId(spaceId);
        existing.setCustomerType("VISITOR");
        existing.setOperatorAccountId(operatorId);
        existing.setStatus(CheckInSpaceHoldStatus.HELD);
        existing.setExpiresAt(Instant.now().plusSeconds(60));
        ParkingSpace space = new ParkingSpace();
        space.setParkingSpaceId(spaceId);
        space.setCode("A-02");

        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(operatorId);
        when(holdPortOut.findByRequestId(requestId)).thenReturn(Optional.of(existing));
        when(spacePortOut.findById(spaceId)).thenReturn(Optional.of(space));

        var result = useCase.create(new CreateCheckInSpaceHoldCommand(
                requestId, "RFID-002", UUID.randomUUID(), UUID.randomUUID(),
                "59A-67890", null, null));

        assertFalse(result.created());
        assertEquals(existing.getHoldId(), result.holdId());
        assertEquals("A-02", result.parkingSpaceCode());
        verifyNoInteractions(parkingSessionPortIn, cardPortOut);
    }
}
