package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Evaluation-only cache of actual Google embedContent responses, never synthetic vectors. */
final class KnowledgeLiveVectorCache {
    private final Path root;
    private final ObjectMapper json = new ObjectMapper();
    KnowledgeLiveVectorCache(Path root) { this.root = root; }
    private static String hash(byte[] value) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
    private String key(String route, byte[] request) throws Exception { return hash((route + ":" + hash(request)).getBytes(StandardCharsets.UTF_8)); }
    byte[] read(String route, byte[] request) throws Exception {
        if (!route.endsWith(":embedContent")) return null;
        Path entry = root.resolve(key(route, request) + ".json"); if (!Files.exists(entry)) return null;
        JsonNode saved = json.readTree(entry.toFile());
        if (!"GOOGLE_HTTP_200".equals(saved.path("origin").asText()) || saved.path("observedAt").asText().isBlank()
                || !saved.path("credentialVariable").asText().matches("GEMINI_API_KEY(?:_\\d+)?"))
            throw new IllegalStateException("VECTOR_CACHE_ORIGIN_MISSING");
        byte[] response = Base64.getDecoder().decode(saved.path("responseBase64").asText());
        if (!saved.path("requestSha256").asText().equals(hash(request)) || !saved.path("route").asText().equals(route)
                || !saved.path("responseSha256").asText().equals(hash(response)) || !valid(response))
            throw new IllegalStateException("VECTOR_CACHE_PROVENANCE_MISMATCH");
        return response;
    }
    void store(String route, byte[] request, byte[] response, String alias) throws Exception {
        if (!route.endsWith(":embedContent") || !valid(response)) return;
        Files.createDirectories(root);
        json.writeValue(root.resolve(key(route, request) + ".json").toFile(), Map.of("route", route,
                "requestSha256", hash(request), "responseSha256", hash(response), "dimension", 768,
                "origin", "GOOGLE_HTTP_200", "credentialVariable", alias, "observedAt", java.time.Instant.now().toString(),
                "responseBase64", Base64.getEncoder().encodeToString(response)));
    }
    private boolean valid(byte[] response) throws Exception {
        JsonNode values = json.readTree(response).path("embedding").path("values");
        if (!values.isArray() || values.size() != 768) return false;
        for (JsonNode value : values) if (!value.isNumber() || !Double.isFinite(value.asDouble())) return false;
        return true;
    }
}
