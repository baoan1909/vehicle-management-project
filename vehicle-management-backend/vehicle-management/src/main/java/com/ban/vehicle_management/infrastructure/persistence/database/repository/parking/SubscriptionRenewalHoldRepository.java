package com.ban.vehicle_management.infrastructure.persistence.database.repository.parking;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.parking.SubscriptionRenewalHoldEntity;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SubscriptionRenewalHoldRepository extends JpaRepository<SubscriptionRenewalHoldEntity, UUID> {
    List<SubscriptionRenewalHoldEntity> findByRenewalId(UUID renewalId);
    @Query("select h from SubscriptionRenewalHoldEntity h where h.zoneId=:zoneId and h.status='HELD' and h.expiresAt>:now")
    List<SubscriptionRenewalHoldEntity> findLiveByZone(UUID zoneId, Instant now);
    @Query("select (count(h)>0) from SubscriptionRenewalHoldEntity h where h.parkingSpaceId=:spaceId and h.status='HELD' and h.expiresAt>:now and h.effectiveFrom<=:toDate and h.effectiveTo>=:fromDate")
    boolean overlapsSpace(UUID spaceId, LocalDate fromDate, LocalDate toDate, Instant now);
}
