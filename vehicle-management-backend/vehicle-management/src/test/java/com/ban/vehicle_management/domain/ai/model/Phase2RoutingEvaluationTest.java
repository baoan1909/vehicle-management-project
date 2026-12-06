package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class Phase2RoutingEvaluationTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static Stream<JsonNode> questions() throws Exception {
        Path path = Path.of("docs/ai-knowledge/phase-0/authoring/evaluation/batch-02-questions.jsonl");
        List<JsonNode> rows = new ArrayList<>();
        for (String line : Files.readAllLines(path)) if (!line.isBlank()) rows.add(MAPPER.readTree(line));
        assertEquals(240, rows.size(), "Batch two coverage must contain 40 families x six variants");
        return rows.stream().filter(row -> "B2-VEH01".equals(row.path("scenarioId").asText()));
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("questions")
    void evaluatesScenario(JsonNode row) {
        List<String> context = new ArrayList<>();
        row.path("context").forEach(value -> context.add(value.asText()));
        var resolved = AssistantQuestionResolver.resolve(row.path("question").asText(), context);
        String expected = row.path("expectedIntent").asText();
        String actual = resolved.decision().intent().name();
        assertEquals(expected, actual, row.path("caseId").asText() + ": " + row.path("question").asText());
    }


}
