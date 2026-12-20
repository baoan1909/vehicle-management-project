package com.ban.vehicle_management.application.accesscontrol.subscription.port.in;

import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionVoucherQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionSpaceSelection;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalResult;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SubscriptionPortIn {

    Subscription createOwnSubscription(Subscription subscription);

    Subscription createOwnSubscription(Subscription subscription, String idempotencyKey);
    Subscription createOwnSubscription(Subscription subscription, String idempotencyKey, UUID parkingSpaceId);
    Subscription createOwnSubscription(Subscription subscription, String idempotencyKey, UUID parkingSpaceId, UUID holdId);
    SubscriptionRegistrationSpaces holdOwnRegistrationSpace(Subscription subscription, UUID requestId, UUID parkingSpaceId);
    void releaseOwnRegistrationSpace(UUID holdId);
    SubscriptionRegistrationSpaces previewOwnRegistrationSpaces(Subscription subscription);

    SubscriptionVoucherQuote quoteOwnSubscriptionVoucher(Subscription subscription);

    Subscription createSubscriptionForCustomer(Subscription subscription);

    Subscription getSubscriptionById(UUID subscriptionId);

    List<Subscription> getSubscriptions(
            UUID customerId,
            UUID customerVehicleId,
            UUID cardId,
            UUID ticketTypeId,
            SubscriptionStatus status,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String keyword
    );

    List<Subscription> getMySubscriptions(Integer limit);

    Subscription updatePendingSubscription(UUID subscriptionId, Subscription subscription);

    Subscription approveSubscription(UUID subscriptionId);

    Subscription rejectSubscription(UUID subscriptionId, String reason);

    Subscription assignReservedCard(UUID subscriptionId);

    Subscription cancelSubscription(UUID subscriptionId);

    Subscription expireSubscription(UUID subscriptionId);

    Subscription markSubscriptionPaymentCompleted(UUID subscriptionId);

    Subscription markSubscriptionInvoicePaymentCompleted(UUID subscriptionId, UUID invoiceId);

    void cancelRenewalForInvoice(UUID invoiceId);

    Invoice requestMyPhysicalCard(UUID subscriptionId);

    SubscriptionRenewalQuote quoteMySubscriptionRenewal(
            UUID subscriptionId,
            UUID ticketTypeId,
            Integer periodQuantity,
            String voucherCode,
            Boolean physicalCardRequested
    );

    SubscriptionRenewalResult renewMySubscription(
            UUID subscriptionId,
            UUID ticketTypeId,
            Integer periodQuantity,
            String voucherCode,
            Boolean physicalCardRequested,
            String idempotencyKey
    );

    SubscriptionSpaceSelection getMySpaceSelection(UUID subscriptionId);

    SubscriptionSpaceSelection selectMyParkingSpace(UUID subscriptionId, UUID parkingSpaceId);

    Subscription confirmMySpaceSelection(UUID subscriptionId);

    int finalizeExpiredSpaceSelections(Instant now);
}
