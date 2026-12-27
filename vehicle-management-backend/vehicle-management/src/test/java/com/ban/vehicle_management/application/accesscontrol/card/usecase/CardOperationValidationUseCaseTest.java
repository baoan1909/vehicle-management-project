package com.ban.vehicle_management.application.accesscontrol.card.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.application.accesscontrol.card.port.in.CardPortIn;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.application.people.customer.port.out.CustomerPortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkingsession.authorization.ParkingSessionAccessGuard;
import com.ban.vehicle_management.application.parking.parkingsession.service.ParkingCardValidationService;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class CardOperationValidationUseCaseTest {
    @Mock private CardPortIn cardPortIn;
    @Mock private SubscriptionPortOut subscriptionPortOut;
    @Mock private CustomerVehiclePortOut customerVehiclePortOut;
    @Mock private CustomerPortOut customerPortOut;
    @Mock private VehicleTypePortOut vehicleTypePortOut;
    @Mock private TicketTypePortOut ticketTypePortOut;
    @Mock private Clock clock;
    @Mock private ParkingLotPortOut parkingLotPortOut;
    @Mock private ParkingSessionAccessGuard parkingSessionAccessGuard;
    @Mock private ParkingCardValidationService cardValidationService;
    @InjectMocks private CardAdminQueryUseCaseImpl useCase;
    private final UUID lotId = UUID.randomUUID();
    private final String uid = UUID.randomUUID().toString();

    @ParameterizedTest
    @EnumSource(LaneDirection.class)
    void validationChecksTheActionAndScopeBeforeLookingUpCard(LaneDirection direction) {
        ParkingLot lot = stubLot();
        Card card = new Card();
        card.setCardId(UUID.randomUUID());
        when(cardValidationService.validateCard(lotId, uid, direction)).thenReturn(card);
        when(clock.instant()).thenReturn(Instant.parse("2026-12-26T00:00:00Z"));
        assertSame(card, useCase.validateForOperation(lotId, uid, direction).card());
        var order = inOrder(parkingSessionAccessGuard, cardValidationService);
        if (direction == LaneDirection.IN) order.verify(parkingSessionAccessGuard).ensureCanCheckIn();
        else order.verify(parkingSessionAccessGuard).ensureCanCheckOut();
        order.verify(parkingSessionAccessGuard).ensureCanOperateParkingLot(lot);
        order.verify(cardValidationService).validateCard(lotId, uid, direction);
    }

    @Test
    void missingActionPermissionCannotProbeCardOrLot() {
        doThrow(new AccessDeniedException("Denied")).when(parkingSessionAccessGuard).ensureCanCheckIn();
        assertThrows(AccessDeniedException.class, () -> useCase.validateForOperation(lotId, uid, LaneDirection.IN));
        verifyNoInteractions(parkingLotPortOut, cardValidationService);
    }

    @Test
    void inaccessibleLotCannotProbeCardMembership() {
        ParkingLot lot = stubLot();
        doThrow(new AccessDeniedException("Denied"))
                .when(parkingSessionAccessGuard).ensureCanOperateParkingLot(lot);
        assertThrows(AccessDeniedException.class, () -> useCase.validateForOperation(lotId, uid, LaneDirection.IN));
        verifyNoInteractions(cardValidationService);
    }

    @Test
    void closedLotCannotStartCapture() {
        ParkingLot lot = stubLot();
        lot.setStatus(ParkingLotStatus.CLOSED);
        assertThrows(ConflictException.class, () -> useCase.validateForOperation(lotId, uid, LaneDirection.IN));
        verifyNoInteractions(cardValidationService);
    }

    private ParkingLot stubLot() {
        ParkingLot lot = new ParkingLot();
        lot.setParkingLotId(lotId);
        lot.setStatus(ParkingLotStatus.ACTIVE);
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(lot));
        return lot;
    }
}
