package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class KnowledgeLiveRegistryTest {
    @Test void isolatedFallbackModePreservesTheDefaultAndRejectsUnknownModes() {
        assertEquals("REPLACE", KnowledgeLiveRegistry.testModelOverrideMode(null));
        assertEquals("FALLBACK", KnowledgeLiveRegistry.testModelOverrideMode("fallback"));
        assertEquals("PREFER_APPROVED", KnowledgeLiveRegistry.testModelOverrideMode("prefer_approved"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.testModelOverrideMode("PRODUCTION"));
    }
    @Test void strictCredentialSwitchRequires503ForEveryApprovedGenerationModel() {
        var models = java.util.Set.of("gemini-3.6-flash", "gemini-3.5-flash-lite");
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterAllModels503(models, java.util.Map.of("gemini-3.6-flash", 503)));
        assertTrue(KnowledgeLiveRegistry.maySwitchAfterAllModels503(models, java.util.Map.of("gemini-3.6-flash", 503, "gemini-3.5-flash-lite", 503)));
        for (int status : new int[]{200, 400, 401, 403, 404, 429, 500}) {
            assertFalse(KnowledgeLiveRegistry.maySwitchAfterAllModels503(models, java.util.Map.of("gemini-3.6-flash", 503, "gemini-3.5-flash-lite", status)));
        }
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterAllModels503(java.util.Set.of(), java.util.Map.of()));
    }
    @Test void dailyQuotaSwitchRequiresExplicitAuthorizationAndLatestDaily429OnEveryApprovedModel() {
        var models = java.util.Set.of("gemini-3.6-flash", "gemini-3.5-flash-lite");
        var both429 = java.util.Map.of("gemini-3.6-flash", 429, "gemini-3.5-flash-lite", 429);
        assertTrue(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(models, both429, models, true));
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(models, both429, models, false));
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(models, both429, java.util.Set.of("gemini-3.6-flash"), true));
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(models, java.util.Map.of("gemini-3.6-flash", 429), models, true));
        for (int status : new int[]{200, 400, 401, 403, 404, 500, 503}) {
            assertFalse(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(models,
                    java.util.Map.of("gemini-3.6-flash", 429, "gemini-3.5-flash-lite", status), models, true));
        }
        assertFalse(KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(java.util.Set.of(), java.util.Map.of(), java.util.Set.of(), true));
    }
    @Test void verifiedDailyQuotaIsModelSpecificAndNeverInferredFromRateOrPermissionErrors() throws Exception {
        var daily = json.readTree("""
                {"error":{"details":[{"@type":"type.googleapis.com/google.rpc.QuotaFailure","violations":[
                  {"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier","quotaDimensions":{"model":"gemini-3.6-flash"}}
                ]}]}}
                """);
        assertTrue(KnowledgeLiveRegistry.confirmedDailyQuota(429, daily, "gemini-3.6-flash"));
        assertFalse(KnowledgeLiveRegistry.confirmedDailyQuota(429, daily, "gemini-3.5-flash-lite"));
        assertFalse(KnowledgeLiveRegistry.confirmedDailyQuota(403, daily, "gemini-3.6-flash"));
        assertFalse(KnowledgeLiveRegistry.confirmedDailyQuota(503, daily, "gemini-3.6-flash"));
        assertFalse(KnowledgeLiveRegistry.confirmedDailyQuota(429, json.readTree(daily.toString().replace("PerDay", "PerMinute")), "gemini-3.6-flash"));
    }
    @Test void thinkingOverrideIsOptInAndRestrictedToTheSupportedApprovedTestModel() {
        assertNull(KnowledgeLiveRegistry.testThinkingLevel(null, "gemini-3.6-flash"));
        assertEquals("medium", KnowledgeLiveRegistry.testThinkingLevel("MEDIUM", "gemini-3.5-flash-lite"));
        assertEquals("high", KnowledgeLiveRegistry.testThinkingLevel("high", "gemini-3.5-flash-lite"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.testThinkingLevel("medium", "gemini-unapproved"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.testThinkingLevel("minimal", "gemini-3.6-flash"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.testThinkingLevel("invalid", "gemini-3.5-flash-lite"));
    }
    @Test void testModelOverrideRequiresSeparateUserApprovalAndCannotAuthorizeProduction() throws Exception {
        var approval = json.readTree("""
                {"scope":"TESTCONTAINERS_ONLY","authorization":"EXPLICIT_USER_APPROVAL","provider":"GEMINI",
                "useCase":"SUPPORT_CHAT","modelId":"gemini-3.5-flash-lite","approvedDate":"2026-12-04",
                "approvalText":"User authorized an isolated test","freeTierUseApproved":true,
                "productionRegistryChangeAuthorized":false}
                """);
        assertEquals("gemini-3.5-flash-lite", KnowledgeLiveRegistry.approvedTestModel(approval));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approvedTestModel(
                json.readTree(approval.toString().replace("TESTCONTAINERS_ONLY", "PRODUCTION"))));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approvedTestModel(
                json.readTree(approval.toString().replace("EXPLICIT_USER_APPROVAL", "CATALOG_VISIBILITY"))));
    }
    @Test void boundsTheLiveProxyTimeoutWithoutChangingTheDefault() {
        assertEquals(25, KnowledgeLiveRegistry.upstreamTimeoutSeconds(null));
        assertEquals(70, KnowledgeLiveRegistry.upstreamTimeoutSeconds("70"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.upstreamTimeoutSeconds("0"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.upstreamTimeoutSeconds("121"));
    }
    @Test void isolatesAndBoundsOptionalLiveOutputBudget() {
        assertNull(KnowledgeLiveRegistry.outputBudget(null));
        assertNull(KnowledgeLiveRegistry.outputBudget(" "));
        assertEquals(4096, KnowledgeLiveRegistry.outputBudget("4096"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.outputBudget("0"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.outputBudget("8193"));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.outputBudget("invalid"));
    }
    private final ObjectMapper json = new ObjectMapper();
    private static final String SNAPSHOT = """
        {"readOnlyTransaction":true,"queriedAt":"2026-11-24","provider":"GEMINI","useCase":"SUPPORT_CHAT","models":[
        {"modelId":"gemini-approved","status":"ACTIVE","apiVersion":"v1beta","freeTierApproved":true,
        "requiresStructuredOutput":true,"maxOutputTokens":1024,"rolloutPercentage":100,"temperature":0.3,"priority":10}]}
        """;
    @Test void acceptsOnlyAnExplicitBooleanApprovalWithProvenance() throws Exception {
        assertEquals(1, KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT)).size());
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("\"freeTierApproved\":true", "\"freeTierApproved\":\"true\""))));
    }
    @Test void catalogPresenceOrUnattributedSnapshotCannotAuthorizeModels() {
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("\"readOnlyTransaction\":true", "\"readOnlyTransaction\":false"))));
    }
    @Test void rolloutAndStructuredSchemaRemainRequired() {
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("rolloutPercentage\":100", "rolloutPercentage\":0"))));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("requiresStructuredOutput\":true", "requiresStructuredOutput\":false"))));
    }
    @Test void embeddingOrOtherProviderApprovalsCannotAuthorizeGeneration() {
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("SUPPORT_CHAT", "EMBEDDING"))));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveRegistry.approved(json.readTree(SNAPSHOT.replace("\"provider\":\"GEMINI\"", "\"provider\":\"OTHER\""))));
    }
}
