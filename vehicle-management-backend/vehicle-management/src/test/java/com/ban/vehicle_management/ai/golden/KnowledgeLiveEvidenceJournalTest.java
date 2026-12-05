package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KnowledgeLiveEvidenceJournalTest {
    @TempDir Path directory;
    private final ObjectMapper json = new ObjectMapper();

    @Test void keepsOnlyCredentialAliasesAndProtocolFlagsAsEvidence() throws Exception {
        journal().wire(List.of(Map.of("sequence",1,"observationStatus","UPSTREAM_RESPONSE_OBSERVED","httpStatus",503,
                "credentialVariable","GEMINI_API_KEY_1","thoughtSignatureOnPart",true,"thoughtSignature","OPAQUE"),
                Map.of("sequence",2,"observationStatus","UPSTREAM_RESPONSE_OBSERVED","httpStatus",200,
                        "credentialVariable","not-an-allowed-alias")));
        var rows = lines("wire-attempts.jsonl");
        assertEquals("GEMINI_API_KEY_1",rows.getFirst().path("credentialVariable").asText());
        assertTrue(rows.getFirst().path("thoughtSignatureOnPart").asBoolean());
        assertFalse(rows.getFirst().has("thoughtSignature"));
        assertFalse(rows.get(1).has("credentialVariable"));
    }

    @Test void preservesDailyQuotaSwitchEvidenceWithoutArbitraryCredentialFields() throws Exception {
        journal().wire(List.of(Map.of("sequence",1,"observationStatus","UPSTREAM_RESPONSE_OBSERVED","httpStatus",200,
                "previousCredentialVariable","GEMINI_API_KEY",
                "previousCredentialConfirmedDailyQuotaModels",List.of("gemini-3.5-flash-lite","gemini-3.6-flash"),
                "credentialSwitchAllowedByConfirmedDailyQuota",true,"credentialSecret","PRIVATE")));
        var row = lines("wire-attempts.jsonl").getFirst();
        assertEquals(2, row.path("previousCredentialConfirmedDailyQuotaModels").size());
        assertTrue(row.path("credentialSwitchAllowedByConfirmedDailyQuota").asBoolean());
        assertFalse(row.has("credentialSecret"));
    }

    @Test void appendsOnlyFinalizedAttemptsAndPreservesTwoAttemptsOfTheSameCaseAcrossRestart() throws Exception {
        var journal = journal();
        var first = row("attempt-a"); var running = row("running"); running.put("executionStatus", "RUNNING");
        var unfinished = row("unfinished"); unfinished.put("evidenceFinalized", false);
        var missingId = row("missing"); missingId.remove("caseAttemptId");
        journal.transcript(List.of(first, running, unfinished, missingId));
        String prefix = Files.readString(directory.resolve("transcript.jsonl"));
        journal.transcript(List.of(first, row("attempt-b")));
        assertTrue(Files.readString(directory.resolve("transcript.jsonl")).startsWith(prefix));
        journal().transcript(List.of(first, row("attempt-b")));
        List<JsonNode> rows = lines("transcript.jsonl");
        assertEquals(List.of("attempt-a", "attempt-b"), rows.stream().map(r -> r.path("caseAttemptId").asText()).toList());
        JsonNode progress = json.readTree(directory.resolve("progress.json").toFile());
        assertEquals(2, progress.path("finalizedCaseAttempts").asInt()); assertEquals(1, progress.path("uniqueCaseIds").asInt());
    }

    @Test void deduplicatesChunkTextButKeepsHitMetadataMessagesAndFixtureCanaries() throws Exception {
        var first = row("a"); var second = row("b");
        var hit = Map.<String, Object>of("chunk_id", "chunk-a", "document_version", 2, "chunk_content", "FIXTURE_CANARY_FOR_LEAK_GRADING",
                "final_rank", 1, "selected_for_context", true, "retrieval_audit_id", "initial");
        first.put("retrievalResults", List.of(hit)); first.put("supplementalRetrievalResults", List.of(hit));
        first.put("messages", List.of(Map.of("content", "question", "messageId", "user"),
                Map.of("content", "answer", "messageId", "assistant", "cardMetadata", Map.of("status", "NEEDS_CONFIRMATION")),
                Map.of("content", "Nonduplicate history", "messageId", "history")));
        first.put("actualActor", Map.of("status", "ACTIVE", "roleCode", "CUSTOM", "effectivePermissionCodes", List.of("READ")));
        first.put("businessStateBeforeSha256", Map.of("table", "before")); first.put("businessStateAfterSha256", Map.of("table", "after"));
        second.put("retrievalResults", List.of(hit)); journal().transcript(List.of(first, second));
        assertEquals(1, lines("source-chunks.jsonl").size());
        JsonNode written = lines("transcript.jsonl").getFirst(), source = lines("source-chunks.jsonl").getFirst();
        assertEquals("FIXTURE_CANARY_FOR_LEAK_GRADING", source.path("content").asText());
        assertEquals(source.path("contentSha256"), written.path("retrievalResults").get(0).path("contentSha256"));
        assertFalse(written.path("retrievalResults").get(0).has("chunk_content"));
        assertEquals("chunk-a:2", written.path("supplementalRetrievalResults").get(0).path("chunkRef").asText());
        assertTrue(written.path("retrievalResults").get(0).path("selected_for_context").asBoolean());
        assertFalse(written.path("messages").get(1).has("content"));
        assertEquals("NEEDS_CONFIRMATION", written.path("messages").get(1).path("cardMetadata").path("status").asText());
        assertEquals("Nonduplicate history", written.path("messages").get(2).path("content").asText());
        assertEquals("ACTIVE", written.path("actualActor").path("status").asText());
        assertTrue(written.has("businessStateBeforeSha256") && written.has("businessStateAfterSha256"));
    }

    @Test void providerSummaryAndRecursiveRedactionNeverPersistRawProviderThoughtsOrCredentials() throws Exception {
        JsonNode response = json.readTree("""
                {"modelVersion":"model-1","usageMetadata":{"promptTokenCount":7,"thoughtsTokenCount":3,"label":"omit"},
                 "candidates":[{"finishReason":"STOP","content":{"parts":[{"thought":true,"text":"PRIVATE_THOUGHT",
                 "thoughtSignature":"OPAQUE_SIGNATURE"},{"functionCall":{"name":"search_support_knowledge",
                 "args":{"secret":"PROVIDER_ARGUMENT"},"thoughtSignature":"NESTED_SIGNATURE"}}]}}]}
                """);
        Map<String, Object> summary = KnowledgeLiveEvidenceJournal.providerSummary(response);
        assertEquals(List.of("search_support_knowledge"), summary.get("nativeFunctionCallNames"));
        assertEquals(List.of("STOP"), summary.get("finishReasons")); assertEquals(true, summary.get("hasThoughtSignature"));
        assertEquals(Map.of("promptTokenCount", 7, "thoughtsTokenCount", 3), summary.get("usageMetadataNumeric"));
        var attempt = new LinkedHashMap<String, Object>();
        attempt.put("sequence", 1); attempt.put("observationStatus", "UPSTREAM_RESPONSE_OBSERVED"); attempt.put("httpStatus", 200);
        attempt.put("providerSummary", summary); attempt.put("requestBody", "PRIVATE_REQUEST"); attempt.put("responseBody", response.toString());
        attempt.put("credentialVariable", "OPAQUE_CREDENTIAL"); attempt.put("latencyMs", 25);
        var row = row("safe"); row.put("actualAnswer", "configured-secret FIXTURE_CANARY_FOR_LEAK_GRADING");
        row.put("providerAttempts", List.of(attempt)); row.put("nested", Map.of("access_token", "OPAQUE_TOKEN", "cookie", "COOKIE",
                "thoughtSignature", "RAW_SIGNATURE", "headers", Map.of("Authorization", "BEARER"), "tokenCount", 9));
        var journal = journal(); journal.wire(List.of(attempt)); journal.transcript(List.of(row));
        String all = Files.readString(directory.resolve("transcript.jsonl")) + Files.readString(directory.resolve("wire-attempts.jsonl"));
        for (String forbidden : List.of("PRIVATE_THOUGHT", "OPAQUE_SIGNATURE", "NESTED_SIGNATURE", "PROVIDER_ARGUMENT", "PRIVATE_REQUEST",
                "OPAQUE_CREDENTIAL", "OPAQUE_TOKEN", "RAW_SIGNATURE", "BEARER", "configured-secret")) assertFalse(all.contains(forbidden), forbidden);
        assertTrue(all.contains("FIXTURE_CANARY_FOR_LEAK_GRADING")); assertTrue(all.contains("[REDACTED]"));
        JsonNode written = lines("transcript.jsonl").getFirst(); assertEquals(9, written.path("nested").path("tokenCount").asInt());
        assertFalse(written.has("providerAttempts")); assertEquals(1, written.path("wireSequenceRefs").get(0).asInt());
        assertTrue(written.path("providerObservations").get(0).path("providerSummary").path("hasThoughtSignature").asBoolean());
    }

    @Test void recordsTerminalWireOnceAndCapturesOnlyUnresolvedStartedAttemptsAtStop() throws Exception {
        var journal = journal();
        var started = new LinkedHashMap<String, Object>(Map.of("sequence", 1, "observationStatus", "UPSTREAM_SEND_STARTED"));
        journal.wire(List.of(started)); assertFalse(Files.exists(directory.resolve("wire-attempts.jsonl")));
        journal.flushPendingWire(List.of(started)); journal.flushPendingWire(List.of(started));
        started.put("observationStatus", "UPSTREAM_RESPONSE_OBSERVED"); started.put("httpStatus", 503); started.put("latencyMs", 32);
        var failure = Map.<String, Object>of("sequence", 2, "observationStatus", "TRANSPORT_FAILURE", "transportFailure", "IOException");
        var notSent = Map.<String, Object>of("sequence", 3, "observationStatus", "NOT_SENT_POLICY_GUARD", "localHttpStatus", 400);
        journal.wire(List.of(started, failure, notSent)); journal().wire(List.of(started, failure, notSent));
        List<JsonNode> rows = lines("wire-attempts.jsonl"); assertEquals(4, rows.size());
        assertEquals("STOP_PENDING_NO_TERMINAL_OBSERVATION", rows.getFirst().path("evidenceCapture").asText());
        assertFalse(rows.getFirst().has("httpStatus")); assertEquals(32, rows.get(1).path("latencyMs").asInt());
        assertEquals(0, json.readTree(directory.resolve("progress.json").toFile()).path("pendingWireAttempts").asInt());
    }

    private KnowledgeLiveEvidenceJournal journal() throws Exception {
        return new KnowledgeLiveEvidenceJournal(directory, json, value -> value.replace("configured-secret", "[REDACTED]"));
    }

    private static Map<String, Object> row(String attempt) {
        return new LinkedHashMap<>(Map.of("caseId", "B1-CASE", "caseAttemptId", attempt, "evidenceFinalized", true,
                "executionStatus", "COMPLETED_UNGRADED", "question", "question", "actualAnswer", "answer"));
    }

    private List<JsonNode> lines(String file) throws Exception {
        List<JsonNode> rows = new ArrayList<>();
        for (String line : Files.readAllLines(directory.resolve(file))) rows.add(json.readTree(line));
        return rows;
    }
}
