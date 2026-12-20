package com.ban.vehicle_management.entrypoint.controller.accesscontrol;

import com.ban.vehicle_management.application.accesscontrol.subscription.mapper.SubscriptionApiMapper;
import com.ban.vehicle_management.application.billing.invoice.mapper.InvoiceApiMapper;
import com.ban.vehicle_management.application.accesscontrol.subscription.mapper.SubscriptionQrApiMapper;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.in.SubscriptionPortIn;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.in.SubscriptionQrPortIn;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.CreateSubscriptionAdminRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.CreateSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.RejectSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.RenewSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.SubscriptionFilterRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.UpdateSubscriptionRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.VerifySubscriptionQrRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.request.SelectSubscriptionSpaceRequest;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionSpaceSelection;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalQuote;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRenewalResult;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionUserResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRegistrationSpacesResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionVoucherQuoteResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionQrCredentialResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionQrVerificationResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalQuoteResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionRenewalDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceUserResponse;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import com.ban.vehicle_management.entrypoint.converter.MultipartFileBytesConverter;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/access-control/subscriptions")
public class SubscriptionController {

    private final SubscriptionPortIn subscriptionPortIn;
    private final SubscriptionApiMapper subscriptionApiMapper;
    private final SubscriptionQrPortIn subscriptionQrPortIn;
    private final SubscriptionQrApiMapper subscriptionQrApiMapper;
    private final InvoiceApiMapper invoiceApiMapper;
    private final MultipartFileBytesConverter multipartFileBytesConverter;

    public SubscriptionController(
            SubscriptionPortIn subscriptionPortIn,
            SubscriptionApiMapper subscriptionApiMapper,
            SubscriptionQrPortIn subscriptionQrPortIn,
            SubscriptionQrApiMapper subscriptionQrApiMapper,
            InvoiceApiMapper invoiceApiMapper,
            MultipartFileBytesConverter multipartFileBytesConverter
    ) {
        this.subscriptionPortIn = subscriptionPortIn;
        this.subscriptionApiMapper = subscriptionApiMapper;
        this.subscriptionQrPortIn = subscriptionQrPortIn;
        this.subscriptionQrApiMapper = subscriptionQrApiMapper;
        this.invoiceApiMapper = invoiceApiMapper;
        this.multipartFileBytesConverter = multipartFileBytesConverter;
    }

    @PostMapping("/me")
    public ResponseEntity<ApiResponse<SubscriptionUserResponse>> createOwnSubscription(
            @RequestBody CreateSubscriptionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        Subscription createdSubscription = subscriptionPortIn.createOwnSubscription(
                subscriptionApiMapper.toDomain(request),
                idempotencyKey,
                request.parkingSpaceId(),
                request.parkingSpaceHoldId()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Subscription created successfully",
                subscriptionApiMapper.toUserResponse(createdSubscription)
        ));
    }

    @PostMapping("/me/space-selection/preview")
    public ResponseEntity<ApiResponse<SubscriptionRegistrationSpacesResponse>> previewRegistrationSpaces(
            @RequestBody CreateSubscriptionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Fetched available subscription parking spaces successfully",
                subscriptionApiMapper.toRegistrationSpacesResponse(subscriptionPortIn.previewOwnRegistrationSpaces(
                        subscriptionApiMapper.toDomain(request)))
        ));
    }

    @PostMapping("/me/space-selection/hold")
    public ResponseEntity<ApiResponse<SubscriptionRegistrationSpacesResponse>> holdRegistrationSpace(
            @RequestBody CreateSubscriptionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Registration parking space held",
                subscriptionApiMapper.toRegistrationSpacesResponse(subscriptionPortIn.holdOwnRegistrationSpace(
                        subscriptionApiMapper.toDomain(request), request.registrationRequestId(), request.parkingSpaceId()))));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/me/space-selection/holds/{holdId}")
    public ResponseEntity<Void> releaseRegistrationSpace(@PathVariable UUID holdId) {
        subscriptionPortIn.releaseOwnRegistrationSpace(holdId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<SubscriptionUserResponse>>> getMySubscriptions(
            @RequestParam(required = false) Integer limit
    ) {
        List<Subscription> subscriptions = subscriptionPortIn.getMySubscriptions(limit);

        return ResponseEntity.ok(ApiResponse.ok(
                "Fetched current customer subscriptions successfully",
                subscriptionApiMapper.toUserResponses(subscriptions)
        ));
    }

    @PostMapping("/me/{subscriptionId}/physical-card-request")
    public ResponseEntity<ApiResponse<InvoiceUserResponse>> requestMyPhysicalCard(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Physical card request created successfully",
                invoiceApiMapper.toUserResponse(subscriptionPortIn.requestMyPhysicalCard(subscriptionId))
        ));
    }

    @PostMapping("/me/{subscriptionId}/renewal")
    public ResponseEntity<ApiResponse<SubscriptionRenewalResponse>> renewMySubscription(
            @PathVariable UUID subscriptionId,
            @Valid @RequestBody RenewSubscriptionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        SubscriptionRenewalResult result = subscriptionPortIn.renewMySubscription(
                subscriptionId,
                request.ticketTypeId(),
                request.periodQuantity(),
                request.voucherCode(),
                request.physicalCardRequested(),
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Subscription renewal invoice created successfully",
                subscriptionApiMapper.toRenewalResponse(result)
        ));
    }

    @PostMapping("/me/{subscriptionId}/renewal/quote")
    public ResponseEntity<ApiResponse<SubscriptionRenewalQuoteResponse>> quoteMySubscriptionRenewal(
            @PathVariable UUID subscriptionId,
            @Valid @RequestBody RenewSubscriptionRequest request
    ) {
        SubscriptionRenewalQuote quote = subscriptionPortIn.quoteMySubscriptionRenewal(
                subscriptionId,
                request.ticketTypeId(),
                request.periodQuantity(),
                request.voucherCode(),
                request.physicalCardRequested()
        );
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription renewal quote calculated successfully",
                subscriptionApiMapper.toRenewalQuoteResponse(quote)
        ));
    }

    @GetMapping("/me/{subscriptionId}/space-selection")
    public ResponseEntity<ApiResponse<SubscriptionSpaceSelection>> getMySpaceSelection(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Fetched subscription parking spaces successfully",
                subscriptionPortIn.getMySpaceSelection(subscriptionId)
        ));
    }

    @PutMapping("/me/{subscriptionId}/space-selection")
    public ResponseEntity<ApiResponse<SubscriptionSpaceSelection>> selectMyParkingSpace(
            @PathVariable UUID subscriptionId,
            @Valid @RequestBody SelectSubscriptionSpaceRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription parking space selected successfully",
                subscriptionPortIn.selectMyParkingSpace(subscriptionId, request.parkingSpaceId())
        ));
    }

    @PostMapping("/me/{subscriptionId}/space-selection/confirm")
    public ResponseEntity<ApiResponse<SubscriptionUserResponse>> confirmMySpaceSelection(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription parking space confirmed successfully",
                subscriptionApiMapper.toUserResponse(subscriptionPortIn.confirmMySpaceSelection(subscriptionId))
        ));
    }

    @PostMapping("/me/{subscriptionId}/qr")
    public ResponseEntity<ApiResponse<SubscriptionQrCredentialResponse>> issueMyQrCredential(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription QR credential issued successfully",
                subscriptionQrApiMapper.toResponse(subscriptionQrPortIn.issueMyQrCredential(subscriptionId))
        ));
    }

    @PostMapping("/me/{subscriptionId}/qr/refresh")
    public ResponseEntity<ApiResponse<SubscriptionQrCredentialResponse>> refreshMyQrCredential(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription QR credential refreshed successfully",
                subscriptionQrApiMapper.toResponse(subscriptionQrPortIn.refreshMyQrCredential(subscriptionId))
        ));
    }

    @PostMapping("/me/{subscriptionId}/access/block")
    public ResponseEntity<ApiResponse<SubscriptionQrCredentialResponse>> blockMySubscriptionAccess(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription access blocked successfully",
                subscriptionQrApiMapper.toResponse(subscriptionQrPortIn.blockMySubscriptionAccess(subscriptionId))
        ));
    }

    @PostMapping("/me/{subscriptionId}/access/unblock")
    public ResponseEntity<ApiResponse<SubscriptionQrCredentialResponse>> unblockMySubscriptionAccess(
            @PathVariable UUID subscriptionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription access restored successfully",
                subscriptionQrApiMapper.toResponse(subscriptionQrPortIn.unblockMySubscriptionAccess(subscriptionId))
        ));
    }

    @PatchMapping("/{subscriptionId}/access/block")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> blockSubscriptionAccess(
            @PathVariable UUID subscriptionId
    ) {
        Subscription blockedSubscription = subscriptionQrPortIn.blockSubscriptionAccess(subscriptionId);
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription access blocked successfully",
                subscriptionApiMapper.toAdminResponse(blockedSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/access/unblock")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> unblockSubscriptionAccess(
            @PathVariable UUID subscriptionId
    ) {
        Subscription restoredSubscription = subscriptionQrPortIn.unblockSubscriptionAccess(subscriptionId);
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription access restored successfully",
                subscriptionApiMapper.toAdminResponse(restoredSubscription)
        ));
    }

    @PostMapping("/qr/verify")
    public ResponseEntity<ApiResponse<SubscriptionQrVerificationResponse>> verifyQrCredential(
            @Valid @RequestBody VerifySubscriptionQrRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription QR credential verified successfully",
                subscriptionQrApiMapper.toResponse(
                        subscriptionQrPortIn.verifyQrCredential(subscriptionQrApiMapper.toCommand(request)))
        ));
    }

    @PostMapping(value = "/qr/verify-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SubscriptionQrVerificationResponse>> verifyQrImage(
            @RequestPart("image") MultipartFile image,
            @RequestParam UUID parkingLotId,
            @RequestParam(required = false) String licensePlate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription QR image verified successfully",
                subscriptionQrApiMapper.toResponse(subscriptionQrPortIn.verifyQrImage(
                        multipartFileBytesConverter.read(image, "Unable to read QR image"),
                        parkingLotId,
                        licensePlate
                ))
        ));
    }

    @PostMapping("/me/voucher-quote")
    public ResponseEntity<ApiResponse<SubscriptionVoucherQuoteResponse>> quoteOwnSubscriptionVoucher(
            @RequestBody CreateSubscriptionRequest request
    ) {
        SubscriptionVoucherQuoteResponse quote = subscriptionApiMapper.toVoucherQuoteResponse(
                subscriptionPortIn.quoteOwnSubscriptionVoucher(subscriptionApiMapper.toDomain(request))
        );
        return ResponseEntity.ok(ApiResponse.ok("Subscription voucher quoted successfully", quote));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> createSubscriptionForCustomer(
            @RequestBody CreateSubscriptionAdminRequest request
    ) {
        Subscription createdSubscription = subscriptionPortIn.createSubscriptionForCustomer(
                subscriptionApiMapper.toDomain(request)
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Subscription created successfully",
                subscriptionApiMapper.toAdminResponse(createdSubscription)
        ));
    }

    @GetMapping("/{subscriptionId}")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> getSubscriptionById(
            @PathVariable UUID subscriptionId
    ) {
        Subscription subscription = subscriptionPortIn.getSubscriptionById(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Fetched subscription successfully",
                subscriptionApiMapper.toAdminResponse(subscription)
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SubscriptionAdminResponse>>> getSubscriptions(
            @ModelAttribute SubscriptionFilterRequest request
    ) {
        List<Subscription> subscriptions = subscriptionPortIn.getSubscriptions(
                request.customerId(),
                request.customerVehicleId(),
                request.cardId(),
                request.ticketTypeId(),
                request.status(),
                request.effectiveFrom(),
                request.effectiveTo(),
                request.keyword()
        );

        return ResponseEntity.ok(ApiResponse.ok(
                "Fetched subscriptions successfully",
                subscriptionApiMapper.toAdminResponses(subscriptions)
        ));
    }

    @PutMapping("/{subscriptionId}")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> updatePendingSubscription(
            @PathVariable UUID subscriptionId,
            @RequestBody UpdateSubscriptionRequest request
    ) {
        Subscription updatedSubscription = subscriptionPortIn.updatePendingSubscription(
                subscriptionId,
                subscriptionApiMapper.toDomain(request)
        );

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription updated successfully",
                subscriptionApiMapper.toAdminResponse(updatedSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/approve")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> approveSubscription(
            @PathVariable UUID subscriptionId
    ) {
        Subscription approvedSubscription = subscriptionPortIn.approveSubscription(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription approved successfully",
                subscriptionApiMapper.toAdminResponse(approvedSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/reject")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> rejectSubscription(
            @PathVariable UUID subscriptionId,
            @RequestBody RejectSubscriptionRequest request
    ) {
        Subscription rejectedSubscription = subscriptionPortIn.rejectSubscription(
                subscriptionId,
                request.reason()
        );

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription rejected successfully",
                subscriptionApiMapper.toAdminResponse(rejectedSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/assign-card")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> assignReservedCard(
            @PathVariable UUID subscriptionId
    ) {
        Subscription activeSubscription = subscriptionPortIn.assignReservedCard(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription card assigned successfully",
                subscriptionApiMapper.toAdminResponse(activeSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/cancel")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> cancelSubscription(
            @PathVariable UUID subscriptionId
    ) {
        Subscription cancelledSubscription = subscriptionPortIn.cancelSubscription(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription cancelled successfully",
                subscriptionApiMapper.toAdminResponse(cancelledSubscription)
        ));
    }

    @DeleteMapping("/{subscriptionId}")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> deleteSubscription(
            @PathVariable UUID subscriptionId
    ) {
        Subscription cancelledSubscription = subscriptionPortIn.cancelSubscription(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription cancelled successfully",
                subscriptionApiMapper.toAdminResponse(cancelledSubscription)
        ));
    }

    @PatchMapping("/{subscriptionId}/expire")
    public ResponseEntity<ApiResponse<SubscriptionAdminResponse>> expireSubscription(
            @PathVariable UUID subscriptionId
    ) {
        Subscription expiredSubscription = subscriptionPortIn.expireSubscription(subscriptionId);

        return ResponseEntity.ok(ApiResponse.ok(
                "Subscription expired successfully",
                subscriptionApiMapper.toAdminResponse(expiredSubscription)
        ));
    }
}
