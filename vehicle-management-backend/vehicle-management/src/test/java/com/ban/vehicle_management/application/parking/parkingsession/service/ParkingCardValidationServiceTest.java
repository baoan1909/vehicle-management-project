package com.ban.vehicle_management.application.parking.parkingsession.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.catalog.cardtype.model.CardType;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ParkingCardValidationServiceTest {
    @Mock private CardPortOut cards;
    @Mock private CardTypePortOut cardTypes;
    @Mock private SubscriptionPortOut subscriptions;
    @Mock private ParkingSessionPortOut sessions;
    @Mock private Clock clock;
    @InjectMocks private ParkingCardValidationService service;
    private final UUID lotId = UUID.randomUUID();
    private final String uid = "2029a175-e3d0-4bfe-b883-07814ba5ce11";
    private Card card;

    @BeforeEach
    void setUp() {
        card = new Card();
        card.setCardId(UUID.randomUUID());
        card.setParkingLotId(lotId);
        card.setUid(uid);
        card.setCardTypeId(UUID.randomUUID());
        card.setStatus(CardStatus.AVAILABLE);
    }

    @Test
    void visitorCanBeValidatedRepeatedlyWithoutSelectingVehicleTypeOrChangingCard() {
        visitor();
        assertSame(card, service.validateCard(lotId, uid, LaneDirection.IN));
        assertSame(card, service.validateCard(lotId, uid, LaneDirection.IN));
        verify(cards, times(2)).findByUid(uid);
        verifyNoInteractions(subscriptions, sessions);
    }

    @Test
    void repeatedScanRechecksTheCurrentCardState() {
        visitor();
        service.validateCard(lotId, uid, LaneDirection.IN);
        card.setStatus(CardStatus.BLOCKED);
        assertTrue(assertThrows(ConflictException.class,
                () -> service.validateCard(lotId, uid, LaneDirection.IN)).getMessage().contains("khóa"));
        verify(cards, times(2)).findByUid(uid);
    }

    @Test
    void unknownCardIsDifferentFromCardAssignedToAnotherLot() {
        when(cards.findByUid(uid)).thenReturn(Optional.empty(), Optional.of(card));
        assertThrows(NotFoundException.class, () -> service.validateCard(lotId, uid, LaneDirection.IN));
        assertTrue(assertThrows(ConflictException.class,
                () -> service.validateCard(UUID.randomUUID(), uid, LaneDirection.IN)).getMessage().contains("không thuộc bãi"));
        verifyNoInteractions(cardTypes, subscriptions, sessions);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1-1-1-1-1", "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx", "2029a175e3d04bfeb88307814ba5ce11"})
    void incompleteOrNonUuidInputIsRejectedWithoutLookingUpCards(String input) {
        assertThrows(BadRequestException.class, () -> service.validateCard(lotId, input, LaneDirection.IN));
        verifyNoInteractions(cards);
    }

    @Test
    void pastedUuidIsTrimmedAndNormalizedBeforeLookup() {
        visitor();
        assertSame(card, service.validateCard(lotId, "  " + uid.toUpperCase() + "  ", LaneDirection.IN));
        verify(cards).findByUid(uid);
    }

    @ParameterizedTest
    @EnumSource(value = CardStatus.class, names = {"BLOCKED", "LOST", "RETIRED"})
    void unusableCardIsRejectedBeforeCapturing(CardStatus status) {
        card.setStatus(status);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        assertThrows(ConflictException.class, () -> service.validateCard(lotId, uid, LaneDirection.IN));
        verifyNoInteractions(cardTypes);
    }

    @Test
    void registeredCardNeedsAnEffectiveUnblockedSubscription() {
        registered();
        when(subscriptions.findActiveByCardId(eq(card.getCardId()), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        assertThrows(ConflictException.class, () -> service.validateCard(lotId, uid, LaneDirection.IN));
    }

    @Test
    void blockedSubscriptionIsRejectedOnEveryScan() {
        registered();
        Subscription subscription = new Subscription();
        subscription.setAccessBlocked(true);
        when(subscriptions.findActiveByCardId(eq(card.getCardId()), any(LocalDate.class)))
                .thenReturn(Optional.of(subscription));
        assertThrows(ConflictException.class, () -> service.validateCard(lotId, uid, LaneDirection.IN));
    }

    @Test
    void checkoutNeedsAnOpenSessionInTheSelectedLot() {
        card.setStatus(CardStatus.IN_USE);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        ParkingSession session = new ParkingSession();
        session.setParkingLotId(UUID.randomUUID());
        when(sessions.findOpenByCardId(card.getCardId())).thenReturn(Optional.empty(), Optional.of(session));
        assertThrows(ConflictException.class, () -> service.validateCard(lotId, uid, LaneDirection.OUT));
        assertThrows(ConflictException.class, () -> service.validateCard(lotId, uid, LaneDirection.OUT));
        session.setParkingLotId(lotId);
        assertSame(card, service.validateCard(lotId, uid, LaneDirection.OUT));
    }

    private void visitor() {
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        CardType type = new CardType();
        type.setCode("VISITOR");
        when(cardTypes.findById(card.getCardTypeId())).thenReturn(Optional.of(type));
    }

    private void registered() {
        card.setStatus(CardStatus.ASSIGNED);
        when(cards.findByUid(uid)).thenReturn(Optional.of(card));
        CardType type = new CardType();
        type.setCode("REGISTERED");
        when(cardTypes.findById(card.getCardTypeId())).thenReturn(Optional.of(type));
        when(clock.instant()).thenReturn(Instant.parse("2026-12-26T00:00:00Z"));
    }
}
