package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class KnowledgeLiveRegistryTest {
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
