package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KnowledgeLiveVectorCacheTest {
    @TempDir Path directory;
    @Test void wrongDimensionAndGenerationAreNeverCached() throws Exception {
        var cache = new KnowledgeLiveVectorCache(directory);
        byte[] request = "index-prompt-v1".getBytes(), invalid = "{\"embedding\":{\"values\":[1,2]}}".getBytes();
        cache.store("/v1beta/models/embedding:embedContent", request, invalid, "GEMINI_API_KEY");
        assertNull(cache.read("/v1beta/models/embedding:embedContent", request));
        assertNull(cache.read("/v1beta/models/generation:generateContent", request));
    }
    @Test void responseIsBoundToFullInputModelDimensionAndPromptAndCannotSurviveTampering() throws Exception {
        var cache = new KnowledgeLiveVectorCache(directory); String route = "/v1beta/models/gemini-embedding-2:embedContent";
        byte[] request = "{\"prompt\":\"v1\",\"dimension\":768}".getBytes();
        byte[] response = ("{\"embedding\":{\"values\":[" + "0.1,".repeat(767) + "0.1]}}").getBytes();
        cache.store(route, request, response, "GEMINI_API_KEY");
        assertArrayEquals(response, cache.read(route, request));
        assertNull(cache.read(route, "different-prompt".getBytes()));
        assertNull(cache.read(route.replace("embedding-2", "other-model"), request));
        Path file; try (var files = Files.list(directory)) { file = files.findFirst().orElseThrow(); }
        Files.writeString(file, Files.readString(file).replace("requestSha256", "invalidHash"));
        assertThrows(IllegalStateException.class, () -> cache.read(route, request));
    }
}
