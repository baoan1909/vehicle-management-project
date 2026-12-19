package com.ban.vehicle_management.application.catalog.price_rules.usecase;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRuleApprovalPortOut;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus;
import com.ban.vehicle_management.application.catalog.pricerule.usecase.PriceRuleUseCaseImpl;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import com.ban.vehicle_management.shared.enumeration.catalog.PriceRuleUnit;
import com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PriceRuleUseCaseImplTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString("00000000-0000-0000-0000-000000009011");
    private static final UUID PARKING_LOT_ID = UUID.fromString("00000000-0000-0000-0000-000000009012");

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock private OrganizationPortOut organizationPortOut;
    @Mock private NotificationPortIn notificationPortIn;

    @Mock
    private CatalogAccessGuard catalogAccessGuard;

    @Mock
    private VehicleTypePortOut vehicleTypePortOut;

    @Mock
    private TicketTypePortOut ticketTypePortOut;

    @BeforeEach
    void setUp() {
        lenient().when(priceRulePortOut.findScopeById(any(UUID.class))).thenAnswer(invocation -> priceRulePortOut.findByIdForUpdate(invocation.getArgument(0))
                .map(rule -> new com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRuleScope(rule.getOrganizationId(), rule.getParkingLotId())));
        lenient().when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(true);
        lenient().when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        lenient().when(catalogAccessGuard.writableOrganizationId(PARKING_LOT_ID)).thenReturn(ORGANIZATION_ID);
        VehicleType vehicleType = new VehicleType();
        vehicleType.setOrganizationId(ORGANIZATION_ID);
        vehicleType.setIsActive(true);
        lenient().when(vehicleTypePortOut.findById(any(UUID.class))).thenReturn(Optional.of(vehicleType));
        TicketType ticketType = ticketType("DAILY");
        lenient().when(ticketTypePortOut.findById(any(UUID.class))).thenReturn(Optional.of(ticketType));
    }

    @Mock
    private PriceRulePortOut priceRulePortOut;
    @Mock
    private PriceRuleApprovalPortOut approvalPortOut;

    @Mock
    private PricePlanPortOut pricePlanPortOut;

    @InjectMocks
    private PriceRuleUseCaseImpl priceRuleUseCase;

    @Test
    void shouldInitializeDraftsOnlyForWritableParkingLot() {
        when(pricePlanPortOut.findAll(org.mockito.ArgumentMatchers.eq(true), org.mockito.ArgumentMatchers.isNull(), any(LocalDate.class), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(java.util.Set.of(ORGANIZATION_ID))))
                .thenReturn(java.util.List.of(activePricePlan(PricePlanAppliesTo.VISITOR)));
        when(priceRulePortOut.initializeDraftsFromInternalCatalog(ORGANIZATION_ID, PARKING_LOT_ID))
                .thenReturn(4);

        assertEquals(4, priceRuleUseCase.initializePriceRuleDrafts(PARKING_LOT_ID));

        verify(currentAccountPortIn).requirePermission("PRICE_RULE_CREATE_ALL");
        verify(catalogAccessGuard).writableOrganizationId(PARKING_LOT_ID);
        verify(priceRulePortOut).initializeDraftsFromInternalCatalog(ORGANIZATION_ID, PARKING_LOT_ID);
    }

    @Test
    void shouldRejectDraftInitializationWithoutParkingLot() {
        assertThrows(BadRequestException.class, () -> priceRuleUseCase.initializePriceRuleDrafts(null));
        verify(priceRulePortOut, never()).initializeDraftsFromInternalCatalog(any(), any());
    }

    @Test
    void shouldRejectCreatingRuleUnderDraftPlan() {
        PriceRule request = validVisitorPriceRule();
        request.setIsActive(true); // A create payload cannot publish.
        PricePlan plan = activePricePlan(PricePlanAppliesTo.VISITOR);
        plan.setLifecycleStatus(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.DRAFT);
        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(plan));
        assertThrows(ConflictException.class,
                () -> priceRuleUseCase.createPriceRule(request));
        verify(priceRulePortOut, never()).save(any());
    }

    @Test
    void shouldCreateVisitorPriceRuleWhenValid() {
        PriceRule request = validVisitorPriceRule();
        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.VISITOR);
        TicketType ticketType = ticketType("DAILY");

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));
        when(priceRulePortOut.save(any(PriceRule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PriceRule createdPriceRule = priceRuleUseCase.createPriceRule(request);

        assertNotNull(createdPriceRule.getPriceRuleId());
        assertEquals(Boolean.FALSE, createdPriceRule.getIsActive());
        assertEquals(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.DRAFT, createdPriceRule.getLifecycleStatus());
        verify(catalogAccessGuard).writableOrganizationId(PARKING_LOT_ID);
    }

    @Test
    void shouldCreateVisitorPriceRuleWhenTimeRangeCrossesMidnight() {
        PriceRule request = validVisitorPriceRule();
        request.setRuleName("Visitor night price");
        request.setTimeFrom(LocalTime.of(20, 0, 0));
        request.setTimeTo(LocalTime.of(5, 59, 59));
        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.VISITOR);
        TicketType ticketType = ticketType("DAILY");

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));
        when(priceRulePortOut.save(any(PriceRule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PriceRule createdPriceRule = priceRuleUseCase.createPriceRule(request);

        assertNotNull(createdPriceRule.getPriceRuleId());
        assertEquals(LocalTime.of(20, 0, 0), createdPriceRule.getTimeFrom());
        assertEquals(LocalTime.of(5, 59, 59), createdPriceRule.getTimeTo());
    }

    @Test
    void shouldRejectVisitorPriceRuleWithoutTimeRange() {
        PriceRule request = validVisitorPriceRule();
        request.setTimeFrom(null);
        request.setTimeTo(null);

        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.VISITOR);
        TicketType ticketType = ticketType("DAILY");

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));

        assertThrows(BadRequestException.class, () -> priceRuleUseCase.createPriceRule(request));
        verify(priceRulePortOut, never()).save(any(PriceRule.class));
    }

    @Test
    void shouldRejectVisitorPriceActivationWhenTimeOverlaps() {
        PriceRule request = validVisitorPriceRule();
        UUID id = UUID.randomUUID();
        request.setPriceRuleId(id);
        request.setOrganizationId(ORGANIZATION_ID);
        when(priceRulePortOut.findByIdForUpdate(id)).thenReturn(Optional.of(request));
        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.VISITOR);
        TicketType ticketType = ticketType("DAILY");

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));
        when(priceRulePortOut.existsActiveVisitorTimeOverlap(
                request.getParkingLotId(),
                request.getPricePlanId(),
                request.getVehicleTypeId(),
                request.getTicketTypeId(),
                request.getTimeFrom(),
                request.getTimeTo(),
                id
        )).thenReturn(true);

        assertThrows(ConflictException.class, () -> priceRuleUseCase.activatePriceRule(id));
        verify(priceRulePortOut, never()).save(any(PriceRule.class));
    }

    @Test
    void shouldCreateCustomerPriceRuleWhenValid() {
        PriceRule request = validCustomerPriceRule();
        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.CUSTOMER);
        TicketType ticketType = ticketType("MONTHLY");
        when(ticketTypePortOut.findById(request.getTicketTypeId())).thenReturn(Optional.of(ticketType));

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));
        when(priceRulePortOut.save(any(PriceRule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PriceRule createdPriceRule = priceRuleUseCase.createPriceRule(request);

        assertNotNull(createdPriceRule.getPriceRuleId());
        assertEquals(PriceRuleUnit.MONTH, createdPriceRule.getUnit());
    }

    @Test
    void shouldRejectCustomerPriceRuleWithTimeRange() {
        PriceRule request = validCustomerPriceRule();
        request.setTimeFrom(LocalTime.of(6, 0, 0));
        request.setTimeTo(LocalTime.of(17, 59, 59));

        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.CUSTOMER);
        TicketType ticketType = ticketType("MONTHLY");
        when(ticketTypePortOut.findById(request.getTicketTypeId())).thenReturn(Optional.of(ticketType));

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));

        assertThrows(BadRequestException.class, () -> priceRuleUseCase.createPriceRule(request));
        verify(priceRulePortOut, never()).save(any(PriceRule.class));
    }

    @Test
    void shouldRejectCustomerDuplicateRuleOnActivation() {
        PriceRule request = validCustomerPriceRule();
        UUID id = UUID.randomUUID();
        request.setPriceRuleId(id);
        request.setOrganizationId(ORGANIZATION_ID);
        when(priceRulePortOut.findByIdForUpdate(id)).thenReturn(Optional.of(request));
        PricePlan pricePlan = activePricePlan(PricePlanAppliesTo.CUSTOMER);
        TicketType ticketType = ticketType("MONTHLY");
        when(ticketTypePortOut.findById(request.getTicketTypeId())).thenReturn(Optional.of(ticketType));

        when(pricePlanPortOut.findById(request.getPricePlanId())).thenReturn(Optional.of(pricePlan));
        when(priceRulePortOut.existsActiveCustomerRule(
                request.getParkingLotId(),
                request.getPricePlanId(),
                request.getVehicleTypeId(),
                request.getTicketTypeId(),
                id
        )).thenReturn(true);

        assertThrows(ConflictException.class, () -> priceRuleUseCase.activatePriceRule(id));
        verify(priceRulePortOut, never()).save(any(PriceRule.class));
    }

    @Test
    void shouldRejectUpdateWhenPriceRuleHasUsage() {
        UUID priceRuleId = UUID.randomUUID();
        PriceRule existingPriceRule = validVisitorPriceRule();
        existingPriceRule.setPriceRuleId(priceRuleId);

        when(priceRulePortOut.findByIdForUpdate(priceRuleId)).thenReturn(Optional.of(existingPriceRule));
        when(priceRulePortOut.hasUsage(priceRuleId)).thenReturn(true);

        assertThrows(ConflictException.class, () -> priceRuleUseCase.updatePriceRule(priceRuleId, validVisitorPriceRule()));
        verify(priceRulePortOut, never()).save(any(PriceRule.class));
    }

    @Test
    void shouldDeactivatePriceRuleOnDelete() {
        UUID priceRuleId = UUID.randomUUID();
        PriceRule existingPriceRule = validVisitorPriceRule();
        existingPriceRule.setPriceRuleId(priceRuleId);
        existingPriceRule.setIsActive(Boolean.TRUE);

        when(priceRulePortOut.findByIdForUpdate(priceRuleId)).thenReturn(Optional.of(existingPriceRule));
        when(priceRulePortOut.save(any(PriceRule.class))).thenAnswer(invocation -> invocation.getArgument(0));

        priceRuleUseCase.deletePriceRule(priceRuleId);

        assertEquals(Boolean.FALSE, existingPriceRule.getIsActive());
        verify(priceRulePortOut).save(existingPriceRule);
    }

    @Test
    void shouldRequirePublishedPlanBeforeInitializingDrafts() {
        assertThrows(ConflictException.class, () -> priceRuleUseCase.initializePriceRuleDrafts(PARKING_LOT_ID));
        verify(priceRulePortOut, never()).initializeDraftsFromInternalCatalog(any(), any());
    }

    @Test
    void shouldRejectRuleCreationBeforePlanEffectiveDate() {
        PriceRule rule = validVisitorPriceRule();
        PricePlan plan = activePricePlan(PricePlanAppliesTo.VISITOR);
        plan.setEffectiveFrom(LocalDate.of(2099, 1, 1));
        when(pricePlanPortOut.findById(rule.getPricePlanId())).thenReturn(Optional.of(plan));
        assertThrows(ConflictException.class, () -> priceRuleUseCase.createPriceRule(rule));
        verify(priceRulePortOut, never()).save(any());
    }

    @Test
    void managerCannotPublishEvenWithRuleUpdatePermission() {
        org.mockito.Mockito.doNothing().when(currentAccountPortIn).requirePermission("PRICE_RULE_UPDATE_ALL");
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("Partner scope required"))
                .when(currentAccountPortIn).requirePermission("PARKING_SCOPE_PARTNER");
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> priceRuleUseCase.activatePriceRule(UUID.randomUUID()));
        verify(priceRulePortOut, never()).save(any());
    }

    @Test
    void partnerCannotSubmitOwnRuleForApprovalEvenWithAssignedScope() {
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> priceRuleUseCase.submitPriceRule(UUID.randomUUID()));
        verify(currentAccountPortIn).requirePermission("PARKING_SCOPE_ASSIGNED");
        verify(approvalPortOut, never()).save(any());
        verify(priceRulePortOut, never()).findScopeById(any());
    }

    @Test
    void submittingRequiresAssignedParkingScopeBeforeReadingTheRule() {
        org.mockito.Mockito.doNothing().when(currentAccountPortIn).requirePermission("PRICE_RULE_UPDATE_ALL");
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("Assigned scope required"))
                .when(currentAccountPortIn).requirePermission("PARKING_SCOPE_ASSIGNED");
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> priceRuleUseCase.submitPriceRule(UUID.randomUUID()));
        verify(approvalPortOut, never()).save(any());
        verify(priceRulePortOut, never()).findScopeById(any());
    }

    @Test
    void shouldSubmitDraftWithoutPublishingIt() {
        when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(false);
        PriceRule rule = approvalDraft();
        when(approvalPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ApprovalRequest request = priceRuleUseCase.submitPriceRule(rule.getPriceRuleId());
        assertEquals(ApprovalRequestStatus.PENDING, request.getStatus());
        assertEquals(rule.getPriceRuleId(), request.getTargetId());
        assertEquals(PARKING_LOT_ID.toString(), request.getRequestData().get("parkingLotId"));
        assertEquals(CatalogLifecycleStatus.DRAFT, rule.getLifecycleStatus());
        verify(priceRulePortOut, never()).save(any());
    }

    @Test
    void repeatedSubmissionReturnsExistingPendingRequest() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(false);
        assertEquals(request, priceRuleUseCase.submitPriceRule(rule.getPriceRuleId()));
        verify(approvalPortOut, never()).save(any());
    }

    @Test
    void submittedContentCanBeEditedWithANewApprovalVersionButCannotBeDiscarded() {
        PriceRule rule = approvalDraft();
        ApprovalRequest original = pendingRequest(rule);
        UUID sender = UUID.randomUUID();
        original.setRequestedBy(sender);
        var latest = new java.util.concurrent.atomic.AtomicReference<>(original);
        when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(false);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenAnswer(invocation -> Optional.of(latest.get()));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> {
            ApprovalRequest saved = invocation.getArgument(0);
            latest.set(saved);
            return saved;
        });
        when(priceRulePortOut.save(rule)).thenReturn(rule);
        PriceRule edit = validVisitorPriceRule();
        edit.setBasePrice(new BigDecimal("7000"));

        PriceRule updated = priceRuleUseCase.updatePriceRule(rule.getPriceRuleId(), edit);

        assertEquals(new BigDecimal("7000"), updated.getBasePrice());
        assertEquals(CatalogLifecycleStatus.DRAFT, updated.getLifecycleStatus());
        assertEquals(ApprovalRequestStatus.CANCELLED, original.getStatus());
        org.junit.jupiter.api.Assertions.assertNotEquals(original.getApprovalRequestId(), latest.get().getApprovalRequestId());
        assertEquals(ApprovalRequestStatus.PENDING, latest.get().getStatus());
        assertEquals(sender, latest.get().getRequestedBy());
        assertThrows(ConflictException.class, () -> priceRuleUseCase.deletePriceRule(rule.getPriceRuleId()));
        verify(priceRulePortOut).save(rule);
    }

    @Test
    void staleReviewerCannotApproveOrRejectAfterAnEditButCanReviewTheLatestVersion() {
        PriceRule rule = approvalDraft();
        ApprovalRequest original = pendingRequest(rule);
        var latest = new java.util.concurrent.atomic.AtomicReference<>(original);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenAnswer(invocation -> Optional.of(latest.get()));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> {
            ApprovalRequest saved = invocation.getArgument(0);
            latest.set(saved);
            return saved;
        });
        when(priceRulePortOut.save(rule)).thenReturn(rule);
        priceRuleUseCase.updatePriceRule(rule.getPriceRuleId(), validVisitorPriceRule());
        UUID latestId = latest.get().getApprovalRequestId();
        org.mockito.Mockito.clearInvocations(priceRulePortOut, approvalPortOut);

        for (boolean approve : new boolean[]{true, false}) {
            ConflictException error = assertThrows(ConflictException.class, () ->
                    priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), original.getApprovalRequestId(), approve, "Đã xem"));
            org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("nội dung mới nhất"));
        }
        verify(priceRulePortOut, never()).save(any());
        verify(approvalPortOut, never()).save(any());
        assertEquals(CatalogLifecycleStatus.DRAFT, rule.getLifecycleStatus());
        ApprovalRequest approved = priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), latestId, true, "");
        assertEquals(ApprovalRequestStatus.APPROVED, approved.getStatus());
        assertEquals(CatalogLifecycleStatus.ACTIVE, rule.getLifecycleStatus());
    }

    @Test
    void invalidPendingEditDoesNotReplaceItsApprovalVersion() {
        PriceRule rule = approvalDraft();
        PriceRule edit = validVisitorPriceRule();
        edit.setTimeFrom(null);
        assertThrows(BadRequestException.class, () -> priceRuleUseCase.updatePriceRule(rule.getPriceRuleId(), edit));
        verify(priceRulePortOut, never()).save(any());
        verify(approvalPortOut, never()).save(any());
    }

    @Test
    void managerStillCannotEditAnAlreadyPublishedRule() {
        PriceRule rule = approvalDraft();
        rule.setLifecycleStatus(CatalogLifecycleStatus.ACTIVE);
        when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(false);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> priceRuleUseCase.updatePriceRule(rule.getPriceRuleId(), validVisitorPriceRule()));
        verify(priceRulePortOut, never()).save(any());
        verify(approvalPortOut, never()).save(any());
    }

    @Test
    void activeRuleCannotBeEditedEvenWithPublishPermissionAndNoUsage() {
        PriceRule rule = approvalDraft();
        rule.setLifecycleStatus(CatalogLifecycleStatus.ACTIVE);
        PriceRule edit = validVisitorPriceRule();
        edit.setBasePrice(new BigDecimal("7000"));

        ConflictException error = assertThrows(ConflictException.class,
                () -> priceRuleUseCase.updatePriceRule(rule.getPriceRuleId(), edit));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("đang áp dụng"));
        assertEquals(new BigDecimal("5000"), rule.getBasePrice());
        verify(priceRulePortOut, never()).hasUsage(any());
        verify(priceRulePortOut, never()).save(any());
        verify(approvalPortOut, never()).save(any());
    }

    @Test
    void partnerApprovalPublishesRuleAndRecordsReviewer() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(priceRulePortOut.save(rule)).thenReturn(rule);
        ApprovalRequest result = priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), true, "Đồng ý");
        assertEquals(CatalogLifecycleStatus.ACTIVE, rule.getLifecycleStatus());
        assertEquals(ApprovalRequestStatus.APPROVED, result.getStatus());
        assertEquals(currentAccountPortIn.getCurrentAccountIdOrThrow(), result.getApprovedBy());
        assertNotNull(result.getApprovedAt());
    }

    @Test
    void activationNotifiesOnlyPartnerAndStaffOfTheAffectedLot() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        UUID partner = UUID.randomUUID(), manager = UUID.randomUUID(), employee = UUID.randomUUID();
        when(organizationPortOut.findActiveOperationalAccountIdsByParkingLotId(PARKING_LOT_ID))
                .thenReturn(java.util.Set.of(manager, employee));
        when(organizationPortOut.findActiveAccountIdsByParkingLotIdWithPermissions(
                PARKING_LOT_ID, java.util.Set.of("PARKING_SCOPE_PARTNER"))).thenReturn(java.util.Set.of(partner));
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(priceRulePortOut.save(rule)).thenReturn(rule);

        priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), true, null);

        var command = org.mockito.ArgumentCaptor.forClass(BroadcastNotificationCommand.class);
        verify(notificationPortIn).sendBroadcastWebNotification(command.capture());
        org.junit.jupiter.api.Assertions.assertFalse(command.getValue().allActiveAccounts());
        assertEquals(java.util.Set.of(partner, manager, employee), command.getValue().accountIds());
        org.junit.jupiter.api.Assertions.assertTrue(command.getValue().roleCodes().isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(command.getValue().recipientCriteria().requireBusinessAccess());
    }

    @Test
    void activationWithoutEligibleStaffDoesNotFallBackToGlobalBroadcast() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(priceRulePortOut.save(rule)).thenReturn(rule);
        priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), true, null);
        verify(notificationPortIn, never()).sendBroadcastWebNotification(any());
    }

    @Test
    void rejectedRuleRemainsDraftAndCanBeResubmitted() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        when(approvalPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ApprovalRequest rejected = priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), false, "Cần sửa giá");
        assertEquals(ApprovalRequestStatus.REJECTED, rejected.getStatus());
        assertEquals("Cần sửa giá", rejected.getNote());
        assertEquals(CatalogLifecycleStatus.DRAFT, rule.getLifecycleStatus());
        when(currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(false);
        ApprovalRequest resubmitted = priceRuleUseCase.submitPriceRule(rule.getPriceRuleId());
        assertEquals(ApprovalRequestStatus.PENDING, resubmitted.getStatus());
        org.junit.jupiter.api.Assertions.assertNotEquals(rejected.getApprovalRequestId(), resubmitted.getApprovalRequestId());
    }

    @Test
    void rejectionRequiresReasonAndScopeIsChecked() {
        PriceRule rule = approvalDraft();
        ApprovalRequest request = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(request));
        assertThrows(BadRequestException.class, () -> priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), false, " "));
        verify(approvalPortOut, never()).save(any());
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("Wrong lot"))
                .when(catalogAccessGuard).ensureWritable(ORGANIZATION_ID, PARKING_LOT_ID);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), request.getApprovalRequestId(), true, null));
        verify(priceRulePortOut, never()).save(any());
    }

    @Test
    void staleDecisionCannotApproveAResubmittedRequest() {
        PriceRule rule = approvalDraft();
        ApprovalRequest latest = pendingRequest(rule);
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(latest));
        assertThrows(ConflictException.class, () -> priceRuleUseCase.reviewPriceRule(rule.getPriceRuleId(), UUID.randomUUID(), true, ""));
        verify(priceRulePortOut, never()).save(any());
        verify(approvalPortOut, never()).save(any());
    }

    @Test
    void pendingReviewCannotBeBypassedThroughActivateEndpoint() {
        PriceRule rule = approvalDraft();
        when(approvalPortOut.findLatest(rule.getPriceRuleId())).thenReturn(Optional.of(pendingRequest(rule)));
        assertThrows(ConflictException.class, () -> priceRuleUseCase.activatePriceRule(rule.getPriceRuleId()));
        verify(priceRulePortOut, never()).save(any());
    }

    private PriceRule approvalDraft() {
        PriceRule rule = validVisitorPriceRule();
        rule.setPriceRuleId(UUID.randomUUID());
        rule.setLifecycleStatus(CatalogLifecycleStatus.DRAFT);
        lenient().when(priceRulePortOut.findByIdForUpdate(rule.getPriceRuleId())).thenReturn(Optional.of(rule));
        lenient().when(pricePlanPortOut.findById(rule.getPricePlanId())).thenReturn(Optional.of(activePricePlan(PricePlanAppliesTo.VISITOR)));
        return rule;
    }

    private ApprovalRequest pendingRequest(PriceRule rule) {
        ApprovalRequest request = new ApprovalRequest();
        request.setApprovalRequestId(UUID.randomUUID());
        request.setTargetId(rule.getPriceRuleId());
        request.setStatus(ApprovalRequestStatus.PENDING);
        return request;
    }

    private PriceRule validVisitorPriceRule() {
        PriceRule priceRule = new PriceRule();
        priceRule.setOrganizationId(ORGANIZATION_ID);
        priceRule.setParkingLotId(PARKING_LOT_ID);
        priceRule.setPricePlanId(UUID.randomUUID());
        priceRule.setVehicleTypeId(UUID.randomUUID());
        priceRule.setTicketTypeId(UUID.randomUUID());
        priceRule.setRuleName("Visitor day price");
        priceRule.setTimeFrom(LocalTime.of(6, 0, 0));
        priceRule.setTimeTo(LocalTime.of(17, 59, 59));
        priceRule.setBasePrice(new BigDecimal("5000"));
        priceRule.setUnit(PriceRuleUnit.TURN);
        priceRule.setLostCardFee(new BigDecimal("100000"));
        priceRule.setPriority(10);
        return priceRule;
    }

    private PriceRule validCustomerPriceRule() {
        PriceRule priceRule = new PriceRule();
        priceRule.setOrganizationId(ORGANIZATION_ID);
        priceRule.setParkingLotId(PARKING_LOT_ID);
        priceRule.setPricePlanId(UUID.randomUUID());
        priceRule.setVehicleTypeId(UUID.randomUUID());
        priceRule.setTicketTypeId(UUID.randomUUID());
        priceRule.setRuleName("Monthly price");
        priceRule.setBasePrice(new BigDecimal("150000"));
        priceRule.setUnit(PriceRuleUnit.MONTH);
        priceRule.setLostCardFee(new BigDecimal("100000"));
        priceRule.setPriority(10);
        return priceRule;
    }

    private PricePlan activePricePlan(PricePlanAppliesTo appliesTo) {
        PricePlan pricePlan = new PricePlan();
        pricePlan.setOrganizationId(ORGANIZATION_ID);
        pricePlan.setPricePlanId(UUID.randomUUID());
        pricePlan.setCode(appliesTo.name() + "-2027");
        pricePlan.setName("Price plan");
        pricePlan.setAppliesTo(appliesTo);
        pricePlan.setEffectiveFrom(LocalDate.of(2020, 1, 1));
        pricePlan.setEffectiveTo(LocalDate.of(2099, 12, 31));
        pricePlan.setIsActive(Boolean.TRUE);
        return pricePlan;
    }

    private TicketType ticketType(String code) {
        TicketType ticketType = new TicketType();
        ticketType.setOrganizationId(ORGANIZATION_ID);
        ticketType.setTicketTypeId(UUID.randomUUID());
        ticketType.setCode(code);
        ticketType.setName(code);
        ticketType.setStatus(TicketTypeStatus.ACTIVE);
        return ticketType;
    }
}
