package com.ban.vehicle_management.application.parking.parkingsession.service;

import com.ban.vehicle_management.application.accesscontrol.card.port.out.CardPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.domain.accesscontrol.card.model.Card;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckInPolicy;
import com.ban.vehicle_management.domain.parking.parkingsession.policy.ParkingCheckOutPolicy;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.CardStatus;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Shared pre-capture checks. Final check-in/out still revalidates under its own transaction. */
@Service
@RequiredArgsConstructor
public class ParkingCardValidationService {
    private final CardPortOut cards;
    private final CardTypePortOut cardTypes;
    private final SubscriptionPortOut subscriptions;
    private final ParkingSessionPortOut sessions;
    private final Clock clock;
    private final ParkingCheckInPolicy checkInPolicy = new ParkingCheckInPolicy();
    private final ParkingCheckOutPolicy checkOutPolicy = new ParkingCheckOutPolicy();

    public String normalizeCardUid(String suppliedUid) {
        String text = TextValidationUtils.normalizeRequiredText(suppliedUid, "UUID thẻ", 36);
        try {
            String normalized = UUID.fromString(text).toString();
            if (text.length() == 36 && normalized.equalsIgnoreCase(text)) return normalized;
        } catch (IllegalArgumentException exception) {
            // A UUID must use the complete canonical representation, not merely contain 36 characters.
        }
        throw new BadRequestException("UUID thẻ phải có 36 ký tự đúng định dạng 8-4-4-4-12.");
    }

    public Card validateCard(UUID parkingLotId, String suppliedUid, LaneDirection direction) {
        if (parkingLotId == null || direction == null) {
            throw new BadRequestException("Vui lòng chọn bãi xe và hướng vào/ra.");
        }
        String uid = normalizeCardUid(suppliedUid);
        Card card = cards.findByUid(uid)
                .orElseThrow(() -> new NotFoundException("Thẻ không tồn tại trong hệ thống."));
        if (!parkingLotId.equals(card.getParkingLotId())) {
            throw new ConflictException("Thẻ không thuộc bãi xe đang chọn.");
        }
        if (card.getStatus() == CardStatus.BLOCKED) throw new ConflictException("Thẻ đang bị khóa.");
        if (card.getStatus() == CardStatus.LOST) throw new ConflictException("Thẻ đã được báo mất.");
        if (card.getStatus() == CardStatus.RETIRED) throw new ConflictException("Thẻ đã ngừng sử dụng.");
        if (direction == LaneDirection.IN) {
            var cardType = cardTypes.findById(card.getCardTypeId())
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy loại thẻ."));
            checkInPolicy.validateCardCanEnter(card, cardType);
            if (checkInPolicy.isSubscriptionCard(cardType)) {
                var subscription = subscriptions.findActiveByCardId(card.getCardId(),
                                DateTimeUtils.toVietnamLocalDate(Instant.now(clock)))
                        .orElseThrow(() -> new ConflictException("Thẻ chưa có vé đăng ký đang hiệu lực."));
                if (Boolean.TRUE.equals(subscription.getAccessBlocked())) {
                    throw new ConflictException("Vé đăng ký đang bị tạm khóa.");
                }
            }
        } else {
            checkOutPolicy.validateCardCanExit(card);
            var session = sessions.findOpenByCardId(card.getCardId())
                    .orElseThrow(() -> new ConflictException("Thẻ chưa có phiên gửi xe đang mở."));
            if (session.getParkingLotId() != null && !parkingLotId.equals(session.getParkingLotId())) {
                throw new ConflictException("Phiên gửi xe của thẻ không thuộc bãi xe đang chọn.");
            }
        }
        return card;
    }
}
