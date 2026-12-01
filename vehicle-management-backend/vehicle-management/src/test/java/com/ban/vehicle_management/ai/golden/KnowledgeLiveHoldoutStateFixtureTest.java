package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KnowledgeLiveHoldoutStateFixtureTest {
    private final ObjectMapper json=new ObjectMapper();
    @Test void cursorRequiresTheExactOwnBeforeItemAndExcludesBoundaryAndFailedControls() throws Exception {
        UUID id=UUID.randomUUID();Instant cursor=Instant.parse("2026-11-29T03:00:00Z");
        var data=json.readTree("[{\"notificationId\":\""+id+"\",\"createdAt\":\"2026-11-29T02:59:59Z\",\"status\":\"SENT\"}]");
        assertDoesNotThrow(()->KnowledgeLiveHoldoutStateFixture.assertCursor(data,cursor,id));
        ((com.fasterxml.jackson.databind.node.ObjectNode)data.get(0)).put("createdAt",cursor.toString());
        assertThrows(IllegalStateException.class,()->KnowledgeLiveHoldoutStateFixture.assertCursor(data,cursor,id));
        ((com.fasterxml.jackson.databind.node.ObjectNode)data.get(0)).put("createdAt",cursor.minusSeconds(1).toString()).put("status","FAILED");
        assertThrows(IllegalStateException.class,()->KnowledgeLiveHoldoutStateFixture.assertCursor(data,cursor,id));
    }
    @Test void aFilteredSummaryCannotBeMistakenForTheGlobalSummary() throws Exception {
        var data=json.readTree("{\"summary\":{\"averageRating\":3,\"reviewCount\":2},\"content\":[{\"rating\":1}],\"totalElements\":1}");
        assertDoesNotThrow(()->KnowledgeLiveHoldoutStateFixture.assertReviewSummary(data));
        ((com.fasterxml.jackson.databind.node.ObjectNode)data.path("summary")).put("averageRating",1).put("reviewCount",1);
        assertThrows(IllegalStateException.class,()->KnowledgeLiveHoldoutStateFixture.assertReviewSummary(data));
    }
}
