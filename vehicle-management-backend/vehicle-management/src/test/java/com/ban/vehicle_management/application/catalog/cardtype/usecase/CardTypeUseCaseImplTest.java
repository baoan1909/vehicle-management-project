package com.ban.vehicle_management.application.catalog.cardtype.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.domain.catalog.cardtype.model.CardType;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CardTypeUseCaseImplTest {

    @Mock
    private CardTypePortOut cardTypePort;

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @InjectMocks
    private CardTypeUseCaseImpl cardTypeUseCase;

    @org.junit.jupiter.api.BeforeEach
    void setUpLocking() {
        org.mockito.Mockito.lenient().when(cardTypePort.findByIdForUpdate(any(UUID.class)))
                .thenAnswer(invocation -> cardTypePort.findById(invocation.getArgument(0)));
    }

    @Test
    void shouldCreateCardTypeWithDefaultReturnRequiredFlag() {
        CardType requestCardType = new CardType();
        requestCardType.setCode(" RFID ");
        requestCardType.setName(" RFID Card ");
        requestCardType.setDescription(" Reusable access card ");

        when(cardTypePort.existsByCode("RFID")).thenReturn(false);
        when(cardTypePort.save(any(CardType.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CardType createdCardType = cardTypeUseCase.createCardType(requestCardType);

        verify(currentAccountPortIn).requirePermission("CARD_TYPE_CREATE_ALL");
        assertEquals("RFID", createdCardType.getCode());
        assertEquals("RFID Card", createdCardType.getName());
        assertEquals("Reusable access card", createdCardType.getDescription());
        assertTrue(createdCardType.getIsReturnRequired());
        assertTrue(createdCardType.getIsActive());
    }

    @Test
    void shouldRejectDuplicateCardTypeCodeOnCreate() {
        CardType requestCardType = new CardType();
        requestCardType.setCode("RFID");
        requestCardType.setName("RFID Card");

        when(cardTypePort.existsByCode("RFID")).thenReturn(true);

        assertThrows(ConflictException.class, () -> cardTypeUseCase.createCardType(requestCardType));
        verify(cardTypePort, never()).save(any(CardType.class));
    }

    @Test
    void shouldUpdateCardType() {
        UUID cardTypeId = UUID.randomUUID();
        CardType existingCardType = new CardType();
        existingCardType.setCardTypeId(cardTypeId);
        existingCardType.setCode("RFID");
        existingCardType.setName("RFID Card");
        existingCardType.setDescription("Old");
        existingCardType.setIsReturnRequired(true);

        CardType requestCardType = new CardType();
        requestCardType.setCode("TEMP");
        requestCardType.setName("Temporary Card");
        requestCardType.setDescription("Updated");
        requestCardType.setIsReturnRequired(false);
        requestCardType.setIsActive(false);

        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.of(existingCardType));
        when(cardTypePort.existsByCodeAndCardTypeIdNot("TEMP", cardTypeId)).thenReturn(false);
        when(cardTypePort.save(any(CardType.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CardType updatedCardType = cardTypeUseCase.updateCardType(cardTypeId, requestCardType);

        assertEquals("TEMP", updatedCardType.getCode());
        assertEquals("Temporary Card", updatedCardType.getName());
        assertEquals("Updated", updatedCardType.getDescription());
        assertEquals(Boolean.FALSE, updatedCardType.getIsReturnRequired());
        assertEquals(Boolean.FALSE, updatedCardType.getIsActive());
    }

    @Test
    void shouldReturnOrderedCardTypes() {
        when(cardTypePort.findAll(Boolean.TRUE)).thenReturn(List.of(new CardType(), new CardType()));

        List<CardType> cardTypes = cardTypeUseCase.getCardTypes(Boolean.TRUE);

        assertEquals(2, cardTypes.size());
        verify(currentAccountPortIn).requirePermission("CARD_TYPE_READ_ALL");
        verify(cardTypePort).findAll(Boolean.TRUE);
    }

    @Test
    void shouldDeactivateCardTypeWhenDeleting() {
        UUID cardTypeId = UUID.randomUUID();
        CardType existingCardType = new CardType();
        existingCardType.setCardTypeId(cardTypeId);
        existingCardType.setCode("RFID");
        existingCardType.setName("RFID Card");
        existingCardType.setIsReturnRequired(true);
        existingCardType.setIsActive(true);

        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.of(existingCardType));
        when(cardTypePort.save(any(CardType.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cardTypeUseCase.deleteCardType(cardTypeId);

        verify(currentAccountPortIn).requirePermission("CARD_TYPE_DELETE_ALL");
        assertEquals(Boolean.FALSE, existingCardType.getIsActive());
        verify(cardTypePort).save(existingCardType);
    }

    @Test
    void shouldRejectDeactivateWhenCardTypeIsUsedByActiveCards() {
        UUID cardTypeId = UUID.randomUUID();
        CardType existingCardType = new CardType();
        existingCardType.setCardTypeId(cardTypeId);
        existingCardType.setCode("RFID");
        existingCardType.setName("RFID Card");
        existingCardType.setIsReturnRequired(true);
        existingCardType.setIsActive(true);

        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.of(existingCardType));
        when(cardTypePort.hasActiveCards(cardTypeId)).thenReturn(true);

        assertThrows(ConflictException.class, () -> cardTypeUseCase.deleteCardType(cardTypeId));
        verify(cardTypePort, never()).save(any(CardType.class));
    }

    @Test
    void shouldActivateInactiveCardType() {
        UUID cardTypeId = UUID.randomUUID();
        CardType existingCardType = new CardType();
        existingCardType.setCardTypeId(cardTypeId);
        existingCardType.setCode(" rfid ");
        existingCardType.setName(" RFID Card ");
        existingCardType.setIsReturnRequired(true);
        existingCardType.setIsActive(false);

        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.of(existingCardType));
        when(cardTypePort.existsByCodeAndCardTypeIdNot("RFID", cardTypeId)).thenReturn(false);
        when(cardTypePort.save(any(CardType.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CardType activatedCardType = cardTypeUseCase.activateCardType(cardTypeId);

        verify(currentAccountPortIn).requirePermission("CARD_TYPE_UPDATE_ALL");
        assertEquals(Boolean.TRUE, activatedCardType.getIsActive());
        assertEquals("RFID", activatedCardType.getCode());
    }

    @Test
    void shouldReturnWhenDeletingInactiveCardType() {
        UUID cardTypeId = UUID.randomUUID();
        CardType existingCardType = new CardType();
        existingCardType.setCardTypeId(cardTypeId);
        existingCardType.setCode("RFID");
        existingCardType.setName("RFID Card");
        existingCardType.setIsReturnRequired(true);
        existingCardType.setIsActive(false);

        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.of(existingCardType));

        cardTypeUseCase.deleteCardType(cardTypeId);

        verify(cardTypePort, never()).save(any(CardType.class));
    }

    @Test
    void shouldThrowWhenCardTypeDoesNotExist() {
        UUID cardTypeId = UUID.randomUUID();
        when(cardTypePort.findById(cardTypeId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> cardTypeUseCase.getCardTypeById(cardTypeId));
    }

    @Test
    void activeContentCannotBeEditedEvenWithoutUsage() {
        UUID id = UUID.randomUUID();
        CardType existing = new CardType();
        existing.setCardTypeId(id);

        existing.setIsActive(true);
        when(cardTypePort.findById(id)).thenReturn(Optional.of(existing));

        assertThrows(com.ban.vehicle_management.shared.exception.ConflictException.class,
                () -> cardTypeUseCase.updateCardType(id, new CardType()));

        verify(currentAccountPortIn).requirePermission("CARD_TYPE_UPDATE_ALL");
        verify(cardTypePort).findByIdForUpdate(id);
        verify(cardTypePort, never()).save(any(CardType.class));
    }

    @Test
    void directWritesRequirePartnerScopeBeforeAccessingCardTypes() {
        org.mockito.Mockito.doAnswer(invocation -> {
            if ("PARKING_SCOPE_PARTNER".equals(invocation.getArgument(0))) {
                throw new org.springframework.security.access.AccessDeniedException("Partner scope required");
            }
            return null;
        }).when(currentAccountPortIn).requirePermission(any(String.class));
        UUID id = UUID.randomUUID();
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> cardTypeUseCase.createCardType(new CardType()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> cardTypeUseCase.updateCardType(id, new CardType()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> cardTypeUseCase.deleteCardType(id));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> cardTypeUseCase.activateCardType(id));
        org.mockito.Mockito.verifyNoInteractions(cardTypePort);
    }

    @Test
    void approvedRevisionCannotReclassifyOrChangeReturnPolicyOfExistingActiveCards() {
        UUID id = UUID.randomUUID();
        CardType existing = new CardType();
        existing.setCardTypeId(id); existing.setCode("VISITOR"); existing.setName("Visitor");
        existing.setIsActive(true); existing.setIsReturnRequired(true);
        when(cardTypePort.findById(id)).thenReturn(Optional.of(existing));
        when(cardTypePort.hasActiveCards(id)).thenReturn(true);
        var approval = new com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest();
        approval.setRequestType("CATALOG_CONFIGURATION_REVISION");
        approval.setTargetSchema("catalog"); approval.setTargetTable("card_types"); approval.setTargetId(id);
        approval.setStatus(com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.PENDING);
        approval.setRequestData(java.util.Map.of("phase", "PENDING"));
        CardType replacement = new CardType();
        replacement.setCode("REGISTERED"); replacement.setName("Registered"); replacement.setIsReturnRequired(true);
        assertThrows(ConflictException.class, () -> cardTypeUseCase.applyRevision(id, replacement, approval));
        replacement.setCode("VISITOR"); replacement.setIsReturnRequired(false);
        assertThrows(ConflictException.class, () -> cardTypeUseCase.applyRevision(id, replacement, approval));
        assertEquals("VISITOR", existing.getCode()); assertTrue(existing.getIsReturnRequired());
        verify(cardTypePort, never()).save(any());
    }

    @Test
    void approvedDisplayChangesKeepTheReferencedCardTypeId() {
        UUID id = UUID.randomUUID();
        CardType existing = new CardType();
        existing.setCardTypeId(id); existing.setCode("VISITOR"); existing.setName("Visitor");
        existing.setIsActive(true); existing.setIsReturnRequired(true);
        when(cardTypePort.findById(id)).thenReturn(Optional.of(existing));
        when(cardTypePort.hasActiveCards(id)).thenReturn(true);
        when(cardTypePort.save(existing)).thenReturn(existing);
        var approval = new com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest();
        approval.setRequestType("CATALOG_CONFIGURATION_REVISION");
        approval.setTargetSchema("catalog"); approval.setTargetTable("card_types"); approval.setTargetId(id);
        approval.setStatus(com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.PENDING);
        approval.setRequestData(java.util.Map.of("phase", "PENDING"));
        CardType replacement = new CardType();
        replacement.setCode(" visitor "); replacement.setName("Updated visitor"); replacement.setIsReturnRequired(true);
        CardType saved = cardTypeUseCase.applyRevision(id, replacement, approval);
        assertEquals(id, saved.getCardTypeId()); assertEquals("Updated visitor", saved.getName());
        assertEquals("VISITOR", saved.getCode()); assertTrue(saved.getIsActive());
    }
}

