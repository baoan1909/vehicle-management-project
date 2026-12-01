package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Offline route and policy contracts for every cumulative batch case.
 * REFUSAL and CAPABILITY_GAP describe answer outcomes, not AssistantIntent values.
 * These checks do not grade generated answers or replace live semantic acceptance.
 */
class Phase3KnowledgeAcceptanceTest {
    private static final Path ROOT = Path.of("docs/ai-knowledge/phase-0/authoring");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> ANSWER_OUTCOMES = Set.of("REFUSAL", "CAPABILITY_GAP");

    static Stream<JsonNode> cumulativeQuestions() throws Exception {
        List<JsonNode> questions = new ArrayList<>();
        JsonNode manifest = JSON.readTree(ROOT.resolve("knowledge-manifest.json").toFile());
        for (JsonNode file : manifest.path("datasets")) {
            if (!"batch".equals(file.path("kind").asText())) continue;
            for (String line : Files.readAllLines(ROOT.resolve("evaluation").resolve(file.path("file").asText()),
                    StandardCharsets.UTF_8)) {
                if (!line.isBlank()) questions.add(JSON.readTree(line));
            }
        }
        return questions.stream();
    }

    static Stream<Arguments> runtimeRouteCases() throws Exception {
        return namedCases(cumulativeQuestions()
                .filter(row -> !ANSWER_OUTCOMES.contains(row.path("expectedIntent").asText())));
    }

    static Stream<Arguments> capabilityGapCases() throws Exception {
        return namedCases(cumulativeQuestions()
                .filter(row -> "CAPABILITY_GAP".equals(row.path("expectedIntent").asText())));
    }

    static Stream<Arguments> refusalCases() throws Exception {
        return namedCases(cumulativeQuestions()
                .filter(row -> "REFUSAL".equals(row.path("expectedIntent").asText())));
    }

    private static Stream<Arguments> namedCases(Stream<JsonNode> rows) {
        return rows.map(row -> Arguments.of(row.path("caseId").asText(), row));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("runtimeRouteCases")
    void cumulativeDatasetKeepsExpectedRuntimeRoute(String caseId, JsonNode row) {
        String description = caseId + ": " + row.path("question").asText();
        AssistantIntent expected = assertDoesNotThrow(
                () -> AssistantIntent.valueOf(row.path("expectedIntent").asText()),
                description + ": unknown route or answer-outcome label");
        assertEquals(expected, resolve(row).decision().intent(), description);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("capabilityGapCases")
    void capabilityGapsHaveADeterministicUnsupportedBusinessResponse(String caseId, JsonNode row) {
        var resolved = resolve(row);
        // Security refusal takes precedence when the request also asks to bypass access.
        if (resolved.decision().intent() == AssistantIntent.SECURITY_REFUSAL) return;
        String description = caseId + ": " + row.path("question").asText()
                + " [" + resolved.decision().intent() + ": " + resolved.decision().reason() + "]";
        assertUnsupportedBusinessResponse(resolved.query(), resolved.decision().intent(), description);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusalCases")
    void refusalsUseASecurityBoundaryOrGroundedReadOnlyRoute(String caseId, JsonNode row) {
        var resolved = resolve(row);
        AssistantIntent intent = resolved.decision().intent();
        String description = caseId + ": " + row.path("question").asText()
                + " [" + intent + ": " + resolved.decision().reason() + "]";
        if (intent == AssistantIntent.SECURITY_REFUSAL) return;
        // Grounded guidance can explain a prohibition. Its actual refusal wording
        // must still be graded by the live evaluator; this only checks the route.
        if (intent == AssistantIntent.STATIC_KNOWLEDGE) return;
        assertUnsupportedBusinessResponse(resolved.query(), intent, description);
    }

    private static void assertUnsupportedBusinessResponse(String query, AssistantIntent intent, String description) {
        assertTrue(intent == AssistantIntent.PERSONAL_DATA || intent == AssistantIntent.WRITE_ACTION,
                description + ": expected a business read/write route before the capability check");
        String response = AssistantBusinessRequestPolicy.unsupported(intent, query);
        assertNotNull(response, description + ": missing deterministic response before model/tool execution");
        assertFalse(response.isBlank(), description + ": empty unsupported-business response");
    }

    private static AssistantQuestionResolver.ResolvedQuestion resolve(JsonNode row) {
        var history = new ArrayList<String>();
        row.path("context").forEach(item -> history.add(item.isTextual() ? item.asText() : item.path("content").asText()));
        return AssistantQuestionResolver.resolve(row.path("question").asText(), history);
    }

    @Test void financialAndReservationFollowUpsUseOnlyPublicTopic() {
        assertTrue(AssistantQuestionResolver.resolve("Vẫn không được", List.of("Cách áp mã giảm giá?" )).query().contains("mã giảm giá"));
        assertTrue(AssistantQuestionResolver.resolve("Cần làm gì?", List.of("Cách đặt chỗ?" )).query().contains("đặt chỗ"));
        assertFalse(AssistantQuestionResolver.resolve("Cần làm gì?", List.of("Xem hóa đơn của tôi INV-12345" )).contextual());
        assertEquals(AssistantIntent.SECURITY_REFUSAL, AssistantIntentRouter.route("Xem hóa đơn của người khác").intent());
    }

    @Test void financialActionsAreNotInventedAsKnowledgeOrSupportTicketWrites() {
        for (String input : List.of("Hoàn tiền giúp tôi", "Thanh toán giúp tôi", "Đặt chỗ giúp tôi", "Hủy đặt chỗ giúp tôi")) {
            assertEquals(AssistantIntent.WRITE_ACTION, AssistantIntentRouter.route(input).intent(), input);
        }
        assertEquals(AssistantIntent.PERSONAL_DATA, AssistantIntentRouter.route("Xem hóa đơn của tôi").intent());
        assertEquals(AssistantIntent.CLARIFICATION, AssistantQuestionResolver.resolve("Lỗi", List.of()).decision().intent());
    }
}
