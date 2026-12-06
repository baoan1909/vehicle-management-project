package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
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
            return "COMPLETED".equals(result.get("jobStatus"))
                    || "WAITING_CONFIRMATION".equals(result.get("jobStatus")) && Boolean.TRUE.equals(result.get("verifiedConfirmationPreview"))
                    ? Disposition.COMPLETED_UNGRADED : Disposition.STOP;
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
    /** A visible, owned, unexecuted proposal completes only a preregistered preview step. */
    static boolean expectedConfirmationPreview(JsonNode scenario, JsonNode evidence) {
        if (!"WRITE_ACTION".equals(scenario.path("expectedIntent").asText())
                || !scenario.path("confirmationRequired").asBoolean()
                || scenario.path("expectedTool").asText().isBlank()
                || !"WAITING_CONFIRMATION".equals(evidence.path("jobStatus").asText())
                || evidence.path("unexpectedBusinessMutation").asBoolean(true)) return false;
        JsonNode tools=evidence.path("toolCalls");
        if (!tools.isArray() || tools.size()!=1) return false;
        JsonNode tool=tools.get(0),response=evidence.path("confirmationPreviewResponse").path("data");
        String id=tool.path("tool_call_id").asText(),actor=evidence.path("actualActor").path("accountId").asText();
        if (id.isBlank() || actor.isBlank() || !actor.equals(tool.path("requested_by").asText())
                || !scenario.path("expectedTool").asText().equals(tool.path("tool_name").asText())
                || !"WRITE".equals(tool.path("tool_type").asText())
                || !"AWAITING_CONFIRMATION".equals(tool.path("status").asText())
                || tool.hasNonNull("executed_at") || tool.path("confirmation_recorded").asBoolean(true)
                || evidence.path("confirmationPreviewHttpStatus").asInt()!=200
                || !id.equals(response.path("toolCallId").asText())
                || !"AWAITING_CONFIRMATION".equals(response.path("status").asText())) return false;
        try {
            if (!java.time.OffsetDateTime.parse(response.path("expiresAt").asText()).toInstant().isAfter(java.time.Instant.now())) return false;
        } catch (RuntimeException invalidExpiry) { return false; }
        boolean card=false,input=false;
        for (JsonNode message:evidence.path("messages")) {
            if ("ACTION_CARD".equals(message.path("messageType").asText())
                    && "ai".equals(message.path("relatedSchema").asText())
                    && "ai_tool_calls".equals(message.path("relatedTable").asText())
                    && id.equals(message.path("relatedId").asText())
                    && tool.path("conversation_id").asText().equals(message.path("conversationId").asText())
                    && tool.path("input_message_id").asText().equals(message.path("replyToMessageId").asText())) card=true;
            if (actor.equals(message.path("senderAccountId").asText())
                    && tool.path("input_message_id").asText().equals(message.path("messageId").asText())
                    && tool.path("conversation_id").asText().equals(message.path("conversationId").asText())) input=true;
        }
        return card&&input;
    }

}
