package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class KnowledgeLiveFixtureClockTest {
    @Test void aDeclaredClockIsVisibleAcrossServletThreadsAndResetsAfterThePreflight() throws Exception {
        var clock=new KnowledgeLiveFixtureClock(ZoneId.of("Asia/Ho_Chi_Minh"));
        var row=new ObjectMapper().readTree("{\"fixtureRequirements\":{\"target\":{\"time\":{\"fixedClockRequired\":true,\"clock\":\"2026-11-30T03:00:00Z\"}}}}");
        clock.apply(row);
        assertEquals(Instant.parse("2026-11-30T03:00:00Z"),java.util.concurrent.CompletableFuture.supplyAsync(clock::instant).join());
        clock.reset();
        assertTrue(java.time.Duration.between(Instant.now(),clock.instant()).abs().toSeconds()<2);
    }
}
