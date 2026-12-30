package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import com.ban.vehicle_management.application.parking.parkingsession.model.result.ParkingSessionManagementResult;
import com.ban.vehicle_management.application.parking.parkingsession.port.out.ParkingSessionPortOut;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.infrastructure.mapper.parking.ParkingSessionManagementPersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.parking.ParkingSessionPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.ParkingSessionEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.ParkingSessionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.specification.parking.ParkingSessionSpecifications;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSessionStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class ParkingSessionPersistenceAdapter implements ParkingSessionPortOut {

    private final ParkingSessionRepository parkingSessionRepository;
    private final ParkingSessionPersistenceMapper parkingSessionPersistenceMapper;
    private final ParkingSessionManagementPersistenceMapper parkingSessionManagementPersistenceMapper;

    public ParkingSessionPersistenceAdapter(
            ParkingSessionRepository parkingSessionRepository,
            ParkingSessionPersistenceMapper parkingSessionPersistenceMapper,
            ParkingSessionManagementPersistenceMapper parkingSessionManagementPersistenceMapper
    ) {
        this.parkingSessionRepository = parkingSessionRepository;
        this.parkingSessionPersistenceMapper = parkingSessionPersistenceMapper;
        this.parkingSessionManagementPersistenceMapper = parkingSessionManagementPersistenceMapper;
    }

    @Override
    public ParkingSession save(ParkingSession parkingSession) {
        ParkingSessionEntity savedEntity = parkingSessionRepository.saveAndFlush(
                parkingSessionPersistenceMapper.toEntity(parkingSession)
        );
        return parkingSessionPersistenceMapper.toDomain(savedEntity);
    }

    @Override
    public Optional<ParkingSession> findOpenByCardId(UUID cardId) {
        return parkingSessionRepository.findFirstByCardIdAndStatus(cardId, ParkingSessionStatus.OPEN)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<ParkingSession> findOpenByCardIdForUpdate(UUID cardId) {
        return parkingSessionRepository.findOpenByCardIdForUpdate(cardId)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<ParkingSession> findOpenBySubscriptionId(UUID subscriptionId) {
        return parkingSessionRepository.findFirstBySubscriptionIdAndStatus(
                        subscriptionId,
                        ParkingSessionStatus.OPEN
                )
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<ParkingSession> findOpenBySubscriptionIdForUpdate(UUID subscriptionId) {
        return parkingSessionRepository.findOpenBySubscriptionIdForUpdate(subscriptionId)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsOpenByCardId(UUID cardId) {
        return parkingSessionRepository.existsByCardIdAndStatus(cardId, ParkingSessionStatus.OPEN);
    }

    @Override
    public boolean existsOpenBySubscriptionId(UUID subscriptionId) {
        return parkingSessionRepository.existsBySubscriptionIdAndStatus(
                subscriptionId, ParkingSessionStatus.OPEN);
    }

    @Override
    public long countOpenByZoneId(UUID zoneId) {
        return parkingSessionRepository.countByZoneIdAndStatusIn(zoneId, List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD));
    }

    @Override
    public long countOpenRegisteredByZoneId(UUID zoneId) {
        return parkingSessionRepository.countOpenRegisteredByZoneId(zoneId);
    }

    @Override
    public long countOpenVisitorByZoneId(UUID zoneId) {
        return parkingSessionRepository.countOpenVisitorByZoneId(zoneId);
    }

    @Override
    public long countByParkingLotIdAndStatus(UUID parkingLotId, ParkingSessionStatus status) {
        return parkingSessionRepository.countByParkingLotIdAndStatus(parkingLotId, status);
    }

    @Override
    public List<ParkingSession> findOpenByLicensePlateIn(String licensePlateIn) {
        return parkingSessionRepository.findByLicensePlateInAndStatus(
                        licensePlateIn,
                        ParkingSessionStatus.OPEN
                )
                .stream()
                .map(parkingSessionPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public void lockCheckInPlate(UUID parkingLotId, String normalizedLicensePlate) {
        parkingSessionRepository.lockCheckInPlate(parkingLotId, normalizedLicensePlate);
    }

    @Override
    public List<ParkingSession> findOpenByParkingLotIdAndLicensePlate(UUID parkingLotId, String normalizedLicensePlate) {
        return parkingSessionRepository.findByParkingLotIdAndLicensePlateInNormalizedAndStatus(
                        parkingLotId, normalizedLicensePlate, ParkingSessionStatus.OPEN)
                .stream().map(parkingSessionPersistenceMapper::toDomain).toList();
    }

    @Override
    public boolean existsOpenByParkingLotIdAndLicensePlate(UUID parkingLotId, String normalizedLicensePlate) {
        return parkingSessionRepository.existsByParkingLotIdAndLicensePlateInNormalizedAndStatus(
                parkingLotId, normalizedLicensePlate, ParkingSessionStatus.OPEN);
    }

    @Override
    public Optional<ParkingSession> findById(UUID parkingSessionId) {
        return parkingSessionRepository.findBusinessVisibleById(parkingSessionId)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<ParkingSession> findByIdForUpdate(UUID parkingSessionId) {
        if (findById(parkingSessionId).isEmpty()) {
            return Optional.empty();
        }
        return parkingSessionRepository.findByIdForUpdate(parkingSessionId)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsOpenByParkingSpaceId(UUID parkingSpaceId) {
        return parkingSessionRepository.existsByParkingSpaceIdAndStatusIn(
                parkingSpaceId, List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD));
    }

    @Override
    public Optional<ParkingSession> findOpenByParkingSpaceId(UUID parkingSpaceId) {
        return parkingSessionRepository.findFirstByParkingSpaceIdAndStatus(
                        parkingSpaceId, ParkingSessionStatus.OPEN)
                .map(parkingSessionPersistenceMapper::toDomain);
    }

    @Override
    public List<ParkingSession> findOpenByParkingSpaceIds(List<UUID> parkingSpaceIds) {
        if (parkingSpaceIds == null || parkingSpaceIds.isEmpty()) {
            return List.of();
        }
        return parkingSessionRepository.findByParkingSpaceIdInAndStatusIn(
                        parkingSpaceIds, List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD))
                .stream()
                .map(parkingSessionPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public List<ParkingSession> findOpenByZoneId(UUID zoneId) {
        return parkingSessionRepository.findByZoneIdAndStatusIn(zoneId, List.of(ParkingSessionStatus.OPEN, ParkingSessionStatus.LOST_CARD))
                .stream().map(parkingSessionPersistenceMapper::toDomain).toList();
    }

    @Override
    public List<ParkingSessionManagementResult> findManagementSessions(
            ParkingSessionStatus status,
            UUID vehicleTypeId,
            UUID zoneId,
            Instant checkInFrom,
            Instant checkInTo,
            String keyword,
            List<UUID> customerVehicleIds,
            Set<UUID> parkingLotIds
    ) {
        List<ParkingSessionEntity> entities = parkingSessionRepository.findAll(
                ParkingSessionSpecifications.withFilters(
                        status,
                        vehicleTypeId,
                        zoneId,
                        checkInFrom,
                        checkInTo,
                        keyword,
                        customerVehicleIds,
                        parkingLotIds
                ),
                Sort.by(Sort.Direction.DESC, "checkInTime")
        );
        return parkingSessionManagementPersistenceMapper.toResults(entities);
    }

    @Override
    public List<ParkingSessionManagementResult> findOwnManagementSessions(
            ParkingSessionStatus status,
            UUID vehicleTypeId,
            UUID zoneId,
            Instant checkInFrom,
            Instant checkInTo,
            String keyword,
            List<UUID> customerVehicleIds,
            Set<UUID> parkingLotIds,
            int limit
    ) {
        List<ParkingSessionEntity> entities = parkingSessionRepository.findAll(
                ParkingSessionSpecifications.withFilters(
                        status,
                        vehicleTypeId,
                        zoneId,
                        checkInFrom,
                        checkInTo,
                        keyword,
                        customerVehicleIds,
                        parkingLotIds
                ),
                PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "checkInTime"))
        ).stream().toList();
        return parkingSessionManagementPersistenceMapper.toResults(entities);
    }
}
