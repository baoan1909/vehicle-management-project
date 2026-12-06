package com.ban.vehicle_management.application.accesscontrol.lostcardreport.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** Pure generated value mappings; callers retain authorization and business decisions. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LostCardResultMapper {

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "paymentId", source = "source0.paymentId")
    @Mapping(target = "invoiceId", source = "source0.invoiceId")
    @Mapping(target = "paymentMethod", source = "source0.paymentMethod")
    @Mapping(target = "amount", source = "source0.amount")
    @Mapping(target = "transactionRef", source = "source0.transactionRef")
    @Mapping(target = "status", source = "source0.status")
    @Mapping(target = "paidAt", source = "source0.paidAt")
    @Mapping(target = "receivedBy", source = "source0.receivedBy")
    @Mapping(target = "note", source = "source0.note")
    com.ban.vehicle_management.entrypoint.dto.billing.payment.response.PaymentResponse toPaymentResponse(com.ban.vehicle_management.domain.billing.payment.model.Payment source0);

    @BeanMapping(ignoreByDefault = true, nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    @Mapping(target = "cardId", source = "source0.cardId")
    @Mapping(target = "cardNumber", source = "source0.cardNumber")
    @Mapping(target = "uid", source = "source0.uid")
    @Mapping(target = "cardTypeId", source = "source0.cardTypeId")
    @Mapping(target = "status", source = "source0.status")
    com.ban.vehicle_management.application.accesscontrol.lostcardreport.model.result.LostCardReplacementCardResult toLostCardReplacementCardResult(com.ban.vehicle_management.domain.accesscontrol.card.model.Card source0);
}
