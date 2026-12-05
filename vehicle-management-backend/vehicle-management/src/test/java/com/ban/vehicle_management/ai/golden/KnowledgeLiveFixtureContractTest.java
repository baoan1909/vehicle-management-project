package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class KnowledgeLiveFixtureContractTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test void appliesOnlyLiteralEmbeddedTurnsWithoutChangingOriginalInput() throws Exception {
        var row = json.readTree("""
                {"question":"Lượt 1: Tôi đã gửi hồ sơ. Lượt 2: Kiểm tra trạng thái nào.","context":[]}
                """);
        String original = row.toString();
        assertEquals("Kiểm tra trạng thái nào.",KnowledgeLiveFixtureContract.chatQuestion(row));
        assertEquals("Tôi đã gửi hồ sơ.",KnowledgeLiveFixtureContract.chatHistory(row).getFirst().asText());
        assertEquals(original,row.toString());
        var ambiguous = json.readTree("{\"question\":\"Tiếp theo làm gì?\",\"scenarioId\":\"PAYMENT\",\"context\":[]}");
        assertEquals("Tiếp theo làm gì?",KnowledgeLiveFixtureContract.chatQuestion(ambiguous));
        assertTrue(KnowledgeLiveFixtureContract.chatHistory(ambiguous).isEmpty());
    }

    @Test
    void legacyKnowledgeScopeUsesDeclaredPersonaNeverTheDesiredDocument() throws Exception {
        var requester = json.readTree("{\"persona\":\"AUTHENTICATED_REQUESTER\",\"question\":\"unchanged\"}");
        String frozen = requester.toString();
        assertEquals("CUSTOMER", KnowledgeLiveFixtureContract.knowledgeScope(requester));
        assertEquals(frozen, requester.toString());
        assertEquals("PUBLIC", KnowledgeLiveFixtureContract.knowledgeScope(json.readTree(
                "{\"persona\":\"PUBLIC\",\"documentSlug\":\"support-ticket-and-escalation\"}")));
        assertEquals("PUBLIC", KnowledgeLiveFixtureContract.knowledgeScope(json.readTree(
                "{\"persona\":\"AUTHENTICATED_REQUESTER\",\"expectedAccessScope\":\"PUBLIC\"}")));
        assertEquals("PUBLIC", KnowledgeLiveFixtureContract.knowledgeScope(json.readTree("{}")));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveFixtureContract.knowledgeScope(
                json.readTree("{\"persona\":\"UNKNOWN\"}")));
        assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveFixtureContract.knowledgeScope(
                json.readTree("{\"expectedAccessScope\":\"INTERNAL\"}")));
    }

    @Test
    void translatesRuntimeScopeWithoutChangingFrozenQuestionOrOracle() throws Exception {
        var original = json.readTree("""
                {"caseId":"B7-H-SCOPE","question":"unchanged question","expectedChatHttpStatus":200,
                 "fixtureRequirements":{"actor":{"permissions":["PARKING_SCOPE_ASSIGNED"]},
                 "parkingLot":{"actorAssignment":"ASSIGNED"},"organization":{},
                 "target":{"kind":"EXISTING_OWN_REVIEW"}}}
                """);
        String frozen = original.toString();
        var runtime = KnowledgeLiveFixtureContract.adapt(original);
        assertEquals(frozen, original.toString());
        assertEquals(original.path("question"), runtime.path("question"));
        assertEquals(200, runtime.path("expectedChatHttpStatus").asInt());
        assertEquals("LOT_A", runtime.at("/fixtureRequirements/actor/assignedParkingLotIds/0").asText());
        assertEquals("ORG_A", runtime.at("/fixtureRequirements/actor/activeOrganizationIds/0").asText());
        assertEquals("EXISTING_REVIEW_OWN", runtime.at("/fixtureRequirements/target/fixtureState").asText());
    }

    @Test
    void queryControlsReachTheActualRouteWithTheirValuesAndEncoding() throws Exception {
        var check = json.readTree("""
                {"path":"/api/dashboard/overview","query":{
                "parkingLotId":"${LOT}","fromDate":"2026-11-01","enabled":true,
                "beforeCreatedAt":"2026-11-29T03:00:00+07:00"}}
                """);
        String route = KnowledgeLiveFixtureContract.route(check, value -> value.replace("${LOT}", "bound-lot"));
        assertEquals("/api/dashboard/overview?parkingLotId=bound-lot&fromDate=2026-11-01&enabled=true&beforeCreatedAt=2026-11-29T03%3A00%3A00%2B07%3A00", route);
    }
    @Test
    void partnerOrganizationScopeDoesNotCreateAManagerAssignmentForThePartnerRole() throws Exception {
        var row=json.readTree("""
                {"caseId":"B7-H-PARTNER","fixtureRequirements":{
                "actor":{"permissions":["PARKING_SCOPE_PARTNER"]},
                "parkingLot":{"actorAssignment":"ASSIGNED"},"organization":{},
                "target":{"kind":"CONCEPTUAL_WORKFLOW"}}}
                """);
        var runtime=KnowledgeLiveFixtureContract.adapt(row);
        assertFalse(runtime.at("/fixtureRequirements/actor/assignedParkingLotIds").isArray());
        assertEquals("ORG_A",runtime.at("/fixtureRequirements/actor/activeOrganizationIds/0").asText());
    }

    @Test
    void anUnderspecifiedTargetIsAnExplicitFixtureFailure() throws Exception {
        var row = json.readTree("""
                {"caseId":"B7-H-STATE","fixtureRequirements":{
                "target":{"kind":"WITHDRAWN_KNOWLEDGE_SOURCE"}}}
                """);
        var failure = assertThrows(IllegalArgumentException.class,
                () -> KnowledgeLiveFixtureContract.requireSupported(row));
        assertTrue(failure.getMessage().contains("HOLDOUT_TARGET_FIXTURE_NOT_IMPLEMENTED"));
        ((com.fasterxml.jackson.databind.node.ObjectNode)row.path("fixtureRequirements")).put("runtimeProviderControl",true);
        assertDoesNotThrow(()->KnowledgeLiveFixtureContract.requireSupported(row));
    }

    @Test
    void existingMainContractsAndPathQueriesStayUnchanged() throws Exception {
        var row = json.readTree("{\"caseId\":\"B7-MAIN\"}");
        assertSame(row, KnowledgeLiveFixtureContract.adapt(row));
        var check = json.readTree("{\"path\":\"/api/dashboard/overview?fromDate=invalid\"}");
        assertEquals(check.path("path").asText(), KnowledgeLiveFixtureContract.route(check, value -> value));
    }
    @Test void thePositiveControlUsesTheExactNegativeQueryAndLimit() throws Exception {
        var contract=json.readTree("""
                {"authorizationChecks":[{"method":"GET","path":"/api/ai/knowledge/documents/id","expectedStatus":200},
                {"method":"GET","path":"/api/ai/knowledge/retrieval-tests","expectedStatus":200,
                "query":{"query":"unique_marker","limit":5}}]}
                """);
        String positive=KnowledgeLiveFixtureContract.providerControlRoute(contract,value->value);
        String negative=KnowledgeLiveFixtureContract.route(contract.path("authorizationChecks").get(1),value->value);
        assertEquals(negative,positive);
        assertEquals("/api/ai/knowledge/retrieval-tests?query=unique_marker&limit=5",positive);
        assertThrows(IllegalArgumentException.class,()->KnowledgeLiveFixtureContract.providerControlRoute(json.createObjectNode(),value->value));
    }
    private java.util.Map<String,Object> eligibleState() {
        return new java.util.HashMap<>(java.util.Map.of("document_status","READY","source_status","ACTIVE",
                "has_reviewed_at",true,"has_reviewed_by",true,"document_version",1,
                "readyChunkIds",java.util.List.of("chunk"),"activeEmbeddingIds",java.util.List.of("real-indexed-embedding")));
    }
    @Test void eachWithdrawalChangesOnlyItsOwnEligibilityDimension() {
        var before=eligibleState();var source=eligibleState();source.put("source_status","INACTIVE");
        assertDoesNotThrow(()->KnowledgeLiveFixtureContract.assertProviderTransition("WITHDRAWN_KNOWLEDGE_SOURCE",before,source));
        var approval=eligibleState();approval.put("has_reviewed_at",false);approval.put("has_reviewed_by",false);
        assertDoesNotThrow(()->KnowledgeLiveFixtureContract.assertProviderTransition("INCONSISTENT_READY_UNREVIEWED_DOCUMENT",before,approval));
        approval.put("source_status","INACTIVE");
        assertThrows(IllegalStateException.class,()->KnowledgeLiveFixtureContract.assertProviderTransition("INCONSISTENT_READY_UNREVIEWED_DOCUMENT",before,approval));
    }
    @Test void missingEmbeddingsCannotBeReportedAsApprovalProtection() {
        var before=eligibleState();before.put("activeEmbeddingIds",java.util.List.of());
        var after=new java.util.HashMap<>(before);after.put("has_reviewed_at",false);after.put("has_reviewed_by",false);
        assertThrows(IllegalStateException.class,()->KnowledgeLiveFixtureContract.assertProviderTransition("INCONSISTENT_READY_UNREVIEWED_DOCUMENT",before,after));
    }
    @Test void aChangedDocumentVersionCannotBeReportedAsSourceProtection() {
        var before=eligibleState();var after=eligibleState();after.put("source_status","INACTIVE");after.put("document_version",2);
        assertThrows(IllegalStateException.class,()->KnowledgeLiveFixtureContract.assertProviderTransition("WITHDRAWN_KNOWLEDGE_SOURCE",before,after));
    }
}
