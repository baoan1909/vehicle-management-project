package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KnowledgeLiveCasePolicyTest {
    @ParameterizedTest @ValueSource(strings = {"GEMINI_CANDIDATE_UNAVAILABLE", "GEMINI_REQUEST_BUDGET_EXHAUSTED", "GEMINI_API_KEY_MISSING"})
    void aCompletedFallbackMessageCannotConcealProviderUnavailability(String code) {
        var result=missingTool();result.put("executionStatus","COMPLETED_UNGRADED");result.put("jobStatus","COMPLETED");
        result.put("runs",List.of(Map.of("failure_code",code)));
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP,KnowledgeLiveCasePolicy.classify(result));
    }
    private Map<String, Object> missingTool() {
        Map<String, Object> result = new HashMap<>();
        result.put("executionStatus", "ERROR_OR_TIMEOUT");
        result.put("jobStatus", "FAILED");
        result.put("unexpectedBusinessMutation", false);
        result.put("toolCalls", List.of());
        result.put("runs", List.of(Map.of("failure_code", "TOOL_CALL_REQUIRED")));
        result.put("providerAttempts", List.of(Map.of("observationStatus", "UPSTREAM_RESPONSE_OBSERVED",
                "httpStatus", 200, "path", "/models/approved-model:generateContent")));
        return result;
    }

    @Test void successfulExecutionStillRequiresSemanticGrading() {
        var result = missingTool(); result.put("executionStatus", "COMPLETED_UNGRADED"); result.put("jobStatus", "COMPLETED");
        assertEquals(KnowledgeLiveCasePolicy.Disposition.COMPLETED_UNGRADED, KnowledgeLiveCasePolicy.classify(result));
    }

    @Test void applicationProtocolFailureIsCollectedWithoutBecomingCompleted() {
        var result = missingTool();
        assertEquals(KnowledgeLiveCasePolicy.Disposition.RECORD_ERROR_AND_CONTINUE, KnowledgeLiveCasePolicy.classify(result));
        assertEquals("ERROR_OR_TIMEOUT", result.get("executionStatus"));
        assertEquals("FAILED", result.get("jobStatus"));
        result.put("executionStatus", "COMPLETED_UNGRADED");
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
    }

    @ParameterizedTest @ValueSource(ints = {0, 429, 503})
    void providerProblemsStopTheRun(int status) {
        var result = missingTool();
        result.put("providerAttempts", List.of(Map.of("observationStatus", "UPSTREAM_RESPONSE_OBSERVED",
                "httpStatus", status, "path", "/models/approved-model:generateContent")));
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
        result.put("executionStatus","COMPLETED_UNGRADED");result.put("jobStatus","COMPLETED");
        result.put("runs",List.of());
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP,KnowledgeLiveCasePolicy.classify(result));
    }

    @Test void aToolAttemptOrBusinessMutationCannotBeSilentlySkipped() {
        var result = missingTool(); result.put("toolCalls", List.of(Map.of("tool", "example")));
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
        result = missingTool(); result.put("executionStatus", "COMPLETED_UNGRADED"); result.put("unexpectedBusinessMutation", true);
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
    }

    @Test void unknownFailuresAndUnfinishedJobsStopTheRun() {
        var result = missingTool(); result.put("runs", List.of(Map.of("failure_code", "OUTPUT_VALIDATION_FAILED")));
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
        result = missingTool(); result.put("jobStatus", "PENDING");
        assertEquals(KnowledgeLiveCasePolicy.Disposition.STOP, KnowledgeLiveCasePolicy.classify(result));
    }
}
