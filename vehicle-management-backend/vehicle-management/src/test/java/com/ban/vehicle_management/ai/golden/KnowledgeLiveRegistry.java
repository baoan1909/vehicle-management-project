package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

/** Validates an existing application approval snapshot; never infers approval from Google's catalog. */
final class KnowledgeLiveRegistry {
    private KnowledgeLiveRegistry() { }
    static List<String> effectivePolicyDifferences(JsonNode expected, JsonNode actual) {
        // Legacy frozen evidence remains readable. New campaigns opt into a complete,
        // strict contract rather than copying descriptive policy text from an old run.
        if (expected.isMissingNode() || expected.isNull()) return List.of();
        if (!expected.isObject()) throw new IllegalArgumentException("effectiveRuntimePolicy must be an object");
        List<String> differences = new ArrayList<>();
        for (String key : List.of("maxOutputTokens", "modelOverrideMode", "geminiMaxAttempts", "jobMaxAttempts",
                "geminiCallBudget", "generationTimeout", "effectiveRequestTimeout", "upstreamTimeoutSeconds",
                "strictAllModels503BeforeKeySwitch", "allowVerifiedDailyQuotaKeySwitch", "fastCachedEmbeddings",
                "maxGenerationFailures", "activeModelIds", "fallbackModelIds")) {
            if (!expected.hasNonNull(key) || !expected.path(key).equals(actual.path(key))) differences.add(key);
        }
        return List.copyOf(differences);
    }

    static Integer outputBudget(String value) {
        if (value == null || value.isBlank()) return null;
        int budget = Integer.parseInt(value);
        if (budget < 1 || budget > 8192) throw new IllegalArgumentException("Test output budget must be between 1 and 8192");
        return budget;
    }

    static int upstreamTimeoutSeconds(String value) {
        int seconds = value == null || value.isBlank() ? 25 : Integer.parseInt(value);
        if (seconds < 1 || seconds > 120) throw new IllegalArgumentException("Test upstream timeout must be between 1 and 120 seconds");
        return seconds;
    }

    static String testThinkingLevel(String value, String model) {
        if (value == null || value.isBlank()) return null;
        String level = value.strip().toLowerCase(Locale.ROOT);
        if (!"gemini-3.5-flash-lite".equals(model) || !Set.of("medium", "high").contains(level)) {
            throw new IllegalArgumentException("Test thinking override requires a supported level on the approved Flash-Lite 3.5 model");
        }
        return level;
    }

    static String testModelOverrideMode(String value) {
        String mode = value == null || value.isBlank() ? "REPLACE" : value.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("REPLACE", "FALLBACK", "PREFER_APPROVED").contains(mode)) throw new IllegalArgumentException("Invalid isolated test model override mode");
        return mode;
    }

    static boolean maySwitchAfterAllModels503(Set<String> models, Map<String, Integer> statuses) {
        return !models.isEmpty() && models.stream().allMatch(model -> Integer.valueOf(503).equals(statuses.get(model)));
    }

    static boolean maySwitchAfterConfirmedDailyQuota(Set<String> models, Map<String, Integer> statuses,
            Set<String> confirmedDailyModels, boolean dailyQuotaSwitchAuthorized) {
        return dailyQuotaSwitchAuthorized && !models.isEmpty()
                && models.stream().allMatch(model -> Integer.valueOf(429).equals(statuses.get(model))
                        && confirmedDailyModels.contains(model));
    }

    static boolean confirmedDailyQuota(int status, JsonNode body, String model) {
        if (status != 429) return false;
        for (JsonNode detail : body.path("error").path("details")) {
            if (!detail.path("@type").asText().endsWith("/google.rpc.QuotaFailure")) continue;
            for (JsonNode violation : detail.path("violations")) {
                String id = violation.path("quotaId").asText().toLowerCase(Locale.ROOT);
                if ((id.contains("perday") || id.contains("per_day"))
                        && model.equals(violation.path("quotaDimensions").path("model").asText())) return true;
            }
        }
        return false;
    }

    static String approvedTestModel(JsonNode approval) {
        if (!"TESTCONTAINERS_ONLY".equals(approval.path("scope").asText())
                || !"EXPLICIT_USER_APPROVAL".equals(approval.path("authorization").asText())
                || !"GEMINI".equals(approval.path("provider").asText())
                || !"SUPPORT_CHAT".equals(approval.path("useCase").asText())
                || !approval.path("freeTierUseApproved").isBoolean() || !approval.path("freeTierUseApproved").asBoolean()
                || approval.path("productionRegistryChangeAuthorized").asBoolean()
                || approval.path("approvalText").asText().isBlank()) {
            throw new IllegalArgumentException("Explicit isolated-test model approval is required");
        }
        java.time.LocalDate.parse(approval.path("approvedDate").asText());
        String model = approval.path("modelId").asText();
        if (!model.matches("gemini-[A-Za-z0-9._-]+")) throw new IllegalArgumentException("Invalid approved test model id");
        return model;
    }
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
