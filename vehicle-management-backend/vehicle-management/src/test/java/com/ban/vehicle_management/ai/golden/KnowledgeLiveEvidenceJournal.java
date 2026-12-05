package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/** Run-local, append-only evidence. The small progress file is disposable; JSONL is authoritative. */
final class KnowledgeLiveEvidenceJournal {
    private static final Set<String> WIRE_FIELDS = Set.of("sequence", "caseId", "caseAttemptId", "path",
            "model", "modelId", "httpStatus", "localHttpStatus", "observationStatus", "latencyMs",
            "providerErrorCode", "providerErrorStatus", "transportFailure", "confirmedModelDailyQuota",
            "retryAfter", "retryInfoDelay", "quotaViolations", "requestSha256", "responseSha256",
            "providerSummary", "providerResponseSummary", "functionIdsMatched", "evidenceCapture",
            "credentialVariable", "previousCredentialVariable", "previousCredentialActualModelStatuses",
            "previousCredentialConfirmedDailyQuotaModels", "credentialSwitchAllowedByConfirmedDailyQuota",
            "credentialSwitchAllowedByAllModels503", "declaredToolNames", "functionCallNames", "functionResponseNames",
            "thoughtSignatureOnPart", "thoughtSignatureNestedInCall", "maxOutputTokens", "startedAt");
    private final Path output;
    private final ObjectMapper json;
    private final UnaryOperator<String> redact;
    private final Set<String> caseAttempts = new HashSet<>(), caseIds = new HashSet<>();
    private final Set<String> terminalSequences = new HashSet<>(), pendingSequences = new HashSet<>();
    private final Map<String, String> chunkHashes = new HashMap<>();

    KnowledgeLiveEvidenceJournal(Path output, ObjectMapper json, UnaryOperator<String> redactConfiguredSecrets)
            throws IOException {
        this.output = output; this.json = json; this.redact = redactConfiguredSecrets;
        Files.createDirectories(output);
        for (String file : List.of("transcript.jsonl", "wire-attempts.jsonl", "source-chunks.jsonl")) {
            if (!Files.exists(output.resolve(file))) continue;
            try (var lines = Files.lines(output.resolve(file), StandardCharsets.UTF_8)) {
                for (String line : (Iterable<String>) lines::iterator) {
                    if (line.isBlank()) continue;
                    JsonNode row = json.readTree(line);
                    if (file.equals("transcript.jsonl")) {
                        caseAttempts.add(row.path("caseAttemptId").asText()); caseIds.add(row.path("caseId").asText());
                    } else if (file.equals("source-chunks.jsonl")) {
                        chunkHashes.put(row.path("chunkRef").asText(), row.path("contentSha256").asText());
                    } else (terminal(row) ? terminalSequences : pendingSequences).add(row.path("sequence").asText());
                }
            }
        }
    }

    synchronized void transcript(List<Map<String, Object>> rows) throws IOException {
        for (Map<String, Object> value : rows) {
            ObjectNode row = json.valueToTree(value);
            String attempt = row.path("caseAttemptId").asText();
            if (!row.path("evidenceFinalized").asBoolean() || attempt.isBlank() || caseAttempts.contains(attempt)
                    || "RUNNING".equalsIgnoreCase(row.path("executionStatus").asText())) continue;
            extractChunks(row);
            row = (ObjectNode) scrub(row);
            compactMessages(row);
            JsonNode attempts = row.remove("providerAttempts");
            if (attempts != null && attempts.isArray()) {
                ArrayNode refs = row.putArray("wireSequenceRefs"), observations = row.putArray("providerObservations");
                Set<String> seen = new HashSet<>();
                for (JsonNode wire : attempts) {
                    String sequence = wire.path("sequence").asText();
                    if (!sequence.isBlank() && seen.add(sequence)) refs.add(wire.path("sequence"));
                    observations.add(compactWire(wire));
                }
            }
            append("transcript.jsonl", row);
            caseAttempts.add(attempt); caseIds.add(row.path("caseId").asText());
        }
        progress();
    }

    synchronized void wire(List<Map<String, Object>> attempts) throws IOException {
        for (Map<String, Object> attempt : attempts) recordWire(json.valueToTree(attempt), false);
        progress();
    }

    synchronized void flushPendingWire(List<Map<String, Object>> attempts) throws IOException {
        for (Map<String, Object> attempt : attempts) recordWire(json.valueToTree(attempt), true);
        progress();
    }

    private void recordWire(JsonNode row, boolean flushPending) throws IOException {
        String sequence = row.path("sequence").asText();
        if (sequence.isBlank() || terminalSequences.contains(sequence)) return;
        if (terminal(row)) {
            append("wire-attempts.jsonl", compactWire(row)); terminalSequences.add(sequence);
        } else if (flushPending && "UPSTREAM_SEND_STARTED".equals(row.path("observationStatus").asText())
                && !pendingSequences.contains(sequence)) {
            ObjectNode pending = compactWire(row);
            pending.put("evidenceCapture", "STOP_PENDING_NO_TERMINAL_OBSERVATION");
            append("wire-attempts.jsonl", pending); pendingSequences.add(sequence);
        }
    }

    private static boolean terminal(JsonNode row) {
        String status = row.path("observationStatus").asText();
        return status.equals("UPSTREAM_RESPONSE_OBSERVED") || status.equals("HTTP_RESPONSE_OBSERVED")
                || status.equals("TRANSPORT_FAILURE") || status.startsWith("NOT_SENT");
    }

    private ObjectNode compactWire(JsonNode row) {
        ObjectNode result = json.createObjectNode();
        row.fields().forEachRemaining(field -> {
            if (WIRE_FIELDS.contains(field.getKey())) result.set(field.getKey(), scrub(field.getValue()));
        });
        return (ObjectNode) scrub(result);
    }

    private void extractChunks(JsonNode node) throws IOException {
        if (node.isObject()) {
            ObjectNode hit = (ObjectNode) node;
            JsonNode content = first(hit, "chunk_content", "chunkContent");
            JsonNode id = first(hit, "chunk_id", "chunkId");
            if (content != null && content.isTextual() && id != null && !id.isNull()) {
                JsonNode version = first(hit, "chunk_document_version", "chunkDocumentVersion", "document_version", "documentVersion");
                String hash = sha(content.asText()), key = id.asText() + ":" + (version == null ? "UNKNOWN:" + hash : version.asText());
                if (chunkHashes.containsKey(key) && !hash.equals(chunkHashes.get(key)))
                    throw new IOException("SOURCE_CHUNK_CONTENT_CHANGED: " + redact.apply(key));
                if (!chunkHashes.containsKey(key)) {
                    ObjectNode source = json.createObjectNode();
                    source.put("chunkRef", key); source.set("chunkId", id);
                    if (version != null) source.set("documentVersion", version);
                    source.put("contentSha256", hash); source.set("content", content);
                    ObjectNode metadata = hit.deepCopy(); metadata.remove(List.of("chunk_content", "chunkContent"));
                    source.set("metadata", metadata); append("source-chunks.jsonl", scrub(source)); chunkHashes.put(key, hash);
                }
                hit.remove(List.of("chunk_content", "chunkContent")); hit.put("chunkRef", key); hit.put("contentSha256", hash);
            }
            for (JsonNode child : hit) extractChunks(child);
        } else if (node.isArray()) for (JsonNode child : node) extractChunks(child);
    }

    private static JsonNode first(JsonNode node, String... names) {
        for (String name : names) if (node.hasNonNull(name)) return node.get(name);
        return null;
    }

    private void compactMessages(ObjectNode row) {
        Set<String> contents = new HashSet<>();
        for (String name : List.of("question", "actualAnswer")) if (row.path(name).isTextual()) contents.add(row.path(name).asText());
        for (JsonNode message : row.path("messages")) {
            if (!message.isObject() || !message.path("content").isTextual()) continue;
            String content = message.path("content").asText();
            if (!contents.add(content)) {
                ((ObjectNode) message).remove("content"); ((ObjectNode) message).put("contentSha256", sha(content));
            }
        }
    }

    private JsonNode scrub(JsonNode node) {
        if (node.isTextual()) return json.getNodeFactory().textNode(redact.apply(node.asText()));
        if (node.isArray()) { ArrayNode result = json.createArrayNode(); node.forEach(child -> result.add(scrub(child))); return result; }
        if (!node.isObject()) return node.deepCopy();
        ObjectNode result = json.createObjectNode();
        node.fields().forEachRemaining(field -> {
            String key = field.getKey().replaceAll("[^A-Za-z0-9]", "").toLowerCase(java.util.Locale.ROOT);
            boolean count = key.contains("token") && key.endsWith("count") && field.getValue().isNumber();
            boolean signatureFlag = key.equals("hasthoughtsignature") && field.getValue().isBoolean();
            boolean safeWireMetadata = (key.equals("credentialvariable") || key.equals("previouscredentialvariable"))
                    && field.getValue().isTextual() && field.getValue().asText().matches("GEMINI_API_KEY(?:_[0-9]+)?");
            safeWireMetadata |= Set.of("credentialswitchallowedbyallmodels503","credentialswitchallowedbyconfirmeddailyquota",
                    "thoughtsignatureonpart","thoughtsignaturenestedincall").contains(key)
                    && field.getValue().isBoolean();
            safeWireMetadata |= key.equals("previouscredentialactualmodelstatuses") && field.getValue().isObject();
            safeWireMetadata |= key.equals("previouscredentialconfirmeddailyquotamodels") && field.getValue().isArray()
                    && java.util.stream.StreamSupport.stream(field.getValue().spliterator(), false)
                            .allMatch(model -> model.isTextual() && model.asText().matches("[a-zA-Z0-9._-]+"));
            if (!signatureFlag && !safeWireMetadata && !count && (key.contains("secret") || key.contains("header") || key.contains("cookie")
                    || key.contains("token") || key.contains("credential") || key.contains("thoughtsignature")
                    || key.equals("thought") || key.equals("request") || key.equals("response")
                    || key.endsWith("requestbody") || key.endsWith("responsebody") || key.startsWith("privateresponseartifact"))) return;
            result.set(redact.apply(field.getKey()), scrub(field.getValue()));
        });
        return result;
    }

    static Map<String, Object> providerSummary(JsonNode response) {
        Map<String, Object> result = new LinkedHashMap<>(), usage = new LinkedHashMap<>();
        if (response.path("modelVersion").isTextual()) result.put("modelVersion", response.path("modelVersion").asText());
        response.path("usageMetadata").fields().forEachRemaining(field -> {
            if (field.getValue().isNumber()) usage.put(field.getKey(), field.getValue().numberValue());
        });
        result.put("usageMetadataNumeric", usage);
        Set<String> finishes = new java.util.LinkedHashSet<>(), functions = new java.util.LinkedHashSet<>();
        boolean signature = false;
        for (JsonNode candidate : response.path("candidates")) {
            if (candidate.path("finishReason").isTextual()) finishes.add(candidate.path("finishReason").asText());
            for (JsonNode part : candidate.path("content").path("parts")) {
                signature |= part.hasNonNull("thoughtSignature") || part.path("functionCall").hasNonNull("thoughtSignature");
                if (part.path("functionCall").path("name").isTextual()) functions.add(part.path("functionCall").path("name").asText());
            }
        }
        result.put("finishReasons", List.copyOf(finishes)); result.put("nativeFunctionCallNames", List.copyOf(functions));
        result.put("hasThoughtSignature", signature); return result;
    }

    private void append(String name, JsonNode value) throws IOException {
        Files.writeString(output.resolve(name), json.writer().without(SerializationFeature.INDENT_OUTPUT).writeValueAsString(value) + "\n",
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private void progress() throws IOException {
        Set<String> unresolved = new HashSet<>(pendingSequences); unresolved.removeAll(terminalSequences);
        Map<String, Object> counts = Map.of("finalizedCaseAttempts", caseAttempts.size(), "uniqueCaseIds", caseIds.size(),
                "terminalWireAttempts", terminalSequences.size(), "pendingWireAttempts", unresolved.size(),
                "sourceChunks", chunkHashes.size(), "updatedAtUtc", Instant.now().toString());
        Files.writeString(output.resolve("progress.json"), json.writeValueAsString(counts), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static String sha(String content) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException("SHA-256 unavailable", exception); }
    }
}
