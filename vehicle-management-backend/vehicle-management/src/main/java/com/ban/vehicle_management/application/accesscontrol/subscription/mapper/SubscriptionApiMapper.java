package com.ban.vehicle_management.application.accesscontrol.subscription.mapper;

import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionVoucherQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRegistrationSpacesResponse;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalResult;
import com.ban.vehicle_management.application.billing.invoice.mapper.InvoiceApiMapper;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.SubscriptionRenewal;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.CreateSubscriptionAdminRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.CreateSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.UpdateSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionUserResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionVoucherQuoteResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalQuoteResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalResponse;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Instant;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = InvoiceApiMapper.class)
public interface SubscriptionApiMapper {
    SubscriptionRegistrationSpacesResponse toRegistrationSpacesResponse(SubscriptionRegistrationSpaces spaces);


    @Mapping(target = "subscriptionId", ignore = true)
    @Mapping(target = "customerId", ignore = true)
    @Mapping(target = "cardId", ignore = true)
    @Mapping(target = "priceRuleId", ignore = true)
    @Mapping(target = "effectiveFrom", ignore = true)
    @Mapping(target = "effectiveTo", ignore = true)
    @Mapping(target = "price", ignore = true)
    @Mapping(target = "physicalCardDeposit", ignore = true)
    @Mapping(target = "physicalCardStatus", ignore = true)
    @Mapping(target = "requestedVoucherCode", source = "voucherCode")
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "approvedBy", ignore = true)
    @Mapping(target = "approvedAt", ignore = true)
    @Mapping(target = "rejectionReason", ignore = true)
    @Mapping(target = "rejectedBy", ignore = true)
    @Mapping(target = "rejectedAt", ignore = true)
    @Mapping(target = "cardReceiptDate", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "idempotencyKey", ignore = true)
    @Mapping(target = "qrAccessToken", ignore = true)
    @Mapping(target = "qrIssuedAt", ignore = true)
    @Mapping(target = "qrRevokedAt", ignore = true)
    @Mapping(target = "accessBlocked", ignore = true)
    @Mapping(target = "accessBlockedAt", ignore = true)
    @Mapping(target = "accessBlockedBy", ignore = true)
    @Mapping(target = "accessRestoredAt", ignore = true)
    @Mapping(target = "accessRestoredBy", ignore = true)
    @Mapping(target = "spaceSelectionRequired", ignore = true)
    @Mapping(target = "spaceSelectionConfirmedAt", ignore = true)
    @Mapping(target = "spaceSelectionExpiresAt", ignore = true)
    @Mapping(target = "parkingLocation", ignore = true)
    Subscription toDomain(CreateSubscriptionRequest request);

    @Mapping(target = "subscriptionId", ignore = true)
    @Mapping(target = "cardId", ignore = true)
    @Mapping(target = "priceRuleId", ignore = true)
    @Mapping(target = "effectiveFrom", ignore = true)
    @Mapping(target = "effectiveTo", ignore = true)
    @Mapping(target = "price", ignore = true)
    @Mapping(target = "physicalCardDeposit", ignore = true)
    @Mapping(target = "physicalCardStatus", ignore = true)
    @Mapping(target = "requestedVoucherCode", source = "voucherCode")
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "approvedBy", ignore = true)
    @Mapping(target = "approvedAt", ignore = true)
    @Mapping(target = "rejectionReason", ignore = true)
    @Mapping(target = "rejectedBy", ignore = true)
    @Mapping(target = "rejectedAt", ignore = true)
    @Mapping(target = "cardReceiptDate", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "idempotencyKey", ignore = true)
    @Mapping(target = "qrAccessToken", ignore = true)
    @Mapping(target = "qrIssuedAt", ignore = true)
    @Mapping(target = "qrRevokedAt", ignore = true)
    @Mapping(target = "accessBlocked", ignore = true)
    @Mapping(target = "accessBlockedAt", ignore = true)
    @Mapping(target = "accessBlockedBy", ignore = true)
    @Mapping(target = "accessRestoredAt", ignore = true)
    @Mapping(target = "accessRestoredBy", ignore = true)
    @Mapping(target = "spaceSelectionRequired", ignore = true)
    @Mapping(target = "spaceSelectionConfirmedAt", ignore = true)
    @Mapping(target = "spaceSelectionExpiresAt", ignore = true)
    @Mapping(target = "parkingLocation", ignore = true)
    Subscription toDomain(CreateSubscriptionAdminRequest request);

    @Mapping(target = "subscriptionId", ignore = true)
    @Mapping(target = "customerId", ignore = true)
    @Mapping(target = "cardId", ignore = true)
    @Mapping(target = "priceRuleId", ignore = true)
    @Mapping(target = "effectiveFrom", ignore = true)
    @Mapping(target = "effectiveTo", ignore = true)
    @Mapping(target = "price", ignore = true)
    @Mapping(target = "physicalCardDeposit", ignore = true)
    @Mapping(target = "physicalCardStatus", ignore = true)
    @Mapping(target = "requestedVoucherCode", source = "voucherCode")
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "approvedBy", ignore = true)
    @Mapping(target = "approvedAt", ignore = true)
    @Mapping(target = "rejectionReason", ignore = true)
    @Mapping(target = "rejectedBy", ignore = true)
    @Mapping(target = "rejectedAt", ignore = true)
    @Mapping(target = "cardReceiptDate", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "idempotencyKey", ignore = true)
    @Mapping(target = "qrAccessToken", ignore = true)
    @Mapping(target = "qrIssuedAt", ignore = true)
    @Mapping(target = "qrRevokedAt", ignore = true)
    @Mapping(target = "accessBlocked", ignore = true)
    @Mapping(target = "accessBlockedAt", ignore = true)
    @Mapping(target = "accessBlockedBy", ignore = true)
    @Mapping(target = "accessRestoredAt", ignore = true)
    @Mapping(target = "accessRestoredBy", ignore = true)
    @Mapping(target = "spaceSelectionRequired", ignore = true)
    @Mapping(target = "spaceSelectionConfirmedAt", ignore = true)
    @Mapping(target = "spaceSelectionExpiresAt", ignore = true)
    @Mapping(target = "parkingLocation", ignore = true)
    Subscription toDomain(UpdateSubscriptionRequest request);

    SubscriptionAdminResponse toAdminResponse(Subscription subscription);

    SubscriptionVoucherQuoteResponse toVoucherQuoteResponse(SubscriptionVoucherQuote quote);

    SubscriptionRenewalDetailResponse toRenewalDetailResponse(SubscriptionRenewal renewal);

    SubscriptionRenewalResponse toRenewalResponse(SubscriptionRenewalResult result);

    SubscriptionRenewalQuoteResponse toRenewalQuoteResponse(SubscriptionRenewalQuote quote);

    List<SubscriptionAdminResponse> toAdminResponses(List<Subscription> subscriptions);

    SubscriptionUserResponse toUserResponse(Subscription subscription);

    List<SubscriptionUserResponse> toUserResponses(List<Subscription> subscriptions);

}
