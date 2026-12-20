package com.ban.vehicle_management.application.parking.parkingsession.service;

import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.realtime.ParkingRealtimeAfterCommit;
import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import com.ban.vehicle_management.application.parking.realtime.port.out.ParkingRealtimePublisherPortOut;
import com.ban.vehicle_management.domain.parking.parkingsession.model.ParkingSession;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspace.policy.ParkingSpacePolicy;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingSpaceStatus;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import io.micrometer.core.instrument.Metrics;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared operation, executed in the caller's session-closing transaction. */
public final class ParkingSessionSpaceReleaseService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ParkingSessionSpaceReleaseService.class);
    private final ParkingSpacePortOut spaces;
    private final ParkingSpaceAllocationPortOut allocations;
    private final ParkingRealtimePublisherPortOut publisher;
    private final ParkingSpacePolicy policy = new ParkingSpacePolicy();

    public ParkingSessionSpaceReleaseService(ParkingSpacePortOut spaces,
            ParkingSpaceAllocationPortOut allocations, ParkingRealtimePublisherPortOut publisher) {
        this.spaces = spaces;
        this.allocations = allocations;
        this.publisher = publisher;
    }

    public void release(ParkingSession session, String reason) {
        if (session.getParkingSpaceId() == null || spaces == null) return;
        ParkingSpace space = spaces.findByIdForUpdate(session.getParkingSpaceId())
                .or(() -> spaces.findById(session.getParkingSpaceId())).orElse(null);
        if (space == null || space.getStatus() != ParkingSpaceStatus.OCCUPIED) return;
        boolean stillAllocated = allocations != null && !allocations.findActiveAllocationsForSpaceOnDate(
                space.getParkingSpaceId(), DateTimeUtils.toAppLocalDate(Instant.now())).isEmpty();
        ParkingSpaceStatus target = stillAllocated ? ParkingSpaceStatus.RESERVED : ParkingSpaceStatus.AVAILABLE;
        policy.setAutomaticStatus(space, target, null);
        spaces.save(space);
        Metrics.counter("CHECK_OUT".equals(reason)
                ? "parking.space.checkout.released" : "parking.space.lost_card.released").increment();
        LOGGER.info("Released parking space session={} space={} status={} reason={}",
                session.getParkingSessionId(), space.getParkingSpaceId(), target, reason);
        ParkingRealtimeAfterCommit.publishAfterCommit(publisher, new ParkingRealtimeEvent(
                "PARKING_SPACE_STATUS_CHANGED", session.getParkingLotId(), null, session.getZoneId(),
                space.getParkingSpaceId(), target.name(), null, Map.of("reason", reason)));
    }
}
