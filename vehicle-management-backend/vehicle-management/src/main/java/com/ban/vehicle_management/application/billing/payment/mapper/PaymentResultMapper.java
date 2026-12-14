package com.ban.vehicle_management.application.billing.payment.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PaymentResultMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "paymentId", source = "source0.paymentId")
    @Mapping(target = "invoiceId", source = "source0.invoiceId")
    @Mapping(target = "transactionRef", source = "source0.transactionRef")
    @Mapping(target = "qrCodeUrl", source = "source1.qrCodeUrl")
    @Mapping(target = "bankCode", source = "source1.bankCode")
    @Mapping(target = "accountNumber", source = "source1.accountNumber")
    @Mapping(target = "accountHolder", source = "source1.accountHolder")
    @Mapping(target = "expiresAt", source = "source0.expiresAt")
    com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentResult toSepayPaymentResult(com.ban.vehicle_management.domain.billing.payment.model.Payment source0, com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentInstruction source1);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "paymentId", source = "source0.paymentId")
    @Mapping(target = "invoiceId", source = "source0.invoiceId")
    @Mapping(target = "transactionRef", source = "source0.transactionRef")
    @Mapping(target = "paymentUrl", source = "source1.paymentUrl")
    @Mapping(target = "expiresAt", source = "source0.expiresAt")
    com.ban.vehicle_management.application.billing.payment.model.result.VnpayPaymentResult toVnpayPaymentResult(com.ban.vehicle_management.domain.billing.payment.model.Payment source0, com.ban.vehicle_management.application.billing.payment.model.result.VnpayPaymentLink source1);
}
