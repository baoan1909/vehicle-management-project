package com.ban.vehicle_management.ai.golden;

import java.util.List;
import java.util.Map;

/** Collects an application protocol error without treating it as a completed case. */
final class KnowledgeLiveCasePolicy {
    enum Disposition { COMPLETED_UNGRADED, RECORD_ERROR_AND_CONTINUE, STOP }

    private KnowledgeLiveCasePolicy() { }

    static Disposition classify(Map<String, Object> result) {
        if (Boolean.TRUE.equals(result.get("unexpectedBusinessMutation"))) return Disposition.STOP;
        if (result.get("providerAttempts") instanceof List<?> attempts && !attempts.isEmpty()
                && attempts.getLast() instanceof Map<?,?> last
                && (!(last.get("httpStatus") instanceof Number status) || status.intValue() < 200 || status.intValue() >= 300)) return Disposition.STOP;
        if (result.get("runs") instanceof List<?> observed && !observed.isEmpty()
                && observed.getLast() instanceof Map<?, ?> last
                && java.util.Set.of("GEMINI_CANDIDATE_UNAVAILABLE", "GEMINI_REQUEST_BUDGET_EXHAUSTED", "GEMINI_API_KEY_MISSING")
                    .contains(String.valueOf(last.get("failure_code")))) return Disposition.STOP;
        if ("COMPLETED_UNGRADED".equals(result.get("executionStatus")))
            return "COMPLETED".equals(result.get("jobStatus")) ? Disposition.COMPLETED_UNGRADED : Disposition.STOP;
        if (!"FAILED".equals(result.get("jobStatus"))) return Disposition.STOP;
        if (!(result.get("toolCalls") instanceof List<?> tools) || !tools.isEmpty()) return Disposition.STOP;
        if (!(result.get("runs") instanceof List<?> runs) || runs.isEmpty()
                || !runs.stream().allMatch(r -> r instanceof Map<?, ?> run
                    && "TOOL_CALL_REQUIRED".equals(run.get("failure_code")))) return Disposition.STOP;
        if (!(result.get("providerAttempts") instanceof List<?> attempts) || attempts.isEmpty()
                || !attempts.stream().allMatch(a -> a instanceof Map<?, ?> attempt
                    && "UPSTREAM_RESPONSE_OBSERVED".equals(attempt.get("observationStatus"))
                    && attempt.get("httpStatus") instanceof Number status && status.intValue() == 200)
                || attempts.stream().noneMatch(a -> a instanceof Map<?, ?> attempt
                    && String.valueOf(attempt.get("path")).endsWith(":generateContent"))) return Disposition.STOP;
        return Disposition.RECORD_ERROR_AND_CONTINUE;
    }
}
