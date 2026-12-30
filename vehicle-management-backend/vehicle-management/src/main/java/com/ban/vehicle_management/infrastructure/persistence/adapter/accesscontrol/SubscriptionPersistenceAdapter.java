package com.ban.vehicle_management.infrastructure.persistence.adapter.accesscontrol;

import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionChatOrder;
import com.ban.vehicle_management.infrastructure.persistence.database.projection.accesscontrol.SubscriptionChatOrderProjection;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.infrastructure.mapper.accesscontrol.SubscriptionPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.accesscontrol.SubscriptionEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.SubscriptionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.specification.accesscontrol.SubscriptionSpecifications;
import com.ban.vehicle_management.shared.enumeration.accesscontrol.SubscriptionStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class SubscriptionPersistenceAdapter implements SubscriptionPortOut {

    private static final List<SubscriptionStatus> OVERLAP_BLOCKING_STATUSES = List.of(
            SubscriptionStatus.PENDING,
            SubscriptionStatus.PENDING_PAYMENT,
            SubscriptionStatus.PENDING_CARD,
            SubscriptionStatus.PENDING_SPACE,
            SubscriptionStatus.ACTIVE
    );

    private static final List<SubscriptionStatus> CAPACITY_HOLDING_STATUSES = List.of(
            SubscriptionStatus.PENDING_PAYMENT,
            SubscriptionStatus.PENDING_CARD,
            SubscriptionStatus.PENDING_SPACE,
            SubscriptionStatus.ACTIVE
    );

    private static final List<SubscriptionStatus> PENDING_CARD_ASSIGNMENT_STATUSES = List.of(
            SubscriptionStatus.PENDING_PAYMENT,
            SubscriptionStatus.PENDING_CARD
    );

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPersistenceMapper subscriptionPersistenceMapper;

    public SubscriptionPersistenceAdapter(
            SubscriptionRepository subscriptionRepository,
            SubscriptionPersistenceMapper subscriptionPersistenceMapper
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionPersistenceMapper = subscriptionPersistenceMapper;
    }

    @Override
    public Subscription save(Subscription subscription) {
        SubscriptionEntity savedEntity = subscriptionRepository.saveAndFlush(
                subscriptionPersistenceMapper.toEntity(subscription)
        );
        return subscriptionPersistenceMapper.toDomain(savedEntity);
    }

    @Override
    public Optional<Subscription> findById(UUID subscriptionId) {
        return subscriptionRepository.findBusinessVisibleById(subscriptionId)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findByIdForUpdate(UUID subscriptionId) {
        if (findById(subscriptionId).isEmpty()) {
            return Optional.empty();
        }
        return subscriptionRepository.findByIdForUpdate(subscriptionId)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public List<SubscriptionChatOrder> findChatOrders(UUID customerId, Set<UUID> parkingLotIds, int limit) {
        if (customerId == null || parkingLotIds == null || parkingLotIds.isEmpty()) {
            return List.of();
        }
        return subscriptionRepository.findChatOrders(customerId, parkingLotIds, limit).stream()
                .map(this::toChatOrder)
                .toList();
    }

    @Override
    public Optional<SubscriptionChatOrder> findChatOrderById(
            UUID subscriptionId,
            UUID customerId,
            Set<UUID> parkingLotIds
    ) {
        if (subscriptionId == null || customerId == null || parkingLotIds == null || parkingLotIds.isEmpty()) {
            return Optional.empty();
        }
        return subscriptionRepository.findChatOrderById(subscriptionId, customerId, parkingLotIds)
                .map(this::toChatOrder);
    }

    private SubscriptionChatOrder toChatOrder(SubscriptionChatOrderProjection projection) {
        return new SubscriptionChatOrder(
                projection.getSubscriptionId(),
                projection.getParkingLotId(),
                projection.getParkingLotCode(),
                projection.getParkingLotName(),
                projection.getTicketTypeCode(),
                projection.getTicketTypeName(),
                projection.getLicensePlate(),
                projection.getVehicleTypeName(),
                projection.getEffectiveFrom(),
                projection.getEffectiveTo(),
                projection.getPrice(),
                SubscriptionStatus.valueOf(projection.getStatus()),
                projection.getCreatedAt()
        );
    }

    @Override
    public Optional<Subscription> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey) {
        return subscriptionRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findByQrAccessToken(String qrAccessToken) {
        return subscriptionRepository.findByQrAccessToken(qrAccessToken)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<UUID> findOperationalVehicleTypeIdBySubscriptionId(UUID subscriptionId) {
        return subscriptionRepository.findOperationalVehicleTypeIdBySubscriptionId(subscriptionId);
    }

    @Override
    public Optional<Subscription> findActiveByCardId(UUID cardId, LocalDate businessDate) {
        return subscriptionRepository
                .findFirstByCardIdAndStatusAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqualOrderByEffectiveFromDesc(
                        cardId,
                        SubscriptionStatus.ACTIVE,
                        businessDate,
                        businessDate
                )
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findActiveByCardIdForUpdate(UUID cardId, LocalDate businessDate) {
        return subscriptionRepository.findActiveByCardIdForUpdate(cardId, businessDate)
                .stream().findFirst().map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findLatestActiveByCardId(UUID cardId) {
        return subscriptionRepository
                .findFirstByCardIdAndStatusOrderByEffectiveFromDesc(cardId, SubscriptionStatus.ACTIVE)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findLatestPendingCardAssignmentByCardId(UUID cardId) {
        return subscriptionRepository
                .findFirstByCardIdAndStatusInOrderByApprovedAtDesc(cardId, PENDING_CARD_ASSIGNMENT_STATUSES)
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public List<Subscription> findAll(
            UUID customerId,
            UUID customerVehicleId,
            UUID cardId,
            UUID ticketTypeId,
            SubscriptionStatus status,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String keyword
    ) {
        return findAll(customerId, customerVehicleId, cardId, ticketTypeId,
                status, effectiveFrom, effectiveTo, keyword, null);
    }

    @Override
    public List<Subscription> findAll(UUID customerId, UUID customerVehicleId, UUID cardId,
            UUID ticketTypeId, SubscriptionStatus status, LocalDate effectiveFrom,
            LocalDate effectiveTo, String keyword, Set<UUID> parkingLotIds) {
        List<Subscription> subscriptions = subscriptionRepository.findAll(
                        SubscriptionSpecifications.withFilters(
                                customerId,
                                customerVehicleId,
                                cardId,
                                ticketTypeId,
                                status,
                                effectiveFrom,
                                effectiveTo,
                                keyword,
                                parkingLotIds
                        )
                )
                .stream()
                .map(subscriptionPersistenceMapper::toDomain)
                .toList();
        return enrichParkingLocations(subscriptions, customerId);
    }

    @Override
    public List<Subscription> findOwnSubscriptions(UUID customerId, int limit) {
        List<Subscription> subscriptions = subscriptionRepository.findAll(
                        SubscriptionSpecifications.withFilters(
                                customerId,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null
                        ),
                        PageRequest.of(0, limit)
                )
                .stream()
                .map(subscriptionPersistenceMapper::toDomain)
                .toList();
        return enrichParkingLocations(subscriptions, customerId);
    }

    private List<Subscription> enrichParkingLocations(List<Subscription> subscriptions, UUID customerId) {
        var subscriptionIds = subscriptions.stream().map(Subscription::getSubscriptionId)
                .filter(java.util.Objects::nonNull).toList();
        if (!subscriptionIds.isEmpty()) {
            Instant at = Instant.now();
            var locations = subscriptionRepository.findParkingLocations(customerId,
                            subscriptionIds,
                            com.ban.vehicle_management.shared.utils.DateTimeUtils.toVietnamLocalDate(at), at)
                    .stream().collect(java.util.stream.Collectors.toMap(
                            com.ban.vehicle_management.infrastructure.persistence.database.projection.accesscontrol.SubscriptionParkingLocationProjection::getSubscriptionId,
                            java.util.function.Function.identity()));
            subscriptions.forEach(subscription -> subscriptionPersistenceMapper.enrichParkingLocation(
                    locations.get(subscription.getSubscriptionId()), subscription));
        }
        return subscriptions;
    }

    @Override
    public boolean existsOverlappingSubscription(
            UUID customerVehicleId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            UUID excludedSubscriptionId
    ) {
        return subscriptionRepository.existsOverlappingSubscription(
                customerVehicleId,
                effectiveFrom,
                effectiveTo,
                OVERLAP_BLOCKING_STATUSES,
                excludedSubscriptionId
        );
    }

    @Override
    public boolean existsOverlappingSubscriptionInParkingLot(UUID customerVehicleId, UUID parkingLotId,
            LocalDate effectiveFrom, LocalDate effectiveTo, UUID excludedSubscriptionId) {
        return subscriptionRepository.existsOverlappingSubscriptionInParkingLot(
                customerVehicleId, parkingLotId, effectiveFrom, effectiveTo,
                OVERLAP_BLOCKING_STATUSES, excludedSubscriptionId);
    }

    @Override
    public long countReservedOrActiveByVehicleTypeId(UUID vehicleTypeId) {
        return subscriptionRepository.countByVehicleTypeIdAndStatusIn(
                vehicleTypeId,
                CAPACITY_HOLDING_STATUSES
        );
    }

    @Override
    public long countReservedOrActiveByVehicleTypeIdInParkingLot(UUID canonicalVehicleTypeId, UUID parkingLotId) {
        return subscriptionRepository.countByCanonicalVehicleTypeIdAndParkingLotIdAndStatusIn(
                canonicalVehicleTypeId, parkingLotId, CAPACITY_HOLDING_STATUSES);
    }

    @Override
    public Optional<Subscription> findActiveByLicensePlate(String licensePlate, LocalDate businessDate) {
        return subscriptionRepository.findActiveByLicensePlate(
                        licensePlate,
                        SubscriptionStatus.ACTIVE,
                        businessDate
                )
                .stream()
                .findFirst()
                .map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subscription> findActiveByLicensePlate(
            String licensePlate, LocalDate businessDate, Set<UUID> parkingLotIds
    ) {
        if (parkingLotIds == null) {
            return findActiveByLicensePlate(licensePlate, businessDate);
        }
        if (parkingLotIds.isEmpty()) {
            return Optional.empty();
        }
        return subscriptionRepository.findActiveByLicensePlateInParkingLots(
                        licensePlate, SubscriptionStatus.ACTIVE, businessDate, parkingLotIds)
                .stream().findFirst().map(subscriptionPersistenceMapper::toDomain);
    }

    @Override
    public List<Subscription> findExpiredPendingPaymentsForUpdate(
            Instant approvedAtCutoff,
            LocalDate requestedEffectiveDateCutoff
    ) {
        return subscriptionRepository.findExpiredPendingPaymentsForUpdate(
                        SubscriptionStatus.PENDING_PAYMENT,
                        approvedAtCutoff,
                        requestedEffectiveDateCutoff
                )
                .stream()
                .map(subscriptionPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public List<Subscription> findExpiredSpaceSelectionsForUpdate(Instant now) {
        return subscriptionRepository.findExpiredSpaceSelectionsForUpdate(
                        now,
                        List.of(SubscriptionStatus.PENDING_SPACE, SubscriptionStatus.PENDING_CARD)
                ).stream()
                .map(subscriptionPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public int expireActiveSubscriptionsBefore(LocalDate businessDate) {
        return subscriptionRepository.expireActiveSubscriptionsBefore(
                businessDate,
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.EXPIRED
        );
    }

    @Override
    public List<Subscription> findActiveSubscriptionsExpiringOn(LocalDate effectiveTo) {
        return subscriptionPersistenceMapper.toDomains(
                subscriptionRepository.findByStatusAndEffectiveTo(
                        SubscriptionStatus.ACTIVE,
                        effectiveTo
                )
        );
    }

    @Override
    public List<Subscription> findActiveSubscriptionsExpiredBefore(LocalDate businessDate) {
        return subscriptionPersistenceMapper.toDomains(
                subscriptionRepository.findByStatusAndEffectiveToBefore(
                        SubscriptionStatus.ACTIVE,
                        businessDate
                )
        );
    }
}
