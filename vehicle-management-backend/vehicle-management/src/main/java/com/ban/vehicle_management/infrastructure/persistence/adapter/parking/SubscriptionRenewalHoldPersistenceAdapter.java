package com.ban.vehicle_management.infrastructure.persistence.adapter.parking;

import com.ban.vehicle_management.application.parking.capacityallocation.port.out.SubscriptionRenewalHoldPortOut;
import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold;
import com.ban.vehicle_management.infrastructure.mapper.parking.SubscriptionRenewalHoldPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.SubscriptionRenewalHoldRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor
public class SubscriptionRenewalHoldPersistenceAdapter implements SubscriptionRenewalHoldPortOut {
    private final SubscriptionRenewalHoldRepository repository;
    private final SubscriptionRenewalHoldPersistenceMapper mapper;
    public SubscriptionRenewalHold save(SubscriptionRenewalHold hold) { return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(hold))); }
    public List<SubscriptionRenewalHold> findByRenewalId(UUID id) { return repository.findByRenewalId(id).stream().map(mapper::toDomain).toList(); }
    public List<SubscriptionRenewalHold> findLiveByZone(UUID id, Instant now) { return repository.findLiveByZone(id, now).stream().map(mapper::toDomain).toList(); }
    public boolean overlapsSpace(UUID spaceId, LocalDate from, LocalDate to, Instant now) { return repository.overlapsSpace(spaceId, from, to, now); }
}
