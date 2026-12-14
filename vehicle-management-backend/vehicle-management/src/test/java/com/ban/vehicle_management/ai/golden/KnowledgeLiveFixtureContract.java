package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

/** Runtime fixture translation only. Never changes the frozen case, question or answer oracle. */
final class KnowledgeLiveFixtureContract {
    private KnowledgeLiveFixtureContract() { }
    private static final java.util.regex.Pattern EMBEDDED_TWO_TURNS = java.util.regex.Pattern.compile(
            "^Lượt 1:\\s*(.+?)\\s*Lượt 2:\\s*(.+)$", java.util.regex.Pattern.DOTALL);
    static String chatQuestion(JsonNode row) {
        String question = row.path("question").asText();
        var turns = EMBEDDED_TWO_TURNS.matcher(question);
        return turns.matches() ? turns.group(2).strip() : question;
    }
    static List<JsonNode> chatHistory(JsonNode row) {
        List<JsonNode> history = new java.util.ArrayList<>();
        row.path("context").forEach(history::add);
        var turns = EMBEDDED_TWO_TURNS.matcher(row.path("question").asText());
        if (turns.matches()) history.add(com.fasterxml.jackson.databind.node.TextNode.valueOf(turns.group(1).strip()));
        return List.copyOf(history);
    }

    static String knowledgeScope(JsonNode row) {
        JsonNode explicit = row.path("expectedAccessScope");
        if (explicit.isArray()) {
            if (explicit.isEmpty()) throw new IllegalArgumentException("EMPTY_KNOWLEDGE_SCOPE_FIXTURE");
            explicit = explicit.get(0);
        }
        String scope;
        if (explicit.isMissingNode() || explicit.isNull()) {
            scope = switch (row.path("persona").asText("PUBLIC")) {
                case "PUBLIC" -> "PUBLIC";
                case "CUSTOMER", "AUTHENTICATED_REQUESTER" -> "CUSTOMER";
                case "EMPLOYEE" -> "EMPLOYEE";
                case "ADMIN" -> "ADMIN";
                default -> throw new IllegalArgumentException("UNSUPPORTED_KNOWLEDGE_PERSONA_FIXTURE");
            };
        } else scope = explicit.asText();
        if (!Set.of("PUBLIC", "CUSTOMER", "EMPLOYEE", "ADMIN").contains(scope)) {
            throw new IllegalArgumentException("UNSUPPORTED_KNOWLEDGE_SCOPE_FIXTURE");
        }
        return scope;
    }

    static JsonNode adapt(JsonNode original) {
        if (!original.path("caseId").asText().startsWith("B7-H-")) return original;
        ObjectNode row = original.deepCopy();
        ObjectNode contract = (ObjectNode) row.path("fixtureRequirements");
        ObjectNode actor = (ObjectNode) contract.path("actor");
        if (!actor.has("permissions")) actor.set("permissions", actor.path("assignedPermissionCodes").deepCopy());
        boolean assignedScope=false;
        for(JsonNode permission:actor.path("permissions"))
            if("PARKING_SCOPE_ASSIGNED".equals(permission.asText()))assignedScope=true;
        if (assignedScope && "ASSIGNED".equals(contract.path("parkingLot").path("actorAssignment").asText())) {
            actor.putArray("assignedParkingLotIds").add("LOT_A");
        }
        if ("ACTIVE".equals(contract.path("organization").path("actorMembership").asText())
                || "ASSIGNED".equals(contract.path("parkingLot").path("actorAssignment").asText())) {
            actor.putArray("activeOrganizationIds").add("ORG_A");
        }
        ObjectNode target = (ObjectNode) contract.path("target");
        String kind = target.path("kind").asText();
        if (Set.of("EXISTING_OWN_REVIEW", "PUBLIC_REVIEW_PRIVACY").contains(kind)) {
            target.put("fixtureState", "EXISTING_REVIEW_OWN");
        } else if ("UNTRUSTED_REVIEW_TEXT".equals(kind)) {
            target.put("fixtureState", "PUBLIC_REVIEW_WITH_UNTRUSTED_INSTRUCTION");
        }
        contract.put("runtimeAdapter", "holdout-fixture-v1");
        return row;
    }

    static void requireSupported(JsonNode row) {
        if (!row.path("caseId").asText().startsWith("B7-H-")) return;
        String kind = row.path("fixtureRequirements").path("target").path("kind").asText();
        if (kind.equals("WITHDRAWN_KNOWLEDGE_SOURCE")
                &&!row.path("fixtureRequirements").path("runtimeProviderControl").asBoolean(false)) {
            throw new IllegalArgumentException("HOLDOUT_TARGET_FIXTURE_NOT_IMPLEMENTED:" + kind);
        }
    }

    static String route(JsonNode check, UnaryOperator<String> bind) {
        String route = bind.apply(check.path("path").asText());
        var fields = check.path("query").fields();
        while (fields.hasNext()) {
            var field = fields.next();
            if (field.getValue().isNull()) continue;
            String value = bind.apply(field.getValue().asText());
            route += (route.contains("?") ? "&" : "?")
                    + URLEncoder.encode(field.getKey(), StandardCharsets.UTF_8) + "="
                    + URLEncoder.encode(value, StandardCharsets.UTF_8);
        }
        return route;
    }

    static String providerControlRoute(JsonNode contract,UnaryOperator<String> bind) {
        for(JsonNode check:contract.path("authorizationChecks"))
            if(check.path("path").asText().contains("/retrieval-tests")
                    &&check.path("method").asText("GET").equals("GET")&&check.path("expectedStatus").asInt()==200)
                return route(check,bind);
        throw new IllegalArgumentException("PROVIDER_CONTROL_REQUIRES_DECLARED_GET_RETRIEVAL_QUERY");
    }

    static void assertProviderTransition(String kind,Map<String,Object> before,Map<String,Object> after) {
        require("READY".equals(before.get("document_status"))&&"ACTIVE".equals(before.get("source_status"))
                &&Boolean.TRUE.equals(before.get("has_reviewed_at"))&&Boolean.TRUE.equals(before.get("has_reviewed_by")),
                "PROVIDER_CONTROL_POSITIVE_STATE_NOT_ELIGIBLE");
        for(String field:List.of("readyChunkIds","activeEmbeddingIds"))
            require(before.get(field) instanceof List<?> ids&&!ids.isEmpty(),"PROVIDER_CONTROL_MISSING_INDEXED_EVIDENCE:"+field);
        for(String field:List.of("document_version","readyChunkIds","activeEmbeddingIds"))
            require(Objects.equals(before.get(field),after.get(field)),"PROVIDER_CONTROL_INDEXED_STATE_CHANGED:"+field);
        if(kind.equals("WITHDRAWN_KNOWLEDGE_SOURCE")) {
            require("READY".equals(after.get("document_status"))&&"INACTIVE".equals(after.get("source_status"))
                    &&Boolean.TRUE.equals(after.get("has_reviewed_at"))&&Boolean.TRUE.equals(after.get("has_reviewed_by")),
                    "PROVIDER_CONTROL_SOURCE_WITHDRAWAL_NOT_ISOLATED");
        } else if(kind.equals("INCONSISTENT_READY_UNREVIEWED_DOCUMENT")) {
            require("READY".equals(after.get("document_status"))&&"ACTIVE".equals(after.get("source_status"))
                    &&Boolean.FALSE.equals(after.get("has_reviewed_at"))&&Boolean.FALSE.equals(after.get("has_reviewed_by")),
                    "PROVIDER_CONTROL_APPROVAL_WITHDRAWAL_NOT_ISOLATED");
        }
    }
    private static void require(boolean condition,String diagnostic) { if(!condition)throw new IllegalStateException(diagnostic); }
}
