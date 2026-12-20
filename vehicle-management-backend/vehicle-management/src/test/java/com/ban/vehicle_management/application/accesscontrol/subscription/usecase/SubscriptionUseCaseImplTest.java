package com.ban.vehicle_management.application.accesscontrol.subscription.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.authorization.SubscriptionAccessGuard;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionVoucherQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionRenewalPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalResult;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.catalog.voucher.port.in.VoucherPortIn;
import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.application.catalog.voucher.model.result.VoucherQuote;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.allocation.SubscriptionParkingAllocationService;
import com.ban.vehicle_management.application.parking.allocation.SubscriptionRegistrationHoldService;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.people.customer.port.out.CustomerPortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.SubscriptionRenewal;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.domain.people.customer.model.Customer;
import com.ban.vehicle_management.domain.people.customervehicle.model.CustomerVehicle;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.PhysicalCardFulfillmentStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionRenewalStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerVehicleStatus;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SubscriptionUseCaseImplTest {
    private static final UUID LOT_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ORGANIZATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000102");

    @Mock
    private SubscriptionPortOut subscriptionPortOut;

    @Mock
    private SubscriptionRenewalPortOut subscriptionRenewalPortOut;

    @Mock
    private CustomerVehiclePortOut customerVehiclePortOut;

    @Mock
    private CustomerPortOut customerPortOut;

    @Mock
    private TicketTypePortOut ticketTypePortOut;

    @Mock
    private PriceRulePortOut priceRulePortOut;

    @Mock
    private CardPortOut cardPortOut;

    @Mock
    private InvoicePortOut invoicePortOut;

    @Mock
    private VoucherPortIn voucherPortIn;

    @Mock
    private ZonePortOut zonePortOut;

    @Mock
    private ParkingLotPortOut parkingLotPortOut;

    @Mock
    private ParkingLotCatalogAvailabilityPortOut catalogAvailabilityPortOut;

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private SubscriptionAccessGuard subscriptionAccessGuard;

    @Mock
    private SubscriptionParkingAllocationService parkingAllocationService;
    @Mock
    private SubscriptionRegistrationHoldService registrationHoldService;

    @InjectMocks
    private SubscriptionUseCaseImpl subscriptionUseCase;

    @Test
    void shouldCreateOwnSubscriptionWhenDataIsValid() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());

        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        when(subscriptionPortOut.existsOverlappingSubscriptionInParkingLot(data.customerVehicleId(), LOT_ID, request.getRequestedEffectiveFrom(), request.getRequestedEffectiveFrom().plusDays(29), null))
                .thenReturn(false);
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription createdSubscription = subscriptionUseCase.createOwnSubscription(request);

        verify(subscriptionAccessGuard).ensureCanCreateOwn();
        assertNotNull(createdSubscription.getSubscriptionId());
        assertEquals(data.customerId(), createdSubscription.getCustomerId());
        assertEquals(data.priceRuleId(), createdSubscription.getPriceRuleId());
        assertEquals(new BigDecimal("140000"), createdSubscription.getPrice());
        assertEquals(SubscriptionStatus.PENDING, createdSubscription.getStatus());
        assertEquals(request.getRequestedEffectiveFrom(), createdSubscription.getEffectiveFrom());
        assertEquals(request.getRequestedEffectiveFrom().plusDays(29), createdSubscription.getEffectiveTo());
    }

    @Test
    void shouldResolvePriceRuleBeforePreviewingRegistrationSpacesWithoutPersisting() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        request.setPeriodQuantity(2);
        request.setPhysicalCardRequested(false);
        assertNull(request.getPriceRuleId());
        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        var availability = new SubscriptionRegistrationSpaces(true, List.of());
        when(parkingAllocationService.previewRegistrationSpaces(any(), eq(data.vehicleTypeId())))
                .thenReturn(availability);

        assertEquals(availability, subscriptionUseCase.previewOwnRegistrationSpaces(request));
        assertEquals(data.priceRuleId(), request.getPriceRuleId());
        assertEquals(requestedEffectiveFrom(), request.getEffectiveFrom());
        assertEquals(requestedEffectiveFrom().plusDays(59), request.getEffectiveTo());
        verify(subscriptionAccessGuard).ensureCanCreateOwn();
        verify(subscriptionPortOut, never()).save(any());
        verify(parkingAllocationService, never()).holdForRegistration(any(), any(), any(), any());
    }

    @Test
    void shouldHoldARegistrationSpaceUsingTheAuthenticatedCustomersValidatedData() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        UUID requestId = UUID.randomUUID();
        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        var result = new SubscriptionRegistrationSpaces(true, List.of());
        when(registrationHoldService.hold(any(), eq(data.vehicleTypeId()), eq(requestId), eq(null), any())).thenReturn(result);
        assertEquals(result, subscriptionUseCase.holdOwnRegistrationSpace(request, requestId, null));
        assertEquals(data.customerId(), request.getCustomerId());
        assertEquals(data.priceRuleId(), request.getPriceRuleId());
        verify(subscriptionPortOut, never()).save(any());
    }

    @Test
    void shouldConvertTheExistingFormHoldInsteadOfAllocatingASecondSpace() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        UUID holdId = UUID.randomUUID(), spaceId = UUID.randomUUID();
        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        when(subscriptionPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Subscription result = subscriptionUseCase.createOwnSubscription(request, "held-form", spaceId, holdId);
        verify(registrationHoldService).claim(eq(result), eq(holdId), eq(spaceId), any());
        verify(parkingAllocationService, never()).holdForRegistration(any(), any(), any(), any());
        assertNotNull(result.getSpaceSelectionConfirmedAt());
        assertEquals(SubscriptionStatus.PENDING, result.getStatus());
    }

    @Test
    void shouldReserveAndConfirmTheRequestedSpaceWhileCreatingAPendingSubscription() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        UUID spaceId = UUID.randomUUID();
        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        when(subscriptionPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(parkingAllocationService.holdForRegistration(any(), eq(data.vehicleTypeId()), eq(spaceId), any()))
                .thenReturn(true);
        Subscription result = subscriptionUseCase.createOwnSubscription(request, "registration-1", spaceId);
        assertEquals(SubscriptionStatus.PENDING, result.getStatus());
        assertEquals(true, result.getSpaceSelectionRequired());
        assertNotNull(result.getSpaceSelectionConfirmedAt());
        verify(parkingAllocationService).holdForRegistration(eq(result), eq(data.vehicleTypeId()), eq(spaceId),
                eq(DateTimeUtils.startOfNextDayInVietnam(result.getRequestedEffectiveFrom())));
    }

    @Test
    void shouldActivateAfterPaymentWithoutAskingAgainForTheRegistrationSpace() {
        TestData data = validTestData();
        Subscription subscription = approvedSubscription(data, SubscriptionStatus.PENDING_PAYMENT);
        subscription.setSpaceSelectionRequired(true);
        subscription.setSpaceSelectionConfirmedAt(Instant.now());
        when(subscriptionPortOut.findByIdForUpdate(data.subscriptionId())).thenReturn(Optional.of(subscription));
        Invoice invoice = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_PURCHASE);
        when(invoicePortOut.findById(invoice.getInvoiceId())).thenReturn(Optional.of(invoice));
        when(subscriptionPortOut.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Subscription result = subscriptionUseCase.markSubscriptionInvoicePaymentCompleted(data.subscriptionId(), invoice.getInvoiceId());
        assertEquals(SubscriptionStatus.ACTIVE, result.getStatus());
        assertNotNull(result.getSpaceSelectionConfirmedAt());
        verify(parkingAllocationService).activate(result);
        verify(parkingAllocationService, never()).extendSpaceHold(any(), any());
    }

    @Test
    void shouldQuoteOwnSubscriptionVoucherUsingSubscriptionPrice() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        request.setRequestedVoucherCode("WELCOME10");

        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        when(voucherPortIn.quoteSubscriptionVoucher(
                eq("WELCOME10"),
                eq(data.customerId()),
                eq(data.ticketTypeId()),
                eq(LOT_ID),
                eq(new BigDecimal("140000")),
                any(Instant.class)
        )).thenReturn(new VoucherQuote(
                UUID.randomUUID(),
                "WELCOME10",
                new BigDecimal("14000"),
                new BigDecimal("126000")
        ));

        SubscriptionVoucherQuote quote = subscriptionUseCase.quoteOwnSubscriptionVoucher(request);

        assertEquals("WELCOME10", quote.voucherCode());
        assertEquals(new BigDecimal("140000"), quote.baseAmount());
        assertEquals(new BigDecimal("14000"), quote.discountAmount());
        assertEquals(new BigDecimal("126000"), quote.finalAmount());
        verify(subscriptionAccessGuard).ensureCanCreateOwn();
        verify(subscriptionPortOut, never()).save(any());
    }

    @Test
    void shouldApplyVoucherToTotalPriceOfAllPeriods() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        request.setPeriodQuantity(3);
        request.setRequestedVoucherCode("WELCOME10");

        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        when(voucherPortIn.quoteSubscriptionVoucher(
                eq("WELCOME10"),
                eq(data.customerId()),
                eq(data.ticketTypeId()),
                eq(LOT_ID),
                eq(new BigDecimal("420000")),
                any(Instant.class)
        )).thenReturn(new VoucherQuote(
                UUID.randomUUID(),
                "WELCOME10",
                new BigDecimal("42000"),
                new BigDecimal("378000")
        ));

        SubscriptionVoucherQuote quote = subscriptionUseCase.quoteOwnSubscriptionVoucher(request);

        assertEquals(3, request.getPeriodQuantity());
        assertEquals(request.getRequestedEffectiveFrom().plusDays(89), request.getEffectiveTo());
        assertEquals(new BigDecimal("420000"), quote.baseAmount());
        assertEquals(new BigDecimal("42000"), quote.discountAmount());
        assertEquals(new BigDecimal("378000"), quote.finalAmount());
    }

    @Test
    void shouldApplyVoucherToTicketPriceAndPhysicalCardDeposit() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        request.setPhysicalCardRequested(true);
        request.setRequestedVoucherCode("WELCOME10");

        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        mockValidSubscriptionPreparation(data);
        PriceRule ruleWithCardDeposit = subscriptionPriceRule(
                data.priceRuleId(), data.vehicleTypeId(), data.ticketTypeId());
        ruleWithCardDeposit.setLostCardFee(new BigDecimal("50000"));
        when(priceRulePortOut.findActiveSubscriptionRuleInParkingLot(
                data.vehicleTypeId(),
                data.ticketTypeId(),
                ORGANIZATION_ID,
                LOT_ID,
                requestedEffectiveFrom()
        )).thenReturn(Optional.of(ruleWithCardDeposit));
        when(voucherPortIn.quoteSubscriptionVoucher(
                eq("WELCOME10"),
                eq(data.customerId()),
                eq(data.ticketTypeId()),
                eq(LOT_ID),
                eq(new BigDecimal("190000")),
                any(Instant.class)
        )).thenReturn(new VoucherQuote(
                UUID.randomUUID(),
                "WELCOME10",
                new BigDecimal("19000"),
                new BigDecimal("171000")
        ));

        SubscriptionVoucherQuote quote = subscriptionUseCase.quoteOwnSubscriptionVoucher(request);

        assertEquals(new BigDecimal("50000"), request.getPhysicalCardDeposit());
        assertEquals(new BigDecimal("190000"), quote.baseAmount());
        assertEquals(new BigDecimal("171000"), quote.finalAmount());
    }

    @Test
    void shouldRejectCreateWhenVehicleDoesNotBelongToCustomer() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        CustomerVehicle vehicle = activeCustomerVehicle(data.customerVehicleId(), UUID.randomUUID(), data.vehicleTypeId());

        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(LOT_ID);
        parkingLot.setStatus(ParkingLotStatus.ACTIVE);
        when(parkingLotPortOut.findById(LOT_ID)).thenReturn(Optional.of(parkingLot));

        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        when(customerPortOut.findById(data.customerId())).thenReturn(Optional.of(activeApprovedCustomer(data.customerId())));
        when(customerVehiclePortOut.findById(data.customerVehicleId())).thenReturn(Optional.of(vehicle));

        assertThrows(BadRequestException.class, () -> subscriptionUseCase.createOwnSubscription(request));
        verify(subscriptionPortOut, never()).save(any(Subscription.class));
    }

    @Test
    void shouldRejectNewSubscriptionWhenTicketTypeIsNotOfferedAtLot() {
        TestData data = validTestData();
        Subscription request = createRequest(data.customerVehicleId(), data.ticketTypeId());
        ParkingLot lot = new ParkingLot();
        lot.setParkingLotId(LOT_ID);
        lot.setOrganizationId(ORGANIZATION_ID);
        lot.setStatus(ParkingLotStatus.ACTIVE);
        when(subscriptionAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(data.customerId());
        when(parkingLotPortOut.findById(LOT_ID)).thenReturn(Optional.of(lot));
        when(customerPortOut.findById(data.customerId())).thenReturn(Optional.of(activeApprovedCustomer(data.customerId())));
        when(customerVehiclePortOut.findById(data.customerVehicleId()))
                .thenReturn(Optional.of(activeCustomerVehicle(data.customerVehicleId(), data.customerId(), data.vehicleTypeId())));
        when(ticketTypePortOut.findById(data.ticketTypeId())).thenReturn(Optional.of(activeMonthlyTicketType(data.ticketTypeId())));

        assertThrows(ConflictException.class, () -> subscriptionUseCase.createOwnSubscription(request));
        verify(catalogAvailabilityPortOut).isTicketTypeEnabled(LOT_ID, data.ticketTypeId());
        verify(subscriptionPortOut, never()).save(any(Subscription.class));
    }

    @Test
    void shouldReturnFilteredSubscriptionsWithResolvedReadableCustomerId() {
        UUID requestedCustomerId = UUID.randomUUID();
        UUID readableCustomerId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        List<Subscription> expectedSubscriptions = List.of(new Subscription(), new Subscription());

        when(subscriptionAccessGuard.resolveCustomerIdForList(requestedCustomerId)).thenReturn(readableCustomerId);
        when(subscriptionPortOut.findAll(
                readableCustomerId,
                vehicleId,
                cardId,
                ticketTypeId,
                SubscriptionStatus.PENDING,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30),
                "SUB",
                java.util.Set.of()
        )).thenReturn(expectedSubscriptions);

        List<Subscription> subscriptions = subscriptionUseCase.getSubscriptions(
                requestedCustomerId,
                vehicleId,
                cardId,
                ticketTypeId,
                SubscriptionStatus.PENDING,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30),
                " SUB "
        );

        assertEquals(expectedSubscriptions, subscriptions);
    }

    @Test
    void shouldApproveSubscriptionAndCreateInvoiceWithoutBlockingOnCardInventory() {
        TestData data = validTestData();
        UUID partnerVehicleTypeId = UUID.randomUUID();
        UUID managerAccountId = UUID.randomUUID();
        Subscription pendingSubscription = pendingSubscription(data);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(pendingSubscription));
        mockValidSubscriptionPreparation(data);
        when(priceRulePortOut.findActiveSubscriptionRuleInParkingLot(
                data.vehicleTypeId(),
                data.ticketTypeId(),
                ORGANIZATION_ID,
                LOT_ID,
                pendingSubscription.getRequestedEffectiveFrom()
        )).thenReturn(Optional.of(subscriptionPriceRule(
                data.priceRuleId(), partnerVehicleTypeId, data.ticketTypeId())));
        when(subscriptionPortOut.existsOverlappingSubscriptionInParkingLot(data.customerVehicleId(), LOT_ID, pendingSubscription.getEffectiveFrom(), pendingSubscription.getEffectiveTo(), data.subscriptionId()))
                .thenReturn(false);
        when(zonePortOut.sumActiveCapacityByVehicleTypeIdAndParkingLotId(partnerVehicleTypeId, LOT_ID)).thenReturn(100L);
        when(subscriptionPortOut.countReservedOrActiveByVehicleTypeIdInParkingLot(data.vehicleTypeId(), LOT_ID)).thenReturn(10L);
        when(invoicePortOut.existsBySubscriptionIdAndStatusIn(eq(data.subscriptionId()), any(List.class))).thenReturn(false);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(managerAccountId);
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription approvedSubscription = subscriptionUseCase.approveSubscription(data.subscriptionId());

        verify(subscriptionAccessGuard).ensureCanApprove();
        assertEquals(SubscriptionStatus.PENDING_PAYMENT, approvedSubscription.getStatus());
        assertNull(approvedSubscription.getCardId());
        assertEquals(managerAccountId, approvedSubscription.getApprovedBy());
        verify(cardPortOut, never()).findFirstAvailableRegisteredInParkingLot(any(UUID.class));
        verify(cardPortOut, never()).save(any(Card.class));

        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoicePortOut).save(invoiceCaptor.capture());
        Invoice savedInvoice = invoiceCaptor.getValue();
        assertEquals(data.subscriptionId(), savedInvoice.getSubscriptionId());
        assertEquals(data.customerId(), savedInvoice.getCustomerId());
        assertEquals(new BigDecimal("140000"), savedInvoice.getAmount());
        assertEquals(InvoiceStatus.UNPAID, savedInvoice.getStatus());
        verify(parkingAllocationService).holdForApproval(
                eq(pendingSubscription), eq(partnerVehicleTypeId), any(Instant.class));
    }

    @Test
    void shouldApproveQrSubscriptionWithoutReservingPhysicalCard() {
        TestData data = validTestData();
        UUID managerAccountId = UUID.randomUUID();
        Subscription pendingSubscription = pendingSubscription(data);
        pendingSubscription.setPhysicalCardRequested(false);
        pendingSubscription.setPhysicalCardDeposit(BigDecimal.ZERO);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(pendingSubscription));
        mockValidSubscriptionPreparation(data);
        when(subscriptionPortOut.existsOverlappingSubscriptionInParkingLot(
                data.customerVehicleId(), LOT_ID, pendingSubscription.getEffectiveFrom(),
                pendingSubscription.getEffectiveTo(), data.subscriptionId())).thenReturn(false);
        when(zonePortOut.sumActiveCapacityByVehicleTypeIdAndParkingLotId(data.vehicleTypeId(), LOT_ID))
                .thenReturn(100L);
        when(subscriptionPortOut.countReservedOrActiveByVehicleTypeIdInParkingLot(data.vehicleTypeId(), LOT_ID))
                .thenReturn(10L);
        when(invoicePortOut.existsBySubscriptionIdAndStatusIn(eq(data.subscriptionId()), any(List.class)))
                .thenReturn(false);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(managerAccountId);
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription approvedSubscription = subscriptionUseCase.approveSubscription(data.subscriptionId());

        assertEquals(SubscriptionStatus.PENDING_PAYMENT, approvedSubscription.getStatus());
        assertNull(approvedSubscription.getCardId());
        verify(cardPortOut, never()).findFirstAvailableRegisteredInParkingLot(any(UUID.class));
        verify(cardPortOut, never()).save(any(Card.class));
    }

    @Test
    void shouldMarkSubscriptionPaymentCompletedWhenPaidInvoiceExists() {
        TestData data = validTestData();
        Subscription pendingPaymentSubscription = approvedSubscription(data, SubscriptionStatus.PENDING_PAYMENT);
        Invoice paidInvoice = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_PURCHASE);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(pendingPaymentSubscription));
        when(invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                data.subscriptionId(), InvoicePurpose.SUBSCRIPTION_PURCHASE, InvoiceStatus.PAID))
                .thenReturn(Optional.of(paidInvoice));
        when(invoicePortOut.findById(paidInvoice.getInvoiceId())).thenReturn(Optional.of(paidInvoice));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription updatedSubscription = subscriptionUseCase.markSubscriptionPaymentCompleted(data.subscriptionId());

        assertEquals(SubscriptionStatus.ACTIVE, updatedSubscription.getStatus());
        assertNull(updatedSubscription.getCardReceiptDate());
        verify(parkingAllocationService).activate(pendingPaymentSubscription);
        verify(subscriptionPortOut).save(pendingPaymentSubscription);
    }

    @Test
    void shouldActivateQrSubscriptionWhenPaymentIsCompleted() {
        TestData data = validTestData();
        Subscription pendingPaymentSubscription = approvedSubscription(data, SubscriptionStatus.PENDING_PAYMENT);
        pendingPaymentSubscription.setPhysicalCardRequested(false);
        pendingPaymentSubscription.setPhysicalCardDeposit(BigDecimal.ZERO);
        pendingPaymentSubscription.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.NOT_REQUESTED);
        pendingPaymentSubscription.setCardId(null);
        Invoice paidInvoice = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_PURCHASE);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(pendingPaymentSubscription));
        when(invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                data.subscriptionId(), InvoicePurpose.SUBSCRIPTION_PURCHASE, InvoiceStatus.PAID))
                .thenReturn(Optional.of(paidInvoice));
        when(invoicePortOut.findById(paidInvoice.getInvoiceId())).thenReturn(Optional.of(paidInvoice));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription updatedSubscription = subscriptionUseCase.markSubscriptionPaymentCompleted(data.subscriptionId());

        assertEquals(SubscriptionStatus.ACTIVE, updatedSubscription.getStatus());
        assertNull(updatedSubscription.getCardId());
        verify(parkingAllocationService).activate(pendingPaymentSubscription);
    }

    @Test
    void shouldRejectPaymentCompletedWhenPaidInvoiceDoesNotExist() {
        TestData data = validTestData();

        assertThrows(ConflictException.class, () -> subscriptionUseCase.markSubscriptionPaymentCompleted(data.subscriptionId()));
        verify(subscriptionPortOut, never()).save(any(Subscription.class));
    }

    @Test
    void shouldAssignReservedCardWhenPaidInvoiceExists() {
        TestData data = validTestData();
        UUID cardId = UUID.randomUUID();
        Subscription activeSubscriptionWithoutCard = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        activeSubscriptionWithoutCard.setPhysicalCardRequested(true);
        activeSubscriptionWithoutCard.setPhysicalCardDeposit(new BigDecimal("50000"));
        activeSubscriptionWithoutCard.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.WAITING_INVENTORY);
        Card reservedCard = availableCard(cardId, data.vehicleTypeId());
        LocalDate effectiveFrom = activeSubscriptionWithoutCard.getEffectiveFrom();
        LocalDate effectiveTo = activeSubscriptionWithoutCard.getEffectiveTo();
        Invoice cardDepositInvoice = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(activeSubscriptionWithoutCard));
        when(invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                data.subscriptionId(), InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT, InvoiceStatus.PAID))
                .thenReturn(Optional.of(cardDepositInvoice));
        when(cardPortOut.findFirstAvailableRegisteredInParkingLot(LOT_ID)).thenReturn(Optional.of(reservedCard));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription activeSubscription = subscriptionUseCase.assignReservedCard(data.subscriptionId());

        verify(subscriptionAccessGuard).ensureCanAssignCard();
        assertEquals(SubscriptionStatus.ACTIVE, activeSubscription.getStatus());
        assertEquals(cardId, activeSubscription.getCardId());
        assertNotNull(activeSubscription.getCardReceiptDate());
        assertEquals(effectiveFrom, activeSubscription.getEffectiveFrom());
        assertEquals(effectiveTo, activeSubscription.getEffectiveTo());
        assertEquals(CardStatus.ASSIGNED, reservedCard.getStatus());
        assertNotNull(reservedCard.getIssuedAt());
    }

    @Test
    void shouldCreateSeparatePhysicalCardDepositInvoiceForActiveQrSubscription() {
        TestData data = validTestData();
        Subscription activeSubscription = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        activeSubscription.setPhysicalCardRequested(false);
        activeSubscription.setPhysicalCardDeposit(BigDecimal.ZERO);
        activeSubscription.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.NOT_REQUESTED);
        PriceRule priceRule = subscriptionPriceRule(
                data.priceRuleId(), data.vehicleTypeId(), data.ticketTypeId());
        priceRule.setLostCardFee(new BigDecimal("50000"));

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(activeSubscription));
        when(invoicePortOut.existsBySubscriptionIdAndPurposeAndStatusIn(
                data.subscriptionId(), InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT, List.of(InvoiceStatus.UNPAID, InvoiceStatus.PAID)))
                .thenReturn(false);
        when(priceRulePortOut.findById(data.priceRuleId())).thenReturn(Optional.of(priceRule));
        when(customerVehiclePortOut.findById(data.customerVehicleId())).thenReturn(Optional.of(
                activeCustomerVehicle(data.customerVehicleId(), data.customerId(), data.vehicleTypeId())));
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Invoice invoice = subscriptionUseCase.requestMyPhysicalCard(data.subscriptionId());

        assertEquals(InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT, invoice.getPurpose());
        assertEquals(new BigDecimal("50000"), invoice.getFinalAmount());
        assertEquals(InvoiceStatus.UNPAID, invoice.getStatus());
        assertEquals(SubscriptionStatus.ACTIVE, activeSubscription.getStatus());
        assertEquals(PhysicalCardFulfillmentStatus.PAYMENT_PENDING, activeSubscription.getPhysicalCardStatus());
        assertEquals(new BigDecimal("50000"), activeSubscription.getPhysicalCardDeposit());
        assertNull(activeSubscription.getCardId());
        verify(subscriptionAccessGuard).ensureCanUpdateOwn(activeSubscription);
    }

    @Test
    void shouldReserveAvailableCardAfterPhysicalCardDepositPayment() {
        TestData data = validTestData();
        UUID cardId = UUID.randomUUID();
        Subscription activeSubscription = physicalCardPaymentPendingSubscription(data);
        Invoice paidDeposit = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT);
        Card availableCard = availableCard(cardId, data.vehicleTypeId());

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(activeSubscription));
        when(invoicePortOut.findById(paidDeposit.getInvoiceId())).thenReturn(Optional.of(paidDeposit));
        when(cardPortOut.findFirstAvailableRegisteredInParkingLot(LOT_ID)).thenReturn(Optional.of(availableCard));
        when(cardPortOut.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription updated = subscriptionUseCase.markSubscriptionInvoicePaymentCompleted(
                data.subscriptionId(), paidDeposit.getInvoiceId());

        assertEquals(SubscriptionStatus.ACTIVE, updated.getStatus());
        assertEquals(PhysicalCardFulfillmentStatus.RESERVED, updated.getPhysicalCardStatus());
        assertEquals(cardId, updated.getCardId());
        assertEquals(CardStatus.RESERVED, availableCard.getStatus());
        verify(parkingAllocationService, never()).activate(any(Subscription.class));
    }

    @Test
    void shouldKeepQrActiveAndWaitForInventoryAfterPhysicalCardDepositPayment() {
        TestData data = validTestData();
        Subscription activeSubscription = physicalCardPaymentPendingSubscription(data);
        Invoice paidDeposit = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(activeSubscription));
        when(invoicePortOut.findById(paidDeposit.getInvoiceId())).thenReturn(Optional.of(paidDeposit));
        when(cardPortOut.findFirstAvailableRegisteredInParkingLot(LOT_ID)).thenReturn(Optional.empty());
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription updated = subscriptionUseCase.markSubscriptionInvoicePaymentCompleted(
                data.subscriptionId(), paidDeposit.getInvoiceId());

        assertEquals(SubscriptionStatus.ACTIVE, updated.getStatus());
        assertEquals(PhysicalCardFulfillmentStatus.WAITING_INVENTORY, updated.getPhysicalCardStatus());
        assertNull(updated.getCardId());
        verify(cardPortOut, never()).save(any(Card.class));
        verify(parkingAllocationService, never()).activate(any(Subscription.class));
    }

    @Test
    void shouldQuoteRenewalFromNextDayUsingPublishedPriceWithoutPersistingChanges() {
        TestData data = validTestData();
        Subscription current = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        LocalDate expiry = current.getEffectiveTo();
        mockRenewalPricing(data, current);

        SubscriptionRenewalQuote quote = subscriptionUseCase.quoteMySubscriptionRenewal(
                data.subscriptionId(), data.ticketTypeId(), 2, null, false);

        assertEquals(expiry.plusDays(1), quote.effectiveFrom());
        assertEquals(expiry.plusDays(60), quote.effectiveTo());
        assertEquals(new BigDecimal("280000"), quote.ticketAmount());
        assertEquals(BigDecimal.ZERO, quote.physicalCardDeposit());
        assertEquals(BigDecimal.ZERO, quote.discountAmount());
        assertEquals(new BigDecimal("280000"), quote.finalAmount());
        assertEquals(expiry, current.getEffectiveTo());
        verify(subscriptionPortOut, never()).save(any(Subscription.class));
        verify(subscriptionRenewalPortOut, never()).save(any(SubscriptionRenewal.class));
        verify(invoicePortOut, never()).save(any(Invoice.class));
    }

    @Test
    void shouldCreateRenewalInvoiceWithoutCreatingAnotherSubscription() {
        TestData data = validTestData();
        Subscription current = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        LocalDate renewalStart = current.getEffectiveTo().plusDays(1);
        mockRenewalPricing(data, current);
        when(voucherPortIn.reserveSubscriptionVoucher(
                eq(null), eq(data.customerId()), eq(data.ticketTypeId()), eq(LOT_ID),
                eq(new BigDecimal("280000")), eq(data.subscriptionId()), any(UUID.class), any(Instant.class)))
                .thenReturn(VoucherQuote.withoutVoucher(new BigDecimal("280000")));
        when(invoicePortOut.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionRenewalPortOut.save(any(SubscriptionRenewal.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SubscriptionRenewalResult result = subscriptionUseCase.renewMySubscription(
                data.subscriptionId(), data.ticketTypeId(), 2, null, false, "renewal-request-1");

        assertEquals(data.subscriptionId(), result.renewal().getSubscriptionId());
        assertEquals(renewalStart, result.renewal().getEffectiveFrom());
        assertEquals(renewalStart.plusDays(59), result.renewal().getEffectiveTo());
        assertEquals(2, result.renewal().getPeriodQuantity());
        assertEquals(new BigDecimal("280000"), result.renewal().getTicketAmount());
        assertEquals(InvoicePurpose.SUBSCRIPTION_RENEWAL, result.invoice().getPurpose());
        assertEquals(data.subscriptionId(), result.invoice().getSubscriptionId());
        verify(subscriptionPortOut, never()).save(any(Subscription.class));
        verify(subscriptionAccessGuard).ensureCanUpdateOwn(current);
    }

    private void mockRenewalPricing(TestData data, Subscription current) {
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(LOT_ID);
        parkingLot.setOrganizationId(ORGANIZATION_ID);
        parkingLot.setStatus(ParkingLotStatus.ACTIVE);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(current));
        when(catalogAvailabilityPortOut.isTicketTypeEnabled(LOT_ID, data.ticketTypeId())).thenReturn(true);
        when(catalogAvailabilityPortOut.isVehicleTypeEnabled(LOT_ID, data.vehicleTypeId())).thenReturn(true);
        when(parkingLotPortOut.findById(LOT_ID)).thenReturn(Optional.of(parkingLot));
        when(customerPortOut.findById(data.customerId())).thenReturn(Optional.of(activeApprovedCustomer(data.customerId())));
        when(customerVehiclePortOut.findById(data.customerVehicleId()))
                .thenReturn(Optional.of(activeCustomerVehicle(data.customerVehicleId(), data.customerId(), data.vehicleTypeId())));
        when(ticketTypePortOut.findById(data.ticketTypeId())).thenReturn(Optional.of(activeMonthlyTicketType(data.ticketTypeId())));
        when(priceRulePortOut.findActiveSubscriptionRuleInParkingLot(
                data.vehicleTypeId(), data.ticketTypeId(), ORGANIZATION_ID, LOT_ID, current.getEffectiveTo().plusDays(1)))
                .thenReturn(Optional.of(subscriptionPriceRule(data.priceRuleId(), data.vehicleTypeId(), data.ticketTypeId())));
        when(voucherPortIn.quoteSubscriptionVoucher(
                eq(null), eq(data.customerId()), eq(data.ticketTypeId()), eq(LOT_ID),
                eq(new BigDecimal("280000")), any(Instant.class)))
                .thenReturn(VoucherQuote.withoutVoucher(new BigDecimal("280000")));
    }

    @Test
    void shouldCancelPendingRenewalAndReleaseItsInvoiceVoucherOnce() {
        UUID invoiceId = UUID.randomUUID();
        SubscriptionRenewal renewal = new SubscriptionRenewal();
        renewal.setInvoiceId(invoiceId);
        renewal.setStatus(SubscriptionRenewalStatus.PENDING_PAYMENT);
        when(subscriptionRenewalPortOut.findByInvoiceIdForUpdate(invoiceId)).thenReturn(Optional.of(renewal));

        subscriptionUseCase.cancelRenewalForInvoice(invoiceId);
        subscriptionUseCase.cancelRenewalForInvoice(invoiceId);

        assertEquals(SubscriptionRenewalStatus.CANCELLED, renewal.getStatus());
        verify(subscriptionRenewalPortOut).save(renewal);
        verify(voucherPortIn).releaseSubscriptionVoucherByInvoice(
                eq(invoiceId), eq("Renewal invoice was cancelled"), any(Instant.class));
    }

    @Test
    void shouldExtendExistingSubscriptionAndPreserveAccessIdentifiersAfterRenewalPayment() {
        TestData data = validTestData();
        UUID cardId = UUID.randomUUID();
        String qrAccessToken = "stable-renewal-qr";
        Subscription current = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        current.setCardId(cardId);
        current.setQrAccessToken(qrAccessToken);
        current.setPhysicalCardRequested(true);
        current.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.ASSIGNED);
        LocalDate previousEffectiveTo = current.getEffectiveTo();

        Invoice paidRenewalInvoice = paidInvoice(data, InvoicePurpose.SUBSCRIPTION_RENEWAL);
        SubscriptionRenewal renewal = new SubscriptionRenewal();
        renewal.setRenewalId(UUID.randomUUID());
        renewal.setSubscriptionId(data.subscriptionId());
        renewal.setInvoiceId(paidRenewalInvoice.getInvoiceId());
        renewal.setTicketTypeId(data.ticketTypeId());
        renewal.setPriceRuleId(data.priceRuleId());
        renewal.setPeriodQuantity(2);
        renewal.setEffectiveFrom(previousEffectiveTo.plusDays(1));
        renewal.setEffectiveTo(previousEffectiveTo.plusDays(60));
        renewal.setTicketAmount(new BigDecimal("280000"));
        renewal.setPhysicalCardRequested(true);
        renewal.setPhysicalCardDeposit(BigDecimal.ZERO);
        renewal.setStatus(SubscriptionRenewalStatus.PENDING_PAYMENT);

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(current));
        when(invoicePortOut.findById(paidRenewalInvoice.getInvoiceId()))
                .thenReturn(Optional.of(paidRenewalInvoice));
        when(subscriptionRenewalPortOut.findByInvoiceIdForUpdate(paidRenewalInvoice.getInvoiceId()))
                .thenReturn(Optional.of(renewal));
        when(subscriptionRenewalPortOut.save(any(SubscriptionRenewal.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(subscriptionPortOut.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Subscription updated = subscriptionUseCase.markSubscriptionInvoicePaymentCompleted(
                data.subscriptionId(), paidRenewalInvoice.getInvoiceId());

        assertEquals(data.subscriptionId(), updated.getSubscriptionId());
        assertEquals(renewal.getEffectiveTo(), updated.getEffectiveTo());
        assertEquals(cardId, updated.getCardId());
        assertEquals(qrAccessToken, updated.getQrAccessToken());
        assertEquals(SubscriptionRenewalStatus.SCHEDULED, renewal.getStatus());
        verify(parkingAllocationService).activate(updated);
    }

    @Test
    void shouldRejectRenewalAfterSubscriptionHasExpired() {
        TestData data = validTestData();
        Subscription expiredByDate = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        expiredByDate.setEffectiveTo(LocalDate.now(DateTimeUtils.VIETNAM_ZONE).minusDays(1));
        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(expiredByDate));

        assertThrows(ConflictException.class, () -> subscriptionUseCase.renewMySubscription(
                data.subscriptionId(), data.ticketTypeId(), 1, null, false, "expired-renewal"));

        verify(subscriptionPortOut, never()).save(any(Subscription.class));
    }

    @Test
    void shouldCancelPendingPaymentSubscriptionAndReleaseReservedCard() {
        TestData data = validTestData();
        UUID cardId = UUID.randomUUID();
        Subscription pendingPaymentSubscription = approvedSubscription(data, SubscriptionStatus.PENDING_PAYMENT);
        pendingPaymentSubscription.setCardId(cardId);
        pendingPaymentSubscription.setPhysicalCardRequested(true);
        pendingPaymentSubscription.setPhysicalCardDeposit(new BigDecimal("50000"));
        pendingPaymentSubscription.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.RESERVED);
        Invoice unpaidInvoice = unpaidInvoice(data);
        Card reservedCard = reservedCard(cardId, data.vehicleTypeId());

        when(subscriptionPortOut.findById(data.subscriptionId())).thenReturn(Optional.of(pendingPaymentSubscription));
        when(invoicePortOut.findFirstBySubscriptionIdAndStatus(data.subscriptionId(), InvoiceStatus.UNPAID))
                .thenReturn(Optional.of(unpaidInvoice));
        when(cardPortOut.findById(cardId)).thenReturn(Optional.of(reservedCard));
        when(subscriptionPortOut.save(any(Subscription.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Subscription cancelledSubscription = subscriptionUseCase.cancelSubscription(data.subscriptionId());

        verify(subscriptionAccessGuard).ensureCanCancel(pendingPaymentSubscription);
        assertEquals(SubscriptionStatus.CANCELLED, cancelledSubscription.getStatus());
        assertNull(cancelledSubscription.getCardId());
        assertEquals(InvoiceStatus.CANCELLED, unpaidInvoice.getStatus());
        assertEquals(CardStatus.AVAILABLE, reservedCard.getStatus());
        verify(invoicePortOut).save(unpaidInvoice);
        verify(cardPortOut).save(reservedCard);
    }

    private void mockValidSubscriptionPreparation(TestData data) {
        when(catalogAvailabilityPortOut.isTicketTypeEnabled(LOT_ID, data.ticketTypeId())).thenReturn(true);
        when(catalogAvailabilityPortOut.isVehicleTypeEnabled(LOT_ID, data.vehicleTypeId())).thenReturn(true);
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(LOT_ID);
        parkingLot.setOrganizationId(ORGANIZATION_ID);
        parkingLot.setStatus(ParkingLotStatus.ACTIVE);
        when(parkingLotPortOut.findById(LOT_ID)).thenReturn(Optional.of(parkingLot));
        when(customerPortOut.findById(data.customerId())).thenReturn(Optional.of(activeApprovedCustomer(data.customerId())));
        when(customerVehiclePortOut.findById(data.customerVehicleId()))
                .thenReturn(Optional.of(activeCustomerVehicle(data.customerVehicleId(), data.customerId(), data.vehicleTypeId())));
        when(ticketTypePortOut.findById(data.ticketTypeId())).thenReturn(Optional.of(activeMonthlyTicketType(data.ticketTypeId())));
        when(priceRulePortOut.findActiveSubscriptionRuleInParkingLot(
                data.vehicleTypeId(), data.ticketTypeId(), ORGANIZATION_ID, LOT_ID, requestedEffectiveFrom()))
                .thenReturn(Optional.of(subscriptionPriceRule(data.priceRuleId(), data.vehicleTypeId(), data.ticketTypeId())));
    }

    private Subscription createRequest(UUID customerVehicleId, UUID ticketTypeId) {
        Subscription subscription = new Subscription();
        subscription.setCustomerVehicleId(customerVehicleId);
        subscription.setParkingLotId(LOT_ID);
        subscription.setTicketTypeId(ticketTypeId);
        subscription.setRequestedEffectiveFrom(requestedEffectiveFrom());
        return subscription;
    }

    private Subscription pendingSubscription(TestData data) {
        Subscription subscription = createRequest(data.customerVehicleId(), data.ticketTypeId());
        subscription.setSubscriptionId(data.subscriptionId());
        subscription.setCustomerId(data.customerId());
        subscription.setPriceRuleId(data.priceRuleId());
        subscription.setEffectiveFrom(requestedEffectiveFrom());
        subscription.setEffectiveTo(requestedEffectiveFrom().plusDays(29));
        subscription.setPrice(new BigDecimal("140000"));
        subscription.setPhysicalCardRequested(false);
        subscription.setPhysicalCardDeposit(BigDecimal.ZERO);
        subscription.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.NOT_REQUESTED);
        subscription.setStatus(SubscriptionStatus.PENDING);
        return subscription;
    }

    private Subscription approvedSubscription(TestData data, SubscriptionStatus status) {
        Subscription subscription = pendingSubscription(data);
        subscription.setStatus(status);
        subscription.setApprovedBy(UUID.randomUUID());
        subscription.setApprovedAt(Instant.now());
        subscription.setCardId(null);
        return subscription;
    }

    private Subscription physicalCardPaymentPendingSubscription(TestData data) {
        Subscription subscription = approvedSubscription(data, SubscriptionStatus.ACTIVE);
        subscription.setPhysicalCardRequested(true);
        subscription.setPhysicalCardDeposit(new BigDecimal("50000"));
        subscription.setPhysicalCardStatus(PhysicalCardFulfillmentStatus.PAYMENT_PENDING);
        return subscription;
    }

    private Customer activeApprovedCustomer(UUID customerId) {
        Customer customer = new Customer();
        customer.setCustomerId(customerId);
        customer.setStatus(CustomerStatus.ACTIVE);
        customer.setApprovalStatus(CustomerApprovalStatus.APPROVED);
        return customer;
    }

    private CustomerVehicle activeCustomerVehicle(UUID customerVehicleId, UUID customerId, UUID vehicleTypeId) {
        CustomerVehicle customerVehicle = new CustomerVehicle();
        customerVehicle.setCustomerVehicleId(customerVehicleId);
        customerVehicle.setCustomerId(customerId);
        customerVehicle.setVehicleTypeId(vehicleTypeId);
        customerVehicle.setLicensePlate("59A1-12345");
        customerVehicle.setStatus(CustomerVehicleStatus.ACTIVE);
        return customerVehicle;
    }

    private TicketType activeMonthlyTicketType(UUID ticketTypeId) {
        TicketType ticketType = new TicketType();
        ticketType.setTicketTypeId(ticketTypeId);
        ticketType.setOrganizationId(ORGANIZATION_ID);
        ticketType.setCode("MONTHLY");
        ticketType.setDurationDays(30);
        ticketType.setStatus(TicketTypeStatus.ACTIVE);
        return ticketType;
    }

    private PriceRule subscriptionPriceRule(UUID priceRuleId, UUID vehicleTypeId, UUID ticketTypeId) {
        PriceRule priceRule = new PriceRule();
        priceRule.setPriceRuleId(priceRuleId);
        priceRule.setVehicleTypeId(vehicleTypeId);
        priceRule.setTicketTypeId(ticketTypeId);
        priceRule.setBasePrice(new BigDecimal("140000"));
        priceRule.setPriority(1);
        priceRule.setIsActive(true);
        return priceRule;
    }

    private Card availableCard(UUID cardId, UUID vehicleTypeId) {
        Card card = new Card();
        card.setCardId(cardId);
        card.setCardNumber("V001");
        card.setUid("RFID-001");
        card.setCardTypeId(UUID.randomUUID());
        card.setParkingLotId(LOT_ID);
        card.setStatus(CardStatus.AVAILABLE);
        return card;
    }

    private Card reservedCard(UUID cardId, UUID vehicleTypeId) {
        Card card = availableCard(cardId, vehicleTypeId);
        card.setStatus(CardStatus.RESERVED);
        return card;
    }

    private Invoice unpaidInvoice(TestData data) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setInvoiceNo("INV-001");
        invoice.setCustomerId(data.customerId());
        invoice.setSubscriptionId(data.subscriptionId());
        invoice.setAmount(new BigDecimal("140000"));
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setFinalAmount(new BigDecimal("140000"));
        invoice.setStatus(InvoiceStatus.UNPAID);
        invoice.setIssuedAt(Instant.now());
        return invoice;
    }

    private Invoice paidInvoice(TestData data, InvoicePurpose purpose) {
        Invoice invoice = unpaidInvoice(data);
        invoice.setPurpose(purpose);
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(Instant.now());
        return invoice;
    }

    private LocalDate requestedEffectiveFrom() {
        return LocalDate.now(DateTimeUtils.VIETNAM_ZONE).plusDays(4);
    }

    private TestData validTestData() {
        return new TestData(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }

    private record TestData(
            UUID customerId,
            UUID customerVehicleId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            UUID priceRuleId,
            UUID subscriptionId
    ) {
    }
}
