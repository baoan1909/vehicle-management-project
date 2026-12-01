package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class KnowledgeLiveDashboardFixtureTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void appliesDeclaredDayToAnOtherwiseDefaultDashboardPreflight() throws Exception {
        var row = json.readTree("""
                {"fixtureRequirements":{"target":{"time":{
                "fromDate":"2026-11-28","toDate":"2026-11-28"}}}}
                """);
        assertEquals("/api/dashboard/overview?parkingLotId=lot&fromDate=2026-11-28&toDate=2026-11-28",
                KnowledgeLiveDashboardFixture.applyDeclaredDates(row,
                        "/api/dashboard/overview?parkingLotId=lot"));
        assertEquals("/api/dashboard/overview?fromDate=2026-11-28&toDate=2026-11-28",
                KnowledgeLiveDashboardFixture.applyDeclaredDates(row, "/api/dashboard/overview"));
    }

    @Test
    void preservesExplicitRangesAndOneSidedInvalidDateControls() throws Exception {
        var row = json.readTree("""
                {"fixtureRequirements":{"target":{"time":{
                "fromDate":"2026-11-28","toDate":"2026-11-28"}}}}
                """);
        for (String route : new String[]{"/api/dashboard/overview?fromDate=2026-11-30&toDate=2026-11-28",
                "/api/dashboard/overview?toDate=2026-11-28", "/api/notifications"}) {
            assertEquals(route, KnowledgeLiveDashboardFixture.applyDeclaredDates(row, route));
        }
    }
}
