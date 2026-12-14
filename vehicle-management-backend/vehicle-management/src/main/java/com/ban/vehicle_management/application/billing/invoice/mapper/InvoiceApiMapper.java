package com.ban.vehicle_management.application.billing.invoice.mapper;

import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.billing.invoice.model.InvoiceDetail;
import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceLineItemResult;
import com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementDetailResult;
import com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementItemResult;
import com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementPageResult;
import com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementSummaryResult;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.request.CreateInvoiceRequest;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceUserResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceLineItemResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementDetailResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementItemResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementPageResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementSummaryResponse;
import com.ban.vehicle_management.entrypoint.dto.billing.payment.response.PaymentResponse;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.Instant;
import java.util.List;

@Mapper(componentModel = "spring")
public interface InvoiceApiMapper {

    @Mapping(target = "invoiceId", ignore = true)
    @Mapping(target = "invoiceNo", ignore = true)
    @Mapping(target = "finalAmount", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "issuedAt", ignore = true)
    @Mapping(target = "paidAt", ignore = true)
    @Mapping(target = "purpose", ignore = true)
    @Mapping(target = "licensePlateNormalizedSnapshot", ignore = true)
    @Mapping(target = "licensePlateDisplaySnapshot", ignore = true)
    @Mapping(target = "licensePlateFormatSnapshot", ignore = true)
    @Mapping(target = "licensePlateFormatVersion", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    Invoice toDomain(CreateInvoiceRequest request);

    InvoiceAdminResponse toAdminResponse(Invoice invoice);

    List<InvoiceAdminResponse> toAdminResponses(List<Invoice> invoices);

    InvoiceUserResponse toUserResponse(Invoice invoice);

    List<InvoiceUserResponse> toUserResponses(List<Invoice> invoices);

    PaymentResponse toPaymentResponse(Payment payment);

    List<PaymentResponse> toPaymentResponses(List<Payment> payments);

    default InvoiceDetailResponse toDetailResponse(InvoiceDetail detail) {
        Invoice invoice = detail.getInvoice();

        return mapInvoiceDetailResponseTransfer1(java.util.Objects.requireNonNull(invoice), toPaymentResponses(detail.getPayments()));
    }

    default InvoiceManagementItemResponse toManagementItemResponse(InvoiceManagementItemResult item) {
        return mapInvoiceManagementItemResponseTransfer2(java.util.Objects.requireNonNull(item));
    }

    default InvoiceManagementPageResponse toManagementPageResponse(InvoiceManagementPageResult result) {
        return mapInvoiceManagementPageResponseTransfer3(result.items().stream().map(this::toManagementItemResponse).toList(), java.util.Objects.requireNonNull(result));
    }

    default InvoiceManagementSummaryResponse toManagementSummaryResponse(InvoiceManagementSummaryResult result) {
        return mapInvoiceManagementSummaryResponseTransfer4(java.util.Objects.requireNonNull(result));
    }

    default InvoiceLineItemResponse toLineItemResponse(InvoiceLineItemResult item) {
        return mapInvoiceLineItemResponseTransfer5(java.util.Objects.requireNonNull(item));
    }

    default InvoiceManagementDetailResponse toManagementDetailResponse(InvoiceManagementDetailResult result) {
        return mapInvoiceManagementDetailResponseTransfer6(toManagementItemResponse(result.invoice()), result.lineItems().stream().map(this::toLineItemResponse).toList(), toPaymentResponses(result.payments()));
    }

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "invoiceId", source = "source0.invoiceId")
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "invoiceNo", source = "source0.invoiceNo")
    @org.mapstruct.Mapping(target = "customerId", source = "source0.customerId")
    @org.mapstruct.Mapping(target = "parkingSessionId", source = "source0.parkingSessionId")
    @org.mapstruct.Mapping(target = "subscriptionId", source = "source0.subscriptionId")
    @org.mapstruct.Mapping(target = "lostCardReportId", source = "source0.lostCardReportId")
    @org.mapstruct.Mapping(target = "amount", source = "source0.amount")
    @org.mapstruct.Mapping(target = "discountAmount", source = "source0.discountAmount")
    @org.mapstruct.Mapping(target = "finalAmount", source = "source0.finalAmount")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    @org.mapstruct.Mapping(target = "issuedAt", source = "source0.issuedAt")
    @org.mapstruct.Mapping(target = "paidAt", source = "source0.paidAt")
    @org.mapstruct.Mapping(target = "createdAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "createdBy", source = "source0.createdBy")
    @org.mapstruct.Mapping(target = "updatedAt", source = "source0.updatedAt")
    @org.mapstruct.Mapping(target = "updatedBy", source = "source0.updatedBy")
    @org.mapstruct.Mapping(target = "payments", source = "value1")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceDetailResponse mapInvoiceDetailResponseTransfer1(com.ban.vehicle_management.domain.billing.invoice.model.Invoice source0, java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.payment.response.PaymentResponse> value1);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "invoiceId", source = "source0.invoiceId")
    @org.mapstruct.Mapping(target = "parkingLotId", source = "source0.parkingLotId")
    @org.mapstruct.Mapping(target = "invoiceNo", source = "source0.invoiceNo")
    @org.mapstruct.Mapping(target = "customerId", source = "source0.customerId")
    @org.mapstruct.Mapping(target = "customerName", source = "source0.customerName")
    @org.mapstruct.Mapping(target = "licensePlate", source = "source0.licensePlate")
    @org.mapstruct.Mapping(target = "source", source = "source0.source")
    @org.mapstruct.Mapping(target = "sourceId", source = "source0.sourceId")
    @org.mapstruct.Mapping(target = "amount", source = "source0.amount")
    @org.mapstruct.Mapping(target = "discountAmount", source = "source0.discountAmount")
    @org.mapstruct.Mapping(target = "finalAmount", source = "source0.finalAmount")
    @org.mapstruct.Mapping(target = "status", source = "source0.status")
    @org.mapstruct.Mapping(target = "paymentMethod", source = "source0.paymentMethod")
    @org.mapstruct.Mapping(target = "paymentStatus", source = "source0.paymentStatus")
    @org.mapstruct.Mapping(target = "transactionRef", source = "source0.transactionRef")
    @org.mapstruct.Mapping(target = "issuedAt", source = "source0.issuedAt")
    @org.mapstruct.Mapping(target = "paidAt", source = "source0.paidAt")
    @org.mapstruct.Mapping(target = "createdAt", source = "source0.createdAt")
    @org.mapstruct.Mapping(target = "updatedAt", source = "source0.updatedAt")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementItemResponse mapInvoiceManagementItemResponseTransfer2(com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementItemResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "items", source = "value0")
    @org.mapstruct.Mapping(target = "page", source = "source0.page")
    @org.mapstruct.Mapping(target = "size", source = "source0.size")
    @org.mapstruct.Mapping(target = "totalElements", source = "source0.totalElements")
    @org.mapstruct.Mapping(target = "totalPages", source = "source0.totalPages")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementPageResponse mapInvoiceManagementPageResponseTransfer3(java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementItemResponse> value0, com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementPageResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "total", source = "source0.total")
    @org.mapstruct.Mapping(target = "unpaid", source = "source0.unpaid")
    @org.mapstruct.Mapping(target = "paid", source = "source0.paid")
    @org.mapstruct.Mapping(target = "cancelled", source = "source0.cancelled")
    @org.mapstruct.Mapping(target = "refunded", source = "source0.refunded")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementSummaryResponse mapInvoiceManagementSummaryResponseTransfer4(com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceManagementSummaryResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "code", source = "source0.code")
    @org.mapstruct.Mapping(target = "description", source = "source0.description")
    @org.mapstruct.Mapping(target = "amount", source = "source0.amount")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceLineItemResponse mapInvoiceLineItemResponseTransfer5(com.ban.vehicle_management.application.billing.invoice.model.result.InvoiceLineItemResult source0);

    @org.mapstruct.BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = org.mapstruct.NullValueMappingStrategy.RETURN_DEFAULT)
    @org.mapstruct.Mapping(target = "invoice", source = "value0")
    @org.mapstruct.Mapping(target = "lineItems", source = "value1")
    @org.mapstruct.Mapping(target = "payments", source = "value2")
    com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementDetailResponse mapInvoiceManagementDetailResponseTransfer6(com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementItemResponse value0, java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceLineItemResponse> value1, java.util.List<com.ban.vehicle_management.entrypoint.dto.billing.payment.response.PaymentResponse> value2);

    InvoiceManagementPageResponse toExportPageResponse(com.ban.vehicle_management.entrypoint.export.DataExportPage<InvoiceManagementItemResponse> page);
}
