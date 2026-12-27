package com.ban.vehicle_management.application.parking.parkingsessionprepayment.mapper;

import com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentResult;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.model.ParkingSessionPrepaymentCheckout;
import com.ban.vehicle_management.application.parking.parkingsessionprepayment.model.ParkingSessionPrepaymentView;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import java.math.BigDecimal;
import java.time.Instant;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ParkingSessionPrepaymentTransferMapper {
    // A covered quote has no persisted prepayment, invoice or payment status.
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "parkingSessionId", source = "session.parkingSessionId")
    @Mapping(target = "licensePlate", source = "session.licensePlateIn")
    @Mapping(target = "cardNumber", source = "card.cardNumber")
    @Mapping(target = "checkInTime", source = "session.checkInTime")
    @Mapping(target = "parkingLotName", source = "parkingLotName")
    @Mapping(target = "estimatedCheckOutAt", source = "estimatedCheckOutAt")
    @Mapping(target = "projectedGrossAmount", source = "projectedGrossAmount")
    @Mapping(target = "paidBeforeAmount", source = "paidBeforeAmount")
    @Mapping(target = "amount", source = "amount")
    ParkingSessionPrepaymentView toCoveredQuote(ParkingSession session, Card card,
            String parkingLotName, Instant estimatedCheckOutAt,
            BigDecimal projectedGrossAmount, BigDecimal paidBeforeAmount, BigDecimal amount);

    ParkingSessionPrepaymentCheckout toCheckout(ParkingSessionPrepaymentView prepayment,
            SepayPaymentResult payment);
}
