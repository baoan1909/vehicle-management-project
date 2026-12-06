package com.ban.vehicle_management.application.accesscontrol.lostcardreport.mapper;

import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardPreviewResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportDetailResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportListItemResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportSummaryResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportWorkflowResult;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReplacementCardResult;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReplacementCardResponse;
import com.ban.vehicle_management.application.parking.parkingsession.mapper.ParkingSessionApiMapper;
import com.ban.vehicle_management.domain.accesscontrol.lostcardreport.model.LostCardReport;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.billing.invoice.model.InvoiceDetail;
import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.request.CreateLostCardReportRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.request.ResolveLostCardReportRequest;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardPreviewResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportListItemResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportSummaryResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportWorkflowResponse;
import com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.payment.response.PaymentResponse;
import com.ban.vehicle_management.entrypoint.dto.parking.parkingsession.response.ParkingSessionResponse;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = ParkingSessionApiMapper.class)
public interface LostCardReportApiMapper {
    com.ban.vehicle_management.application.accesscontrol.lostcardreport.mapper.LostCardResultMapper GENERATED_VALUES =
            org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.application.accesscontrol.lostcardreport.mapper.LostCardResultMapper.class);


    default UUID toReplacementCardId(ResolveLostCardReportRequest request) {
        return request == null ? null : request.newCardId();
    }

    @Mapping(target = "lostCardReportId", ignore = true)
    @Mapping(target = "parkingLotId", ignore = true)
    @Mapping(target = "cardId", ignore = true)
    @Mapping(target = "customerId", ignore = true)
    @Mapping(target = "notificationTime", ignore = true)
    @Mapping(target = "ticketPrice", ignore = true)
    @Mapping(target = "lostCardFee", ignore = true)
    @Mapping(target = "context", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "resolvedBy", ignore = true)
    @Mapping(target = "resolvedAt", ignore = true)
    @Mapping(target = "cancelledBy", ignore = true)
    @Mapping(target = "cancelledAt", ignore = true)
    @Mapping(target = "cancelReason", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    LostCardReport toDomain(CreateLostCardReportRequest request);

    LostCardReportResponse toResponse(LostCardReport report);

    List<LostCardReportResponse> toResponses(List<LostCardReport> reports);

    default LostCardReportListItemResponse toListItemResponse(LostCardReportListItemResult item) {
        if (item == null) {
            return null;
        }

        return mapLostCardReportListItemResponseTransfer2(java.util.Objects.requireNonNull(item), buildReportCode(item));
    }

    default List<LostCardReportListItemResponse> toListItemResponses(List<LostCardReportListItemResult> items) {
        if (items == null) {
            return List.of();
        }

        return items.stream()
                .map(this::toListItemResponse)
                .toList();
    }

    LostCardPreviewResponse toPreviewResponse(LostCardPreviewResult preview);

    LostCardReportWorkflowResponse toWorkflowResponse(LostCardReportWorkflowResult result);

    LostCardReportSummaryResponse toSummaryResponse(LostCardReportSummaryResult result);

    LostCardReplacementCardResponse toReplacementCardResponse(LostCardReplacementCardResult result);

    List<LostCardReplacementCardResponse> toReplacementCardResponses(
            List<LostCardReplacementCardResult> results);

    default LostCardReportDetailResponse toDetailResponse(LostCardReportDetailResult detail) {
        if (detail == null) {
            return null;
        }

        return mapLostCardReportDetailResponseTransfer1(toResponse(detail.lostCardReport()), java.util.Objects.requireNonNull(detail), toParkingSessionResponse(detail.parkingSession()), toSubscriptionResponse(detail.subscription()), toInvoiceDetailResponse(detail.invoiceDetail()));
    }

    private String buildReportCode(LostCardReportListItemResult item) {
        String datePart = item.notificationTime() == null
                ? "UNKNOWN"
                : DateTimeFormatter.ofPattern("yyyyMMdd")
                .withZone(DateTimeUtils.VIETNAM_ZONE)
                .format(item.notificationTime());
        String idPart = item.lostCardReportId() == null
                ? "UNKNOWN"
                : item.lostCardReportId().toString().replace("-", "").substring(0, 8).toUpperCase();

        return "LC-" + datePart + "-" + idPart;
    }

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "parkingSessionId", source = "parkingSessionId")
    @Mapping(target = "cardId", source = "cardId")
    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "customerVehicleId", source = "customerVehicleId")
    @Mapping(target = "vehicleTypeId", source = "vehicleTypeId")
    @Mapping(target = "zoneId", source = "zoneId")
    @Mapping(target = "licensePlateIn", source = "licensePlateIn")
    @Mapping(target = "licensePlateOut", source = "licensePlateOut")
    @Mapping(target = "checkInTime", source = "checkInTime")
    @Mapping(target = "checkOutTime", source = "checkOutTime")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "totalPrice", source = "totalPrice")
    @org.mapstruct.Named("lostCardParkingSession")
    ParkingSessionResponse toParkingSessionResponse(ParkingSession parkingSession);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "subscriptionId", source = "subscriptionId")
    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "customerVehicleId", source = "customerVehicleId")
    @Mapping(target = "cardId", source = "cardId")
    @Mapping(target = "ticketTypeId", source = "ticketTypeId")
    @Mapping(target = "priceRuleId", source = "priceRuleId")
    @Mapping(target = "requestedEffectiveFrom", source = "requestedEffectiveFrom")
    @Mapping(target = "effectiveFrom", source = "effectiveFrom")
    @Mapping(target = "effectiveTo", source = "effectiveTo")
    @Mapping(target = "price", source = "price")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "approvedBy", source = "approvedBy")
    @Mapping(target = "approvedAt", source = "approvedAt")
    @Mapping(target = "rejectionReason", source = "rejectionReason")
    @Mapping(target = "rejectedBy", source = "rejectedBy")
    @Mapping(target = "rejectedAt", source = "rejectedAt")
    @Mapping(target = "cardReceiptDate", source = "cardReceiptDate")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "createdBy", source = "createdBy")
    @Mapping(target = "updatedAt", source = "updatedAt")
    @Mapping(target = "updatedBy", source = "updatedBy")
    @org.mapstruct.Named("lostCardSubscription")
    SubscriptionAdminResponse toSubscriptionResponse(Subscription subscription);

    private InvoiceDetailResponse toInvoiceDetailResponse(InvoiceDetail detail) {
        if (detail == null || detail.getInvoice() == null) {
            return null;
        }

        return mapInvoiceDetail(detail.getInvoice(), toPaymentResponses(detail.getPayments()));
    }

    private List<PaymentResponse> toPaymentResponses(List<Payment> payments) {
        if (payments == null) {
            return List.of();
        }

        return payments.stream()
                .map(this::toPaymentResponse)
                .toList();
    }

    private PaymentResponse toPaymentResponse(Payment payment) {
        if (payment == null) {
            return null;
        }

        return GENERATED_VALUES.toPaymentResponse(java.util.Objects.requireNonNull(payment));
    }
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "invoiceId", source = "invoice.invoiceId")
    @Mapping(target = "parkingLotId", source = "invoice.parkingLotId")
    @Mapping(target = "invoiceNo", source = "invoice.invoiceNo")
    @Mapping(target = "customerId", source = "invoice.customerId")
    @Mapping(target = "parkingSessionId", source = "invoice.parkingSessionId")
    @Mapping(target = "subscriptionId", source = "invoice.subscriptionId")
    @Mapping(target = "lostCardReportId", source = "invoice.lostCardReportId")
    @Mapping(target = "amount", source = "invoice.amount")
    @Mapping(target = "discountAmount", source = "invoice.discountAmount")
    @Mapping(target = "finalAmount", source = "invoice.finalAmount")
    @Mapping(target = "status", source = "invoice.status")
    @Mapping(target = "issuedAt", source = "invoice.issuedAt")
    @Mapping(target = "paidAt", source = "invoice.paidAt")
    @Mapping(target = "createdAt", source = "invoice.createdAt")
    @Mapping(target = "createdBy", source = "invoice.createdBy")
    @Mapping(target = "updatedAt", source = "invoice.updatedAt")
    @Mapping(target = "updatedBy", source = "invoice.updatedBy")
    @Mapping(target = "payments", source = "payments")
    InvoiceDetailResponse mapInvoiceDetail(com.ban.vehicle_management.domain.billing.invoice.model.Invoice invoice, List<PaymentResponse> payments);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "lostCardReport", source = "value0")
    @org.mapstruct.Mapping(target = "oldCardNumber", source = "source0.oldCardNumber")
    @org.mapstruct.Mapping(target = "customerName", source = "source0.customerName")
    @org.mapstruct.Mapping(target = "licensePlate", source = "source0.licensePlate")
    @org.mapstruct.Mapping(target = "parkingSession", source = "value2")
    @org.mapstruct.Mapping(target = "subscription", source = "value3")
    @org.mapstruct.Mapping(target = "invoice", source = "value4")
    @org.mapstruct.Mapping(target = "checkInLicensePlateImagePath", source = "source0.checkInLicensePlateImagePath")
    @org.mapstruct.Mapping(target = "checkInVehicleImagePath", source = "source0.checkInVehicleImagePath")
    @org.mapstruct.Mapping(target = "checkInPersonImagePath", source = "source0.checkInPersonImagePath")
    com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportDetailResponse mapLostCardReportDetailResponseTransfer1(com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportResponse value0, com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportDetailResult source0, com.ban.vehicle_management.entrypoint.dto.parking.parkingsession.response.ParkingSessionResponse value2, com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response.SubscriptionAdminResponse value3, com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceDetailResponse value4);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "lostCardReportId", source = "source0.lostCardReportId")
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "reportCode", source = "value1")
    @org.mapstruct.Mapping(target = "cardId", source = "source0.cardId")
    @org.mapstruct.Mapping(target = "customerId", source = "source0.customerId")
    @org.mapstruct.Mapping(target = "parkingSessionId", source = "source0.parkingSessionId")
    @org.mapstruct.Mapping(target = "subscriptionId", source = "source0.subscriptionId")
    @org.mapstruct.Mapping(target = "licensePlate", source = "source0.licensePlate")
    @org.mapstruct.Mapping(target = "notificationTime", source = "source0.notificationTime")
    @org.mapstruct.Mapping(target = "timeOfLost", source = "source0.timeOfLost")
    @org.mapstruct.Mapping(target = "ticketPrice", source = "source0.ticketPrice")
    @org.mapstruct.Mapping(target = "lostCardFee", source = "source0.lostCardFee")
    @org.mapstruct.Mapping(target = "totalAmount", expression = "java(source0.totalAmount())")
    @org.mapstruct.Mapping(target = "reporterName", source = "source0.reporterName")
    @org.mapstruct.Mapping(target = "reporterPhone", source = "source0.reporterPhone")
    @org.mapstruct.Mapping(target = "identifyCard", source = "source0.identifyCard")
    @org.mapstruct.Mapping(target = "registrationLicense", source = "source0.registrationLicense")
    @org.mapstruct.Mapping(target = "context", source = "source0.context")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    @org.mapstruct.Mapping(target = "invoiceId", source = "source0.invoiceId")
    @org.mapstruct.Mapping(target = "invoiceNo", source = "source0.invoiceNo")
    @org.mapstruct.Mapping(target = "invoiceStatus", source = "source0.invoiceStatus")
    @org.mapstruct.Mapping(target = "createdAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "createdBy", source = "source0.createdBy")
    @org.mapstruct.Mapping(target = "updatedAt", source = "source0.updatedAt")
    @org.mapstruct.Mapping(target = "updatedBy", source = "source0.updatedBy")
    com.ban.vehicle_management.entrypoint.dto.accesscontrol.lostcardreport.response.LostCardReportListItemResponse mapLostCardReportListItemResponseTransfer2(com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReportListItemResult source0, java.lang.String value1);
}
