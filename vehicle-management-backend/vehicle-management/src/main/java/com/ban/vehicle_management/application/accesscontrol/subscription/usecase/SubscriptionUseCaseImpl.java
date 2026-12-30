package com.ban.vehicle_management.application.accesscontrol.subscription.usecase;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.authorization.SubscriptionAccessGuard;
import com.ban.vehicle_management.application.accesscontrol.subscription.config.SubscriptionTimeProperties;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionVoucherQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionSpaceSelection;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalResult;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.in.SubscriptionPortIn;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionRenewalPortOut;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.catalog.voucher.model.result.VoucherQuote;
import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.application.catalog.voucher.port.in.VoucherPortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.application.parking.allocation.SubscriptionParkingAllocationService;
import com.ban.vehicle_management.application.parking.allocation.SubscriptionRegistrationHoldService;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.people.customer.port.out.CustomerPortOut;
import com.ban.vehicle_management.application.people.customervehicle.port.out.CustomerVehiclePortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.accesscontrol.card.policy.CardPolicy;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.SubscriptionRenewal;
import com.ban.vehicle_management.domain.accesscontrol.subscription.policy.SubscriptionPolicy;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.common.licenseplate.LicensePlatePolicy;
import com.ban.vehicle_management.domain.common.licenseplate.LicensePlateResolution;
import com.ban.vehicle_management.domain.billing.invoice.policy.InvoicePolicy;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.people.customer.model.Customer;
import com.ban.vehicle_management.domain.people.customervehicle.model.CustomerVehicle;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.InvoicePurpose;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.PhysicalCardFulfillmentStatus;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionRenewalStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerVehicleStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionUseCaseImpl implements SubscriptionPortIn {
    private com.ban.vehicle_management.application.parking.allocation.SubscriptionRenewalCapacityService renewalCapacity;
    @org.springframework.beans.factory.annotation.Autowired
    public void setRenewalCapacity(com.ban.vehicle_management.application.parking.allocation.SubscriptionRenewalCapacityService value) { renewalCapacity = value; }


    private static final Set<String> ALLOWED_SUBSCRIPTION_TICKET_CODES =
            Set.of("MONTHLY", "QUARTERLY", "YEARLY", "FREE");

    private static final DateTimeFormatter INVOICE_NO_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyyMMddHHmmss");

    private static final List<InvoiceStatus> ACTIVE_INVOICE_STATUSES = List.of(
            InvoiceStatus.UNPAID,
            InvoiceStatus.PAID
    );

    private static final int DEFAULT_OWN_LIST_LIMIT = 100;
    private static final int MAX_OWN_LIST_LIMIT = 200;

    private final SubscriptionPortOut subscriptionPortOut;
    private final SubscriptionRenewalPortOut subscriptionRenewalPortOut;
    private final CustomerVehiclePortOut customerVehiclePortOut;
    private final CustomerPortOut customerPortOut;
    private final TicketTypePortOut ticketTypePortOut;
    private final PriceRulePortOut priceRulePortOut;
    private final CardPortOut cardPortOut;
    private final InvoicePortOut invoicePortOut;
    private final VoucherPortIn voucherPortIn;
    private final ZonePortOut zonePortOut;
    private final ParkingLotPortOut parkingLotPortOut;
    private final ParkingLotCatalogAvailabilityPortOut catalogAvailabilityPortOut;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final SubscriptionAccessGuard subscriptionAccessGuard;
    private final NotificationPortIn notificationPortIn;
    private final SubscriptionParkingAllocationService parkingAllocationService;
    private final SubscriptionRegistrationHoldService registrationHoldService;
    private final Duration registrationHoldDuration;
    private final Duration allocationHoldDuration;
    private final Duration spaceSelectionDuration;
    private final SubscriptionPolicy subscriptionPolicy = new SubscriptionPolicy();
    private final CardPolicy cardPolicy = new CardPolicy();
    private final InvoicePolicy invoicePolicy = new InvoicePolicy();

    public SubscriptionUseCaseImpl(
            SubscriptionPortOut subscriptionPortOut,
            SubscriptionRenewalPortOut subscriptionRenewalPortOut,
            CustomerVehiclePortOut customerVehiclePortOut,
            CustomerPortOut customerPortOut,
            TicketTypePortOut ticketTypePortOut,
            PriceRulePortOut priceRulePortOut,
            CardPortOut cardPortOut,
            InvoicePortOut invoicePortOut,
            VoucherPortIn voucherPortIn,
            ZonePortOut zonePortOut,
            ParkingLotPortOut parkingLotPortOut,
            ParkingLotCatalogAvailabilityPortOut catalogAvailabilityPortOut,
            CurrentAccountPortIn currentAccountPortIn,
            SubscriptionAccessGuard subscriptionAccessGuard,
            NotificationPortIn notificationPortIn,
            SubscriptionParkingAllocationService parkingAllocationService,
            SubscriptionRegistrationHoldService registrationHoldService,
            SubscriptionTimeProperties timeProperties
    ) {
        this.subscriptionPortOut = subscriptionPortOut;
        this.subscriptionRenewalPortOut = subscriptionRenewalPortOut;
        this.customerVehiclePortOut = customerVehiclePortOut;
        this.customerPortOut = customerPortOut;
        this.ticketTypePortOut = ticketTypePortOut;
        this.priceRulePortOut = priceRulePortOut;
        this.cardPortOut = cardPortOut;
        this.invoicePortOut = invoicePortOut;
        this.voucherPortIn = voucherPortIn;
        this.zonePortOut = zonePortOut;
        this.parkingLotPortOut = parkingLotPortOut;
        this.catalogAvailabilityPortOut = catalogAvailabilityPortOut;
        this.currentAccountPortIn = currentAccountPortIn;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.notificationPortIn = notificationPortIn;
        this.parkingAllocationService = parkingAllocationService;
        this.registrationHoldService = registrationHoldService;
        this.registrationHoldDuration = timeProperties == null ? Duration.ofMinutes(5) : timeProperties.getRegistrationHoldTimeout();
        this.allocationHoldDuration = timeProperties == null
                ? Duration.ofHours(48) : timeProperties.getPaymentTimeout();
        this.spaceSelectionDuration = timeProperties == null
                ? Duration.ofHours(24) : timeProperties.getSpaceSelectionTimeout();
    }

    @Override
    @Transactional
    public Subscription createOwnSubscription(Subscription subscription) {
        return createOwnSubscription(subscription, null);
    }

    @Override
    @Transactional
    public Subscription createOwnSubscription(Subscription subscription, String idempotencyKey) {
        return createOwnSubscription(subscription, idempotencyKey, null);
    }

    @Override
    @Transactional
    public Subscription createOwnSubscription(Subscription subscription, String idempotencyKey, UUID parkingSpaceId) {
        return createOwnSubscription(subscription, idempotencyKey, parkingSpaceId, null);
    }

    @Override
    @Transactional
    public Subscription createOwnSubscription(Subscription subscription, String idempotencyKey, UUID parkingSpaceId, UUID holdId) {
        subscriptionAccessGuard.ensureCanCreateOwn();
        UUID customerId = subscriptionAccessGuard.resolveCurrentApprovedCustomerId();
        subscription.setCustomerId(customerId);

        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        Subscription existing = findIdempotentSubscription(customerId, normalizedKey);
        if (existing != null) {
            return existing;
        }

        subscription.setIdempotencyKey(normalizedKey);
        try {
            return createPendingSubscription(subscription, parkingSpaceId, holdId);
        } catch (DataIntegrityViolationException idempotentConflict) {
            Subscription raced = findIdempotentSubscription(customerId, normalizedKey);
            if (raced != null) {
                return raced;
            }
            throw idempotentConflict;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionRegistrationSpaces previewOwnRegistrationSpaces(Subscription subscription) {
        subscriptionAccessGuard.ensureCanCreateOwn();
        subscription.setCustomerId(subscriptionAccessGuard.resolveCurrentApprovedCustomerId());
        subscription.setSubscriptionId(UUID.randomUUID());
        SubscriptionPreparedData preparedData = prepareSubscriptionData(subscription);
        subscription.setPriceRuleId(preparedData.priceRule().getPriceRuleId());
        preparePeriodPricing(subscription, preparedData);
        subscriptionPolicy.initializeNewSubscription(subscription,
                totalDurationDays(subscription, preparedData.ticketType()), currentDate());
        return parkingAllocationService.previewRegistrationSpaces(subscription, preparedData.priceRule().getVehicleTypeId());
    }

    @Override
    @Transactional
    public SubscriptionRegistrationSpaces holdOwnRegistrationSpace(Subscription subscription, UUID requestId, UUID parkingSpaceId) {
        subscriptionAccessGuard.ensureCanCreateOwn();
        subscription.setCustomerId(subscriptionAccessGuard.resolveCurrentApprovedCustomerId());
        subscription.setSubscriptionId(UUID.randomUUID());
        SubscriptionPreparedData preparedData = prepareSubscriptionData(subscription, registrationHoldService.hasValidRequestHold(subscription, requestId));
        subscription.setPriceRuleId(preparedData.priceRule().getPriceRuleId());
        preparePeriodPricing(subscription, preparedData);
        subscriptionPolicy.initializeNewSubscription(subscription,
                totalDurationDays(subscription, preparedData.ticketType()), currentDate());
        return registrationHoldService.hold(subscription, preparedData.priceRule().getVehicleTypeId(), requestId,
                parkingSpaceId, Instant.now().plus(registrationHoldDuration));
    }

    @Override
    @Transactional
    public void releaseOwnRegistrationSpace(UUID holdId) {
        subscriptionAccessGuard.ensureCanCreateOwn();
        registrationHoldService.release(subscriptionAccessGuard.resolveCurrentApprovedCustomerId(), holdId);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionVoucherQuote quoteOwnSubscriptionVoucher(Subscription subscription) {
        subscriptionAccessGuard.ensureCanCreateOwn();
        subscription.setCustomerId(subscriptionAccessGuard.resolveCurrentApprovedCustomerId());
        subscription.setSubscriptionId(UUID.randomUUID());

        SubscriptionPreparedData preparedData = prepareSubscriptionData(subscription);
        subscription.setPriceRuleId(preparedData.priceRule().getPriceRuleId());
        preparePeriodPricing(subscription, preparedData);
        subscriptionPolicy.initializeNewSubscription(
                subscription,
                totalDurationDays(subscription, preparedData.ticketType()),
                currentDate()
        );

        VoucherQuote voucherQuote = applyVoucherQuote(subscription, preparedData, Instant.now());
        return new SubscriptionVoucherQuote(
                voucherQuote.voucherCode(),
                subscriptionChargeBase(subscription),
                voucherQuote.discountAmount(),
                voucherQuote.finalAmount()
        );
    }

    @Override
    @Transactional
    public Subscription createSubscriptionForCustomer(Subscription subscription) {
        subscriptionAccessGuard.ensureCanCreateAll();
        subscriptionAccessGuard.ensureCanCreateAtParkingLot(subscription.getParkingLotId());
        requireField(subscription.getCustomerId(), "customerId");
        return createPendingSubscription(subscription, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Subscription getSubscriptionById(UUID subscriptionId) {
        Subscription subscription = findSubscriptionOrThrow(subscriptionId);
        subscriptionAccessGuard.ensureCanRead(subscription);
        return subscription;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subscription> getMySubscriptions(Integer limit) {
        UUID customerId = java.util.Objects.requireNonNull(subscriptionAccessGuard.resolveOwnCustomerId());
        int resolvedLimit = limit == null ? DEFAULT_OWN_LIST_LIMIT : Math.min(Math.max(limit, 1), MAX_OWN_LIST_LIMIT);
        return subscriptionPortOut.findOwnSubscriptions(customerId, resolvedLimit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subscription> getSubscriptions(
            UUID customerId,
            UUID customerVehicleId,
            UUID cardId,
            UUID ticketTypeId,
            com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus status,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String keyword
    ) {
        UUID readableCustomerId = subscriptionAccessGuard.resolveCustomerIdForList(customerId);
        return subscriptionPortOut.findAll(
                readableCustomerId,
                customerVehicleId,
                cardId,
                ticketTypeId,
                status,
                effectiveFrom,
                effectiveTo,
                normalizeKeyword(keyword),
                subscriptionAccessGuard.visibleParkingLotIdsForList()
        );
    }

    @Override
    @Transactional
    public Subscription updatePendingSubscription(UUID subscriptionId, Subscription requestedSubscription) {
        Subscription existingSubscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdate(existingSubscription);

        existingSubscription.setCustomerVehicleId(requestedSubscription.getCustomerVehicleId());
        existingSubscription.setTicketTypeId(requestedSubscription.getTicketTypeId());
        existingSubscription.setRequestedEffectiveFrom(requestedSubscription.getRequestedEffectiveFrom());
        existingSubscription.setRequestedVoucherCode(requestedSubscription.getRequestedVoucherCode());
        existingSubscription.setPeriodQuantity(normalizePeriodQuantity(requestedSubscription.getPeriodQuantity()));
        existingSubscription.setPhysicalCardRequested(normalizePhysicalCardRequested(
                requestedSubscription.getPhysicalCardRequested()));

        SubscriptionPreparedData preparedData = prepareSubscriptionData(existingSubscription);
        existingSubscription.setPriceRuleId(preparedData.priceRule().getPriceRuleId());
        preparePeriodPricing(existingSubscription, preparedData);
        applyVoucherQuote(existingSubscription, preparedData, Instant.now());

        subscriptionPolicy.preparePendingUpdate(
                existingSubscription,
                totalDurationDays(existingSubscription, preparedData.ticketType()),
                currentDate()
        );

        ensureNoOverlappingSubscription(existingSubscription, subscriptionId);
        if (parkingAllocationService != null) {
            parkingAllocationService.release(subscriptionId, true);
        }
        Subscription savedSubscription = subscriptionPortOut.save(existingSubscription);
        return reserveRegistrationSpace(savedSubscription, preparedData, null);
    }

    @Override
    @Transactional
    public Subscription approveSubscription(UUID subscriptionId) {
        subscriptionAccessGuard.ensureCanApprove();

        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanOperate(subscription);
        Instant now = Instant.now();
        LocalDate today = currentDate();

        if (today.isAfter(subscription.getRequestedEffectiveFrom())) {
            subscriptionPolicy.reject(
                    subscription,
                    "Approval deadline expired",
                    currentAccountPortIn.getCurrentAccountIdOrThrow(),
                    now
            );
            Subscription rejectedSubscription = subscriptionPortOut.save(subscription);
            notifySubscriptionRejected(rejectedSubscription);
            return rejectedSubscription;
        }

        boolean existingHeldRight = parkingAllocationService != null && parkingAllocationService.hasValidHeldRight(subscription);
        SubscriptionPreparedData preparedData = prepareSubscriptionData(subscription, existingHeldRight);
        ensureNoOverlappingSubscription(subscription, subscriptionId);
        if (parkingAllocationService == null) ensureCapacityAvailable(subscription.getParkingLotId(),
                preparedData.priceRule().getVehicleTypeId(),
                preparedData.customerVehicle().getVehicleTypeId());

        if (invoicePortOut.existsBySubscriptionIdAndStatusIn(subscriptionId, ACTIVE_INVOICE_STATUSES)) {
            throw new ConflictException("Active invoice already exists for subscription");
        }

        VoucherQuote voucherQuote = applyVoucherQuote(subscription, preparedData, now);
        BigDecimal invoiceFinalAmount = voucherQuote.finalAmount();
        subscriptionPolicy.approve(
                subscription,
                currentAccountPortIn.getCurrentAccountIdOrThrow(),
                now,
                today,
                null,
                invoiceFinalAmount
        );

        if (parkingAllocationService != null) {
            TrackingMode allocationMode = parkingAllocationService.holdForApproval(subscription,
                    preparedData.priceRule().getVehicleTypeId(), now.plus(allocationHoldDuration));
            if (allocationMode == TrackingMode.SPACE && subscription.getSpaceSelectionConfirmedAt() == null) {
                Duration timeout = subscription.getStatus()
                        == com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.PENDING_PAYMENT
                        ? allocationHoldDuration : spaceSelectionDuration;
                subscriptionPolicy.requireSpaceSelection(subscription, now.plus(timeout));
            } else if (subscription.getStatus()
                    == com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.ACTIVE) {
                parkingAllocationService.activate(subscription);
            }
        }

        Subscription approvedSubscription = subscriptionPortOut.save(subscription);
        Invoice invoice = invoicePortOut.save(buildSubscriptionInvoice(
                approvedSubscription,
                preparedData.customerVehicle(),
                voucherQuote.discountAmount(),
                now
        ));
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            completePhysicalCardFulfillment(approvedSubscription);
            approvedSubscription = subscriptionPortOut.save(approvedSubscription);
        }
        if (voucherQuote.voucherId() != null) {
            voucherPortIn.reserveSubscriptionVoucher(
                    voucherQuote.voucherCode(),
                    approvedSubscription.getCustomerId(),
                    approvedSubscription.getTicketTypeId(),
                    approvedSubscription.getParkingLotId(),
                    subscriptionChargeBase(approvedSubscription),
                    approvedSubscription.getSubscriptionId(),
                    invoice.getInvoiceId(),
                    now
            );
            if (invoice.getStatus() == InvoiceStatus.PAID) {
                voucherPortIn.redeemSubscriptionVoucher(
                        approvedSubscription.getSubscriptionId(),
                        approvedSubscription.getParkingLotId(),
                        now
                );
            }
        }
        notifySubscriptionApproved(approvedSubscription);
        notifySubscriptionInvoiceCreated(invoice);

        return approvedSubscription;
    }

    @Override
    @Transactional
    public Subscription rejectSubscription(UUID subscriptionId, String reason) {
        subscriptionAccessGuard.ensureCanReject();

        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanOperate(subscription);
        subscriptionPolicy.reject(
                subscription,
                reason,
                currentAccountPortIn.getCurrentAccountIdOrThrow(),
                Instant.now()
        );

        if (parkingAllocationService != null) {
            parkingAllocationService.release(subscriptionId, true);
        }

        Subscription rejectedSubscription = subscriptionPortOut.save(subscription);
        notifySubscriptionRejected(rejectedSubscription);
        return rejectedSubscription;
    }

    @Override
    @Transactional
    public Subscription markSubscriptionPaymentCompleted(UUID subscriptionId) {
        Invoice invoice = invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                        subscriptionId,
                        InvoicePurpose.SUBSCRIPTION_PURCHASE,
                        InvoiceStatus.PAID
                )
                .orElseGet(() -> invoicePortOut.findFirstBySubscriptionIdAndStatus(
                                subscriptionId, InvoiceStatus.PAID)
                        .orElseThrow(() -> new ConflictException("Paid invoice not found for subscription")));
        return markSubscriptionInvoicePaymentCompleted(subscriptionId, invoice.getInvoiceId());
    }

    @Override
    @Transactional
    public Subscription markSubscriptionInvoicePaymentCompleted(UUID subscriptionId, UUID invoiceId) {
        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        Invoice invoice = invoicePortOut.findById(invoiceId)
                .filter(candidate -> subscriptionId.equals(candidate.getSubscriptionId()))
                .filter(candidate -> candidate.getStatus() == InvoiceStatus.PAID)
                .orElseThrow(() -> new ConflictException("Paid invoice not found for subscription"));

        if (invoice.getPurpose() == InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT) {
            completePhysicalCardFulfillment(subscription);
            return subscriptionPortOut.save(subscription);
        }
        if (invoice.getPurpose() == InvoicePurpose.SUBSCRIPTION_RENEWAL) {
            return completeRenewalPayment(subscription, invoice);
        }
        if (invoice.getPurpose() != null
                && invoice.getPurpose() != InvoicePurpose.SUBSCRIPTION_PURCHASE) {
            throw new ConflictException("Invoice does not complete a subscription purchase");
        }

        Instant now = Instant.now();
        voucherPortIn.redeemSubscriptionVoucher(subscriptionId, subscription.getParkingLotId(), now);
        if (Boolean.TRUE.equals(subscription.getSpaceSelectionRequired()) && subscription.getSpaceSelectionConfirmedAt() == null) {
            subscriptionPolicy.requireSpaceSelection(subscription, now.plus(spaceSelectionDuration));
            parkingAllocationService.extendSpaceHold(subscriptionId, now.plus(spaceSelectionDuration));
        }
        subscriptionPolicy.markPaymentCompleted(subscription);
        completePhysicalCardFulfillment(subscription);
        if (parkingAllocationService != null
                && subscription.getStatus()
                == com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.ACTIVE) {
            parkingAllocationService.activate(subscription);
        }
        Subscription savedSubscription = subscriptionPortOut.save(subscription);
        notifySubscriptionPaymentCompleted(savedSubscription);
        return savedSubscription;
    }

    @Override
    @Transactional
    public void cancelRenewalForInvoice(UUID invoiceId) {
        subscriptionRenewalPortOut.findByInvoiceIdForUpdate(invoiceId)
                .filter(renewal -> renewal.getStatus() == SubscriptionRenewalStatus.PENDING_PAYMENT)
                .ifPresent(renewal -> {
                    renewal.setStatus(SubscriptionRenewalStatus.CANCELLED);
                    subscriptionRenewalPortOut.save(renewal);
                    voucherPortIn.releaseSubscriptionVoucherByInvoice(
                            invoiceId, "Renewal invoice was cancelled", Instant.now());
                });
    }

    private Subscription completeRenewalPayment(Subscription subscription, Invoice invoice) {
        SubscriptionRenewal renewal = subscriptionRenewalPortOut.findByInvoiceIdForUpdate(invoice.getInvoiceId())
                .orElseThrow(() -> new ConflictException("Subscription renewal not found for paid invoice"));
        if (renewal.getStatus() == SubscriptionRenewalStatus.APPLIED
                || renewal.getStatus() == SubscriptionRenewalStatus.SCHEDULED) {
            return subscription;
        }
        if (renewal.getStatus() != SubscriptionRenewalStatus.PENDING_PAYMENT) {
            throw new ConflictException("Subscription renewal is not awaiting payment");
        }

        if (renewalCapacity != null) renewalCapacity.consume(subscription, renewal.getRenewalId(),
                renewal.getEffectiveFrom(), renewal.getEffectiveTo());
        Instant now = Instant.now();
        voucherPortIn.redeemSubscriptionVoucherByInvoice(
                invoice.getInvoiceId(), subscription.getParkingLotId(), now);

        if (subscription.getEffectiveTo() == null
                || subscription.getEffectiveTo().isBefore(renewal.getEffectiveTo())) {
            subscription.setEffectiveTo(renewal.getEffectiveTo());
        }
        if (Boolean.TRUE.equals(renewal.getPhysicalCardRequested())
                && !Boolean.TRUE.equals(subscription.getPhysicalCardRequested())
                && subscription.getPhysicalCardStatus() == PhysicalCardFulfillmentStatus.NOT_REQUESTED) {
            subscriptionPolicy.requestPhysicalCard(subscription, renewal.getPhysicalCardDeposit());
            completePhysicalCardFulfillment(subscription);
        }

        if (!renewal.getEffectiveFrom().isAfter(currentDate())) {
            applyRenewalTerms(subscription, renewal);
            renewal.setStatus(SubscriptionRenewalStatus.APPLIED);
            renewal.setAppliedAt(now);
        } else {
            renewal.setStatus(SubscriptionRenewalStatus.SCHEDULED);
        }
        subscriptionRenewalPortOut.save(renewal);
        Subscription savedSubscription = subscriptionPortOut.save(subscription);
        if (parkingAllocationService != null) {
            parkingAllocationService.activate(savedSubscription);
        }
        notifySubscriptionPaymentCompleted(savedSubscription);
        return savedSubscription;
    }

    private void applyRenewalTerms(Subscription subscription, SubscriptionRenewal renewal) {
        subscription.setTicketTypeId(renewal.getTicketTypeId());
        subscription.setPriceRuleId(renewal.getPriceRuleId());
        subscription.setPeriodQuantity(renewal.getPeriodQuantity());
        subscription.setPrice(renewal.getTicketAmount());
        subscription.setRequestedVoucherCode(renewal.getVoucherCode());
    }

    @Override
    @Transactional
    public Invoice requestMyPhysicalCard(UUID subscriptionId) {
        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdateOwn(subscription);

        if (invoicePortOut.existsBySubscriptionIdAndPurposeAndStatusIn(
                subscriptionId,
                InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT,
                ACTIVE_INVOICE_STATUSES
        )) {
            throw new ConflictException("Physical card deposit invoice already exists");
        }

        PriceRule priceRule = priceRulePortOut.findById(subscription.getPriceRuleId())
                .orElseThrow(() -> new NotFoundException("Subscription price rule not found"));
        BigDecimal deposit = priceRule.getLostCardFee() == null
                ? BigDecimal.ZERO : priceRule.getLostCardFee();
        subscriptionPolicy.requestPhysicalCard(subscription, deposit);

        CustomerVehicle customerVehicle = customerVehiclePortOut.findById(subscription.getCustomerVehicleId())
                .orElseThrow(() -> new NotFoundException("Customer vehicle not found"));
        Instant now = Instant.now();
        Invoice invoice = invoicePortOut.save(buildPhysicalCardDepositInvoice(
                subscription, customerVehicle, now));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            completePhysicalCardFulfillment(subscription);
        }
        subscriptionPortOut.save(subscription);
        notifySubscriptionInvoiceCreated(invoice);
        return invoice;
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionRenewalQuote quoteMySubscriptionRenewal(
            UUID subscriptionId,
            UUID ticketTypeId,
            Integer periodQuantity,
            String voucherCode,
            Boolean physicalCardRequested
    ) {
        Subscription currentSubscription = findSubscriptionOrThrow(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdateOwn(currentSubscription);
        return prepareRenewal(
                currentSubscription,
                ticketTypeId,
                periodQuantity,
                voucherCode,
                physicalCardRequested
        ).quote();
    }

    @Override
    @Transactional
    public SubscriptionRenewalResult renewMySubscription(
            UUID subscriptionId,
            UUID ticketTypeId,
            Integer periodQuantity,
            String voucherCode,
            Boolean physicalCardRequested,
            String idempotencyKey
    ) {
        Subscription currentSubscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdateOwn(currentSubscription);

        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        if (normalizedKey != null) {
            SubscriptionRenewal existing = subscriptionRenewalPortOut
                    .findBySubscriptionIdAndIdempotencyKey(subscriptionId, normalizedKey)
                    .orElse(null);
            if (existing != null) {
                Invoice invoice = invoicePortOut.findById(existing.getInvoiceId())
                        .orElseThrow(() -> new NotFoundException("Renewal invoice not found"));
                return new SubscriptionRenewalResult(existing, invoice);
            }
        }
        if (subscriptionRenewalPortOut.findLiveBySubscriptionId(subscriptionId).isPresent()) {
            throw new ConflictException("Subscription already has a renewal awaiting payment");
        }

        RenewalPreparation preparation = prepareRenewal(
                currentSubscription,
                ticketTypeId,
                periodQuantity,
                voucherCode,
                physicalCardRequested
        );
        Instant now = Instant.now();
        UUID renewalId = UUID.randomUUID();
        Invoice invoice = invoicePortOut.save(buildRenewalInvoice(
                currentSubscription,
                preparation,
                now
        ));

        VoucherQuote reservedVoucher = voucherPortIn.reserveSubscriptionVoucher(
                preparation.quote().voucherCode(),
                currentSubscription.getCustomerId(),
                preparation.ticketType().getTicketTypeId(),
                currentSubscription.getParkingLotId(),
                preparation.quote().ticketAmount(),
                currentSubscription.getSubscriptionId(),
                invoice.getInvoiceId(),
                now
        );

        SubscriptionRenewal renewal = new SubscriptionRenewal();
        renewal.setRenewalId(renewalId);
        renewal.setSubscriptionId(currentSubscription.getSubscriptionId());
        renewal.setInvoiceId(invoice.getInvoiceId());
        renewal.setTicketTypeId(preparation.ticketType().getTicketTypeId());
        renewal.setPriceRuleId(preparation.priceRule().getPriceRuleId());
        renewal.setPeriodQuantity(normalizePeriodQuantity(periodQuantity));
        renewal.setEffectiveFrom(preparation.quote().effectiveFrom());
        renewal.setEffectiveTo(preparation.quote().effectiveTo());
        renewal.setTicketAmount(preparation.quote().ticketAmount());
        renewal.setPhysicalCardDeposit(preparation.quote().physicalCardDeposit());
        renewal.setDiscountAmount(reservedVoucher.discountAmount());
        renewal.setFinalAmount(preparation.quote().ticketAmount()
                .add(preparation.quote().physicalCardDeposit())
                .subtract(reservedVoucher.discountAmount()));
        renewal.setVoucherCode(reservedVoucher.voucherCode());
        renewal.setPhysicalCardRequested(preparation.requestsNewPhysicalCard());
        renewal.setStatus(SubscriptionRenewalStatus.PENDING_PAYMENT);
        renewal.setIdempotencyKey(normalizedKey);
        SubscriptionRenewal savedRenewal = subscriptionRenewalPortOut.save(renewal);
        if (renewalCapacity != null) renewalCapacity.reserve(currentSubscription, savedRenewal.getRenewalId(),
                savedRenewal.getEffectiveFrom(), savedRenewal.getEffectiveTo(), now.plus(allocationHoldDuration));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            completeRenewalPayment(currentSubscription, invoice);
            savedRenewal = subscriptionRenewalPortOut.findByInvoiceIdForUpdate(invoice.getInvoiceId())
                    .orElse(savedRenewal);
        }
        notifySubscriptionInvoiceCreated(invoice);
        return new SubscriptionRenewalResult(savedRenewal, invoice);
    }

    private RenewalPreparation prepareRenewal(
            Subscription currentSubscription,
            UUID ticketTypeId,
            Integer periodQuantity,
            String voucherCode,
            Boolean physicalCardRequested
    ) {

        if (renewalCapacity != null) renewalCapacity.requireOffered(currentSubscription);
        LocalDate businessDate = currentDate();
        if (currentSubscription.getStatus()
                != com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.ACTIVE) {
            throw new ConflictException("Only an active subscription can be renewed");
        }
        if (currentSubscription.getEffectiveTo() == null
                || currentSubscription.getEffectiveTo().isBefore(businessDate)) {
            throw new ConflictException("Expired subscription cannot be renewed; create a new subscription instead");
        }

        Subscription candidate = new Subscription();
        candidate.setSubscriptionId(currentSubscription.getSubscriptionId());
        candidate.setParkingLotId(currentSubscription.getParkingLotId());
        candidate.setCustomerId(currentSubscription.getCustomerId());
        candidate.setCustomerVehicleId(currentSubscription.getCustomerVehicleId());
        candidate.setTicketTypeId(ticketTypeId);
        candidate.setPeriodQuantity(periodQuantity);
        candidate.setRequestedVoucherCode(voucherCode);
        candidate.setRequestedEffectiveFrom(currentSubscription.getEffectiveTo().plusDays(1));
        candidate.setPhysicalCardRequested(false);

        SubscriptionPreparedData preparedData = prepareSubscriptionData(candidate);
        int periods = normalizePeriodQuantity(periodQuantity);
        BigDecimal ticketAmount = preparedData.priceRule().getBasePrice()
                .multiply(BigDecimal.valueOf(periods));
        LocalDate effectiveFrom = currentSubscription.getEffectiveTo().plusDays(1);
        LocalDate effectiveTo = effectiveFrom.plusDays(
                Math.multiplyExact(preparedData.ticketType().getDurationDays(), periods) - 1L);

        boolean alreadyRequested = Boolean.TRUE.equals(currentSubscription.getPhysicalCardRequested())
                || currentSubscription.getCardId() != null
                || (currentSubscription.getPhysicalCardStatus() != null
                && currentSubscription.getPhysicalCardStatus() != PhysicalCardFulfillmentStatus.NOT_REQUESTED);
        boolean requestsNewCard = Boolean.TRUE.equals(physicalCardRequested) && !alreadyRequested;
        BigDecimal cardDeposit = requestsNewCard && preparedData.priceRule().getLostCardFee() != null
                ? preparedData.priceRule().getLostCardFee()
                : BigDecimal.ZERO;
        if (cardDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("physicalCardDeposit must not be negative");
        }

        VoucherQuote voucherQuote = voucherPortIn.quoteSubscriptionVoucher(
                voucherCode,
                currentSubscription.getCustomerId(),
                preparedData.ticketType().getTicketTypeId(),
                currentSubscription.getParkingLotId(),
                ticketAmount,
                Instant.now()
        );
        SubscriptionRenewalQuote quote = new SubscriptionRenewalQuote(
                effectiveFrom,
                effectiveTo,
                ticketAmount,
                cardDeposit,
                voucherQuote.voucherCode(),
                voucherQuote.discountAmount(),
                voucherQuote.finalAmount().add(cardDeposit),
                alreadyRequested,
                alreadyRequested && currentSubscription.getPhysicalCardStatus()
                        != PhysicalCardFulfillmentStatus.ASSIGNED
        );
        return new RenewalPreparation(
                preparedData.ticketType(),
                preparedData.priceRule(),
                quote,
                requestsNewCard
        );
    }

    @Override
    @Transactional
    public Subscription assignReservedCard(UUID subscriptionId) {
        subscriptionAccessGuard.ensureCanAssignCard();

        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanOperate(subscription);

        ensurePhysicalCardDepositPaid(subscription);

        Card reservedCard;
        if (subscription.getCardId() == null) {
            reservedCard = cardPortOut.findFirstAvailableRegisteredInParkingLot(subscription.getParkingLotId())
                    .orElseThrow(() -> new ConflictException("No available registered card"));
            cardPolicy.reserve(reservedCard);
            subscription.setCardId(reservedCard.getCardId());
        } else {
            reservedCard = cardPortOut.findById(subscription.getCardId())
                    .orElseThrow(() -> new NotFoundException("Reserved card not found"));
        }
        ensureCardBelongsToSubscriptionLot(reservedCard, subscription);

        Instant now = Instant.now();
        cardPolicy.assignReserved(reservedCard, now);
        subscriptionPolicy.assignReservedCard(
                subscription,
                currentDate()
        );

        cardPortOut.save(reservedCard);
        return subscriptionPortOut.save(subscription);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionSpaceSelection getMySpaceSelection(UUID subscriptionId) {
        Subscription subscription = findSubscriptionOrThrow(subscriptionId);
        subscriptionAccessGuard.ensureCanReadOwn(subscription);
        ensureSpaceSelectionAvailable(subscription);
        UUID vehicleTypeId = subscriptionPortOut.findOperationalVehicleTypeIdBySubscriptionId(subscriptionId)
                .orElseThrow(() -> new ConflictException("Subscription vehicle type is unavailable"));
        return parkingAllocationService.getSpaceSelection(subscription, vehicleTypeId);
    }

    @Override
    @Transactional
    public SubscriptionSpaceSelection selectMyParkingSpace(UUID subscriptionId, UUID parkingSpaceId) {
        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdateOwn(subscription);
        ensureSpaceSelectionAvailable(subscription);
        UUID vehicleTypeId = subscriptionPortOut.findOperationalVehicleTypeIdBySubscriptionId(subscriptionId)
                .orElseThrow(() -> new ConflictException("Subscription vehicle type is unavailable"));
        parkingAllocationService.changeHeldSpace(subscription, parkingSpaceId, vehicleTypeId);
        return parkingAllocationService.getSpaceSelection(subscription, vehicleTypeId);
    }

    @Override
    @Transactional
    public Subscription confirmMySpaceSelection(UUID subscriptionId) {
        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanUpdateOwn(subscription);
        ensureSpaceSelectionAvailable(subscription);
        parkingAllocationService.activate(subscription);
        subscriptionPolicy.confirmSpaceSelection(subscription, Instant.now());
        return subscriptionPortOut.save(subscription);
    }

    private void ensureSpaceSelectionAvailable(Subscription subscription) {
        if (!Boolean.TRUE.equals(subscription.getSpaceSelectionRequired())
                || subscription.getSpaceSelectionConfirmedAt() != null) {
            throw new ConflictException("Subscription is not waiting for parking space selection");
        }
        if (subscription.getStatus()
                != com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.PENDING_SPACE) {
            throw new ConflictException("Complete subscription payment before selecting a parking space");
        }
    }

    @Override
    @Transactional
    public int finalizeExpiredSpaceSelections(Instant now) {
        if (now == null) {
            throw new BadRequestException("now must not be null");
        }
        List<Subscription> subscriptions = subscriptionPortOut.findExpiredSpaceSelectionsForUpdate(now);
        for (Subscription subscription : subscriptions) {
            parkingAllocationService.activate(subscription);
            subscriptionPolicy.confirmSpaceSelection(subscription, now);
            subscriptionPortOut.save(subscription);
        }
        return subscriptions.size();
    }

    @Override
    @Transactional
    public Subscription cancelSubscription(UUID subscriptionId) {
        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanCancel(subscription);

        if (subscription.getStatus() == com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus.PENDING_PAYMENT) {
            Invoice unpaidInvoice = invoicePortOut.findFirstBySubscriptionIdAndStatus(subscriptionId, InvoiceStatus.UNPAID)
                    .orElseThrow(() -> new ConflictException("Unpaid invoice not found for subscription"));

            invoicePolicy.cancel(unpaidInvoice);
            invoicePortOut.save(unpaidInvoice);
            voucherPortIn.releaseSubscriptionVoucher(
                    subscriptionId,
                    "Subscription payment was cancelled",
                    Instant.now()
            );

            if (subscription.getCardId() != null) {
                Card reservedCard = cardPortOut.findById(subscription.getCardId())
                        .orElseThrow(() -> new NotFoundException("Reserved card not found"));
                ensureCardBelongsToSubscriptionLot(reservedCard, subscription);
                cardPolicy.release(reservedCard);
                cardPortOut.save(reservedCard);
                subscription.setCardId(null);
            }
        }

        subscriptionPolicy.cancelBeforeRefundWorkflow(subscription);
        if (parkingAllocationService != null) {
            parkingAllocationService.release(subscriptionId, true);
        }
        Subscription cancelledSubscription = subscriptionPortOut.save(subscription);
        notifySubscriptionCancelled(cancelledSubscription);
        return cancelledSubscription;
    }

    @Override
    @Transactional
    public Subscription expireSubscription(UUID subscriptionId) {
        subscriptionAccessGuard.ensureCanExpire();

        Subscription subscription = findSubscriptionForUpdate(subscriptionId);
        subscriptionAccessGuard.ensureCanOperate(subscription);
        subscriptionPolicy.expire(subscription, currentDate());

        if (parkingAllocationService != null) {
            parkingAllocationService.release(subscriptionId, false);
        }

        Subscription expiredSubscription = subscriptionPortOut.save(subscription);
        notifySubscriptionExpired(expiredSubscription);
        return expiredSubscription;
    }

    private Subscription createPendingSubscription(Subscription subscription, UUID parkingSpaceId, UUID holdId) {
        subscription.setSubscriptionId(UUID.randomUUID());

        boolean existingHeldRight = registrationHoldService != null && registrationHoldService.hasValidHold(subscription, holdId);
        SubscriptionPreparedData preparedData = prepareSubscriptionData(subscription, existingHeldRight);
        subscription.setPriceRuleId(preparedData.priceRule().getPriceRuleId());
        preparePeriodPricing(subscription, preparedData);
        applyVoucherQuote(subscription, preparedData, Instant.now());

        subscriptionPolicy.initializeNewSubscription(
                subscription,
                totalDurationDays(subscription, preparedData.ticketType()),
                currentDate()
        );

        ensureNoOverlappingSubscription(subscription, null);
        Subscription savedSubscription = subscriptionPortOut.save(subscription);
        if (holdId != null) {
            registrationHoldService.claim(savedSubscription, holdId, parkingSpaceId,
                    DateTimeUtils.startOfNextDayInVietnam(savedSubscription.getRequestedEffectiveFrom()));
            subscriptionPolicy.confirmRegistrationSpaceSelection(savedSubscription, Instant.now());
            savedSubscription = subscriptionPortOut.save(savedSubscription);
        } else {
            savedSubscription = reserveRegistrationSpace(savedSubscription, preparedData, parkingSpaceId);
        }
        notifySubscriptionCreated(savedSubscription);
        return savedSubscription;
    }

    private Subscription reserveRegistrationSpace(Subscription subscription, SubscriptionPreparedData preparedData,
            UUID parkingSpaceId) {
        if (parkingAllocationService != null && parkingAllocationService.holdForRegistration(subscription,
                preparedData.priceRule().getVehicleTypeId(), parkingSpaceId,
                DateTimeUtils.startOfNextDayInVietnam(subscription.getRequestedEffectiveFrom()))) {
            subscriptionPolicy.confirmRegistrationSpaceSelection(subscription, Instant.now());
            return subscriptionPortOut.save(subscription);
        }
        if (parkingAllocationService != null)
            parkingAllocationService.holdForApproval(subscription, preparedData.priceRule().getVehicleTypeId(),
                    DateTimeUtils.startOfNextDayInVietnam(subscription.getRequestedEffectiveFrom()));
        return subscription;
    }

    private SubscriptionPreparedData prepareSubscriptionData(Subscription subscription) {
        return prepareSubscriptionData(subscription, false);
    }

    private SubscriptionPreparedData prepareSubscriptionData(Subscription subscription, boolean existingHeldRight) {
        ParkingLot parkingLot = requireActiveParkingLot(subscription.getParkingLotId());
        Customer customer = findActiveApprovedCustomer(subscription.getCustomerId());

        CustomerVehicle customerVehicle = customerVehiclePortOut.findById(subscription.getCustomerVehicleId())
                .orElseThrow(() -> new NotFoundException("Customer vehicle not found"));

        if (!customer.getCustomerId().equals(customerVehicle.getCustomerId())) {
            throw new BadRequestException("Customer vehicle does not belong to customer");
        }

        if (customerVehicle.getStatus() != CustomerVehicleStatus.ACTIVE) {
            throw new ConflictException("Customer vehicle is not active");
        }

        TicketType ticketType = findActiveSubscriptionTicketType(subscription.getTicketTypeId());
        if (!parkingLot.getOrganizationId().equals(ticketType.getOrganizationId())) {
            throw new BadRequestException("Ticket type does not belong to the selected parking lot Partner");
        }
        if (!catalogAvailabilityPortOut.isTicketTypeEnabled(parkingLot.getParkingLotId(), ticketType.getTicketTypeId())) {
            throw new ConflictException("Ticket type is not offered at this parking lot");
        }
        if (!existingHeldRight && !catalogAvailabilityPortOut.isVehicleTypeEnabled(parkingLot.getParkingLotId(), customerVehicle.getVehicleTypeId())) {
            throw new ConflictException("Vehicle type is not accepted at this parking lot");
        }

        PriceRule priceRule = priceRulePortOut.findActiveSubscriptionRuleInParkingLot(
                        customerVehicle.getVehicleTypeId(),
                        ticketType.getTicketTypeId(),
                        parkingLot.getOrganizationId(),
                        parkingLot.getParkingLotId(),
                        subscription.getRequestedEffectiveFrom()
                )
                .orElseThrow(() -> new NotFoundException("Active subscription price rule not found"));

        if (priceRule.getBasePrice() == null || priceRule.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Subscription price rule price is invalid");
        }

        if (!existingHeldRight && parkingAllocationService != null)
            parkingAllocationService.requireNewRegistration(subscription, priceRule.getVehicleTypeId());
        return new SubscriptionPreparedData(customer, customerVehicle, ticketType, priceRule);
    }

    private ParkingLot requireActiveParkingLot(UUID parkingLotId) {
        requireField(parkingLotId, "parkingLotId");
        ParkingLot parkingLot = parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found"));
        if (parkingLot.getStatus() != ParkingLotStatus.ACTIVE) {
            throw new ConflictException("Parking lot is not active");
        }
        return parkingLot;
    }

    private void ensureCardBelongsToSubscriptionLot(Card card, Subscription subscription) {
        if (subscription.getParkingLotId() == null
                || !subscription.getParkingLotId().equals(card.getParkingLotId())) {
            throw new ConflictException("Reserved card does not belong to the subscription parking lot");
        }
    }

    private Customer findActiveApprovedCustomer(UUID customerId) {
        requireField(customerId, "customerId");

        Customer customer = customerPortOut.findById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer not found"));

        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new ConflictException("Customer is not active");
        }

        if (customer.getApprovalStatus() != CustomerApprovalStatus.APPROVED) {
            throw new ConflictException("Customer is not approved");
        }

        return customer;
    }

    private TicketType findActiveSubscriptionTicketType(UUID ticketTypeId) {
        requireField(ticketTypeId, "ticketTypeId");

        TicketType ticketType = ticketTypePortOut.findById(ticketTypeId)
                .orElseThrow(() -> new NotFoundException("Ticket type not found"));

        if (ticketType.getStatus() != TicketTypeStatus.ACTIVE) {
            throw new ConflictException("Ticket type is not active");
        }

        if (ticketType.getDurationDays() == null || ticketType.getDurationDays() <= 0) {
            throw new BadRequestException("Ticket type durationDays must be greater than zero");
        }

        if (ticketType.getCode() == null || !ALLOWED_SUBSCRIPTION_TICKET_CODES.contains(ticketType.getCode().trim().toUpperCase())) {
            throw new BadRequestException("Subscription only accepts MONTHLY, QUARTERLY, YEARLY or FREE ticket type");
        }

        return ticketType;
    }

    private void ensureNoOverlappingSubscription(Subscription subscription, UUID excludedSubscriptionId) {
        if (subscriptionPortOut.existsOverlappingSubscriptionInParkingLot(
                subscription.getCustomerVehicleId(),
                subscription.getParkingLotId(),
                subscription.getEffectiveFrom(),
                subscription.getEffectiveTo(),
                excludedSubscriptionId
        )) {
            throw new ConflictException("Customer vehicle already has an active or pending subscription in this period");
        }
    }

    private void ensureCapacityAvailable(UUID parkingLotId, UUID partnerVehicleTypeId, UUID canonicalVehicleTypeId) {
        long activeCapacity = zonePortOut.sumActiveCapacityByVehicleTypeIdAndParkingLotId(
                partnerVehicleTypeId, parkingLotId);
        if (activeCapacity <= 0) {
            throw new ConflictException("No active zone capacity available for vehicle type");
        }

        long usedCapacity = subscriptionPortOut.countReservedOrActiveByVehicleTypeIdInParkingLot(
                canonicalVehicleTypeId, parkingLotId);
        if (usedCapacity >= activeCapacity) {
            throw new ConflictException("No available subscription capacity for vehicle type");
        }
    }

    private VoucherQuote applyVoucherQuote(
            Subscription subscription,
            SubscriptionPreparedData preparedData,
            Instant now
    ) {
        if (subscription.getRequestedVoucherCode() == null || subscription.getRequestedVoucherCode().isBlank()) {
            subscription.setRequestedVoucherCode(null);
            return VoucherQuote.withoutVoucher(subscriptionChargeBase(subscription));
        }
        VoucherQuote quote = voucherPortIn.quoteSubscriptionVoucher(
                subscription.getRequestedVoucherCode(),
                subscription.getCustomerId(),
                preparedData.ticketType().getTicketTypeId(),
                subscription.getParkingLotId(),
                subscriptionChargeBase(subscription),
                now
        );
        subscription.setRequestedVoucherCode(quote.voucherCode());
        return quote;
    }

    private void preparePeriodPricing(Subscription subscription, SubscriptionPreparedData preparedData) {
        int periodQuantity = normalizePeriodQuantity(subscription.getPeriodQuantity());
        subscription.setPeriodQuantity(periodQuantity);
        boolean physicalCardRequested = normalizePhysicalCardRequested(subscription.getPhysicalCardRequested());
        subscription.setPhysicalCardRequested(physicalCardRequested);
        BigDecimal cardDeposit = physicalCardRequested && preparedData.priceRule().getLostCardFee() != null
                ? preparedData.priceRule().getLostCardFee()
                : BigDecimal.ZERO;
        if (cardDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("physicalCardDeposit must not be negative");
        }
        subscription.setPhysicalCardDeposit(cardDeposit);
        subscription.setPrice(preparedData.priceRule().getBasePrice().multiply(BigDecimal.valueOf(periodQuantity)));
    }

    private boolean normalizePhysicalCardRequested(Boolean physicalCardRequested) {
        return physicalCardRequested == null || physicalCardRequested;
    }

    private BigDecimal subscriptionChargeBase(Subscription subscription) {
        BigDecimal deposit = subscription.getPhysicalCardDeposit() == null
                ? BigDecimal.ZERO
                : subscription.getPhysicalCardDeposit();
        return subscription.getPrice().add(deposit);
    }

    private int normalizePeriodQuantity(Integer periodQuantity) {
        int normalized = periodQuantity == null ? SubscriptionPolicy.MIN_PERIOD_QUANTITY : periodQuantity;
        if (normalized < SubscriptionPolicy.MIN_PERIOD_QUANTITY
                || normalized > SubscriptionPolicy.MAX_PERIOD_QUANTITY) {
            throw new BadRequestException("periodQuantity must be between "
                    + SubscriptionPolicy.MIN_PERIOD_QUANTITY + " and "
                    + SubscriptionPolicy.MAX_PERIOD_QUANTITY);
        }
        return normalized;
    }

    private int totalDurationDays(Subscription subscription, TicketType ticketType) {
        int periodQuantity = normalizePeriodQuantity(subscription.getPeriodQuantity());
        try {
            return Math.multiplyExact(ticketType.getDurationDays(), periodQuantity);
        } catch (ArithmeticException exception) {
            throw new BadRequestException("Subscription duration is too large");
        }
    }

    private Invoice buildSubscriptionInvoice(
            Subscription subscription,
            CustomerVehicle customerVehicle,
            BigDecimal discountAmount,
            Instant now
    ) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setCustomerId(subscription.getCustomerId());
        invoice.setSubscriptionId(subscription.getSubscriptionId());
        invoice.setPurpose(InvoicePurpose.SUBSCRIPTION_PURCHASE);
        invoice.setParkingLotId(subscription.getParkingLotId());
        invoice.setAmount(subscriptionChargeBase(subscription));
        invoice.setDiscountAmount(discountAmount);
        LicensePlateResolution plate = new LicensePlatePolicy().resolve(customerVehicle.getLicensePlate(), null);
        invoice.setLicensePlateNormalizedSnapshot(plate.normalized());
        invoice.setLicensePlateDisplaySnapshot(plate.display());
        invoice.setLicensePlateFormatSnapshot(plate.format().name());
        invoice.setLicensePlateFormatVersion(LicensePlatePolicy.FORMAT_VERSION);

        invoicePolicy.initializeNewInvoice(
                invoice,
                generateInvoiceNo(invoice.getInvoiceId(), now),
                now
        );

        return invoice;
    }

    private Invoice buildPhysicalCardDepositInvoice(
            Subscription subscription,
            CustomerVehicle customerVehicle,
            Instant now
    ) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setCustomerId(subscription.getCustomerId());
        invoice.setSubscriptionId(subscription.getSubscriptionId());
        invoice.setParkingLotId(subscription.getParkingLotId());
        invoice.setPurpose(InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT);
        invoice.setAmount(subscription.getPhysicalCardDeposit());
        invoice.setDiscountAmount(BigDecimal.ZERO);
        LicensePlateResolution plate = new LicensePlatePolicy().resolve(customerVehicle.getLicensePlate(), null);
        invoice.setLicensePlateNormalizedSnapshot(plate.normalized());
        invoice.setLicensePlateDisplaySnapshot(plate.display());
        invoice.setLicensePlateFormatSnapshot(plate.format().name());
        invoice.setLicensePlateFormatVersion(LicensePlatePolicy.FORMAT_VERSION);
        invoicePolicy.initializeNewInvoice(invoice, generateInvoiceNo(invoice.getInvoiceId(), now), now);
        return invoice;
    }

    private Invoice buildRenewalInvoice(
            Subscription subscription,
            RenewalPreparation preparation,
            Instant now
    ) {
        CustomerVehicle customerVehicle = customerVehiclePortOut.findById(subscription.getCustomerVehicleId())
                .orElseThrow(() -> new NotFoundException("Customer vehicle not found"));
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(UUID.randomUUID());
        invoice.setCustomerId(subscription.getCustomerId());
        invoice.setSubscriptionId(subscription.getSubscriptionId());
        invoice.setParkingLotId(subscription.getParkingLotId());
        invoice.setPurpose(InvoicePurpose.SUBSCRIPTION_RENEWAL);
        invoice.setAmount(preparation.quote().ticketAmount()
                .add(preparation.quote().physicalCardDeposit()));
        invoice.setDiscountAmount(preparation.quote().discountAmount());
        LicensePlateResolution plate = new LicensePlatePolicy().resolve(customerVehicle.getLicensePlate(), null);
        invoice.setLicensePlateNormalizedSnapshot(plate.normalized());
        invoice.setLicensePlateDisplaySnapshot(plate.display());
        invoice.setLicensePlateFormatSnapshot(plate.format().name());
        invoice.setLicensePlateFormatVersion(LicensePlatePolicy.FORMAT_VERSION);
        invoicePolicy.initializeNewInvoice(invoice, generateInvoiceNo(invoice.getInvoiceId(), now), now);
        return invoice;
    }

    private void completePhysicalCardFulfillment(Subscription subscription) {
        if (!Boolean.TRUE.equals(subscription.getPhysicalCardRequested())
                || subscription.getPhysicalCardStatus() != PhysicalCardFulfillmentStatus.PAYMENT_PENDING) {
            return;
        }

        var availableCard = cardPortOut.findFirstAvailableRegisteredInParkingLot(subscription.getParkingLotId());
        if (availableCard.isEmpty()) {
            subscriptionPolicy.waitForPhysicalCardInventory(subscription);
            return;
        }

        Card card = availableCard.get();
        ensureCardBelongsToSubscriptionLot(card, subscription);
        cardPolicy.reserve(card);
        cardPortOut.save(card);
        subscriptionPolicy.reservePhysicalCard(subscription, card.getCardId());
    }

    private void ensurePhysicalCardDepositPaid(Subscription subscription) {
        boolean separateDepositPaid = invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                subscription.getSubscriptionId(),
                InvoicePurpose.SUBSCRIPTION_CARD_DEPOSIT,
                InvoiceStatus.PAID
        ).isPresent();
        boolean purchasePaid = invoicePortOut.findFirstBySubscriptionIdAndPurposeAndStatus(
                subscription.getSubscriptionId(),
                InvoicePurpose.SUBSCRIPTION_PURCHASE,
                InvoiceStatus.PAID
        ).isPresent();
        if (!separateDepositPaid && !purchasePaid) {
            throw new ConflictException("Paid physical card deposit not found for subscription");
        }
    }

    private String generateInvoiceNo(UUID invoiceId, Instant now) {
        String suffix = invoiceId.toString()
                .replace("-", "")
                .substring(0, 8)
                .toUpperCase();

        return "INV-" + now.atZone(DateTimeUtils.getAppZone()).format(INVOICE_NO_TIME_FORMATTER) + "-" + suffix;
    }

    private Subscription findSubscriptionOrThrow(UUID subscriptionId) {
        return subscriptionPortOut.findById(subscriptionId)
                .orElseThrow(() -> new NotFoundException("Subscription not found"));
    }

    private Subscription findSubscriptionForUpdate(UUID subscriptionId) {
        requireField(subscriptionId, "subscriptionId");
        return subscriptionPortOut.findByIdForUpdate(subscriptionId)
                .or(() -> subscriptionPortOut.findById(subscriptionId))
                .orElseThrow(() -> new NotFoundException("Subscription not found"));
    }

    private Subscription findIdempotentSubscription(UUID customerId, String idempotencyKey) {
        if (idempotencyKey == null) {
            return null;
        }
        return subscriptionPortOut.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey).orElse(null);
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        String normalized = idempotencyKey.trim();
        if (normalized.length() > 100) {
            throw new BadRequestException("Idempotency-Key must not exceed 100 characters");
        }
        return normalized;
    }

    private LocalDate currentDate() {
        return LocalDate.now(DateTimeUtils.VIETNAM_ZONE);
    }

    private String normalizeKeyword(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.trim();
    }

    private void requireField(Object value, String fieldName) {
        if (value == null) {
            throw new BadRequestException(fieldName + " must not be null");
        }
    }

    private void notifySubscriptionCreated(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_REQUESTED,
                "Đăng ký vé đã được gửi",
                "Yêu cầu đăng ký vé của bạn đã được ghi nhận và đang chờ duyệt."
        );
    }

    private void notifySubscriptionApproved(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_APPROVED,
                "Đăng ký vé được duyệt",
                "Đăng ký vé của bạn đã được duyệt. Vui lòng thanh toán hóa đơn để hoàn tất kích hoạt."
        );
    }

    private void notifySubscriptionRejected(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_REJECTED,
                "Đăng ký vé bị từ chối",
                "Đăng ký vé của bạn chưa được duyệt. Vui lòng kiểm tra lý do và cập nhật lại nếu cần."
        );
    }

    private void notifySubscriptionPaymentCompleted(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_PAYMENT_COMPLETED,
                "Đăng ký vé đã thanh toán",
                "Thanh toán đăng ký vé đã hoàn tất. Vé của bạn sẽ được kích hoạt theo quy trình cấp thẻ."
        );
    }

    private void notifySubscriptionCancelled(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_CANCELLED,
                "Đăng ký vé đã hủy",
                "Đăng ký vé của bạn đã được hủy."
        );
    }

    private void notifySubscriptionExpired(Subscription subscription) {
        sendCustomerNotification(
                subscription,
                NotificationType.SUBSCRIPTION_EXPIRED,
                "Vé đăng ký đã hết hạn",
                "Vé đăng ký của bạn đã hết hạn. Vui lòng gia hạn hoặc đăng ký vé mới nếu cần."
        );
    }

    private void notifySubscriptionInvoiceCreated(Invoice invoice) {
        if (notificationPortIn == null) {
            return;
        }
        invoicePortOut.findCustomerAccountIdByInvoiceId(invoice.getInvoiceId())
                .ifPresent(accountId -> notificationPortIn.sendWebNotification(new SendNotificationCommand(
                        accountId,
                        NotificationType.INVOICE_CREATED,
                        "Hóa đơn đăng ký vé",
                        "Hóa đơn " + invoice.getInvoiceNo() + " cho đăng ký vé đã được tạo.",
                        "billing",
                        "invoices",
                        invoice.getInvoiceId()
                )));
    }

    private void sendCustomerNotification(
            Subscription subscription,
            NotificationType notificationType,
            String title,
            String message
    ) {
        if (notificationPortIn == null) {
            return;
        }
        customerPortOut.findAccountIdByCustomerId(subscription.getCustomerId())
                .ifPresent(accountId -> notificationPortIn.sendWebNotification(new SendNotificationCommand(
                        accountId,
                        notificationType,
                        title,
                        message,
                        "access_control",
                        "subscriptions",
                        subscription.getSubscriptionId()
                )));
    }

    private record SubscriptionPreparedData(
            Customer customer,
            CustomerVehicle customerVehicle,
            TicketType ticketType,
            PriceRule priceRule
    ) {
    }

    private record RenewalPreparation(
            TicketType ticketType,
            PriceRule priceRule,
            SubscriptionRenewalQuote quote,
            boolean requestsNewPhysicalCard
    ) {
    }
}
