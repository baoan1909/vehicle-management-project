package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** One serial test worker; the servlet sees the same declared clock during preflights. */
final class KnowledgeLiveFixtureClock extends Clock {
    private final ZoneId zone;
    private volatile Instant fixed;
    KnowledgeLiveFixtureClock(ZoneId zone) { this.zone=zone; }
    void apply(JsonNode row) {
        JsonNode time=row.at("/fixtureRequirements/target/time");
        fixed=time.path("fixedClockRequired").asBoolean(false)?Instant.parse(time.path("clock").asText()):null;
    }
    void reset() { fixed=null; }
    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId newZone) { return fixed==null?Clock.system(newZone):Clock.fixed(fixed,newZone); }
    @Override public Instant instant() { Instant selected=fixed;return selected==null?Instant.now():selected; }
}
