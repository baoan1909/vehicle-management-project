package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

/** Validates an existing application approval snapshot; never infers approval from Google's catalog. */
final class KnowledgeLiveRegistry {
    private KnowledgeLiveRegistry() { }
    static List<JsonNode> approved(JsonNode snapshot) {
        if (!snapshot.path("readOnlyTransaction").asBoolean(false) || snapshot.path("queriedAt").asText().isBlank())
            throw new IllegalArgumentException("Registry requires read-only provenance and queriedAt");
        List<JsonNode> result = new ArrayList<>(); Set<String> names = new HashSet<>(); int rollout = 0;
        for (JsonNode row : snapshot.path("models")) {
            if (!"GEMINI".equals(row.path("provider").asText(snapshot.path("provider").asText()))
                    || !"SUPPORT_CHAT".equals(row.path("useCase").asText(snapshot.path("useCase").asText())))
                throw new IllegalArgumentException("Registry scope must explicitly be GEMINI SUPPORT_CHAT");
            String status = row.path("status").asText();
            if (!Set.of("ACTIVE", "FALLBACK").contains(status)) continue;
            if (!row.path("freeTierApproved").isBoolean() || !row.path("freeTierApproved").booleanValue()) continue;
            if (!row.path("modelId").asText().matches("gemini-[a-zA-Z0-9._-]+")
                    || !row.path("apiVersion").asText().matches("v1(?:beta)?")
                    || !row.path("requiresStructuredOutput").asBoolean(false)
                    || row.path("maxOutputTokens").asInt() < 1 || row.path("maxOutputTokens").asInt() > 8192
                    || !row.path("temperature").isNumber() || row.path("temperature").asDouble() < 0 || row.path("temperature").asDouble() > 2
                    || row.path("priority").asInt(-1) < 0 || row.path("rolloutPercentage").asInt(-1) < 0 || row.path("rolloutPercentage").asInt() > 100
                    || !names.add(row.path("modelId").asText())) throw new IllegalArgumentException("Invalid approved registry model");
            if ("ACTIVE".equals(status)) rollout += row.path("rolloutPercentage").asInt();
            result.add(row);
        }
        if (result.isEmpty() || rollout != 100) throw new IllegalArgumentException("Approved registry requires ACTIVE rollout 100");
        return List.copyOf(result);
    }
}
