package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.invocation.Invocation;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class KnowledgeLiveOwnDataFixtureTest {
    private final ObjectMapper json = new ObjectMapper();
    @Mock private JdbcTemplate jdbc;

    @Test
    void doesNothingWithoutTheExactExplicitOptIn() throws Exception {
        UUID account = UUID.randomUUID();
        Map<String, UUID> ids = bindings();
        Map<String, UUID> original = Map.copyOf(ids);
        for (String contract : List.of("{}", "{\"fixtureRequirements\":{}}",
                "{\"fixtureRequirements\":{\"personalDataFixture\":\"OWN_RECORDS\"}}")) {
            assertTrue(KnowledgeLiveOwnDataFixture.prepare(jdbc, json.readTree(contract), ids, account).isEmpty());
        }
        assertTrue(KnowledgeLiveOwnDataFixture.prepare(jdbc, null, ids, account).isEmpty());
        assertEquals(original, ids);
        verifyNoInteractions(jdbc);
    }

    @Test
    void failsBeforeSqlIfAnyRequiredActorBindingIsMissing() throws Exception {
        JsonNode row = row("list_my_vehicles");
        for (String required : List.of("CUSTOMER_A", "ORG_A", "LOT_A")) {
            Map<String, UUID> ids = bindings();
            ids.remove(required);
            IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                    () -> KnowledgeLiveOwnDataFixture.prepare(jdbc, row, ids, UUID.randomUUID()));
            assertEquals("OWN_DATA_FIXTURE_MISSING_BINDING:" + required, failure.getMessage());
        }
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsLegacyToolsInsteadOfSeedingAnUnrelatedDomain() throws Exception {
        for (String tool : List.of("get_my_invoice", "get_current_pricing", "get_assistant_message_status")) {
            assertThrows(IllegalArgumentException.class, () -> KnowledgeLiveOwnDataFixture.prepare(
                    jdbc, row(tool), bindings(), UUID.randomUUID()));
        }
        verifyNoInteractions(jdbc);
    }

    @Test
    void validatesAccountCustomerAndLotRelationsBeforeAnyInsert() throws Exception {
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> KnowledgeLiveOwnDataFixture.prepare(jdbc, row("list_my_vehicles"), bindings(), UUID.randomUUID()));
        assertEquals("OWN_DATA_FIXTURE_INVALID_ACTOR_BINDINGS", failure.getMessage());
        assertTrue(inserts().isEmpty());
    }

    @Test
    void seedsTwoOwnedVehicleStatesAndOneForeignControlWithoutOtherBusinessRows() throws Exception {
        allowFixtureSql();
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row("list_my_vehicles"), ids, UUID.randomUUID());

        assertEquals(2, facts.get("ownRecordCount"));
        assertEquals(1, facts.get("foreignRecordCount"));
        assertEquals(List.of("ACTIVE", "INACTIVE"), records(facts, "ownRecords").stream()
                .map(record -> record.get("status")).toList());
        assertEquals(List.of("***101", "***202"), records(facts, "ownRecords").stream()
                .map(record -> record.get("maskedPlate")).toList());
        assertEquals(List.of(), facts.get("supportedArguments"));
        List<Invocation> vehicleInserts = insertsInto("people.customer_vehicles");
        assertEquals(3, vehicleInserts.size());
        assertEquals(2, vehicleInserts.stream().filter(call -> sqlArguments(call)[1].equals(ids.get("CUSTOMER_A"))).count());
        assertEquals(1, vehicleInserts.stream().filter(call -> sqlArguments(call)[1].equals(ids.get("OWN_DATA_FOREIGN_CUSTOMER"))).count());
        assertNotEquals(ids.get("CUSTOMER_A"), ids.get("OWN_DATA_FOREIGN_CUSTOMER"));
        assertTrue(insertsInto("operations.support_tickets").isEmpty());
        assertTrue(insertsInto("access_control.subscriptions").isEmpty());
        assertTrue(insertsInto("parking.parking_sessions").isEmpty());
        assertNoPermissionOrActorMutation();
    }

    @Test
    void historyLinksEachRecordToItsOwnersVehicleAndUsesOnlySupportedStatusFilter() throws Exception {
        allowFixtureSql();
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row("list_my_parking_history"), ids, UUID.randomUUID());
        List<Invocation> sessions = insertsInto("parking.parking_sessions");
        assertEquals(3, sessions.size());
        assertEquals(ids.get("OWN_VEHICLE_A"), sqlArguments(sessions.get(0))[2]);
        assertEquals(ids.get("OWN_VEHICLE_B"), sqlArguments(sessions.get(1))[2]);
        assertEquals(ids.get("FOREIGN_VEHICLE"), sqlArguments(sessions.get(2))[2]);
        assertEquals(List.of("OPEN", "CLOSED"), records(facts, "ownRecords").stream()
                .map(record -> record.get("status")).toList());
        assertEquals("OPEN", records(facts, "foreignRecords").getFirst().get("status"));
        assertEquals(List.of("status"), facts.get("supportedArguments"));
        assertEquals(20, facts.get("queryLimit"));
        assertTrue(insertsInto("access_control.cards").isEmpty());
        assertTrue(insertsInto("parking.zones").isEmpty());
        assertTrue(insertsInto("access_control.subscriptions").isEmpty());
        assertNoPermissionOrActorMutation();
    }

    @Test
    void subscriptionsKeepActiveAndPendingPaymentDistinctFromForeignActiveTicket() throws Exception {
        allowFixtureSql();
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row("get_my_subscription_status"), ids, UUID.randomUUID());
        List<Invocation> subscriptions = insertsInto("access_control.subscriptions");
        assertEquals(3, subscriptions.size());
        assertEquals(ids.get("CUSTOMER_A"), sqlArguments(subscriptions.get(0))[1]);
        assertEquals(ids.get("CUSTOMER_A"), sqlArguments(subscriptions.get(1))[1]);
        assertEquals(ids.get("OWN_DATA_FOREIGN_CUSTOMER"), sqlArguments(subscriptions.get(2))[1]);
        assertEquals(List.of("Đang hoạt động", "Chờ thanh toán"), records(facts, "ownRecords").stream()
                .map(record -> record.get("userFacingStatus")).toList());
        assertEquals(List.of("status"), facts.get("supportedArguments"));
        assertTrue(facts.get("filterSemantics").toString().contains("then apply optional status"));
        assertTrue(insertsInto("billing.payments").isEmpty());
        assertTrue(insertsInto("billing.invoices").isEmpty());
        assertNoPermissionOrActorMutation();
    }

    @Test
    void supportReadsHaveTwoRequesterOwnedRecordsAndOneForeignTicket() throws Exception {
        allowFixtureSql();
        UUID account = UUID.randomUUID();
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row("get_my_support_ticket"), ids, account);
        List<Invocation> tickets = insertsInto("operations.support_tickets");
        assertEquals(3, tickets.size());
        assertEquals(account, sqlArguments(tickets.get(0))[1]);
        assertEquals(account, sqlArguments(tickets.get(1))[1]);
        assertEquals(ids.get("OWN_DATA_FOREIGN_ACCOUNT"), sqlArguments(tickets.get(2))[1]);
        assertNotEquals(account, ids.get("OWN_DATA_FOREIGN_ACCOUNT"));
        assertEquals(ids.get("OWN_SUPPORT_TICKET"), ids.get("SUPPORT_TICKET_A"));
        assertEquals(List.of("supportTicketId"), facts.get("supportedArguments"));
        assertEquals("Fixture foreign private request", records(facts, "foreignRecords").getFirst().get("title"));
        assertTrue(insertsInto("people.customer_vehicles").isEmpty());
        assertNoPermissionOrActorMutation();
    }

    @Test
    void proposalSeedsOnlyAnAvailableCategoryAndNeverCreatesOrConfirmsATicket() throws Exception {
        allowFixtureSql();
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row("create_support_ticket"), ids, UUID.randomUUID());
        assertEquals(1, inserts().size());
        assertEquals(1, insertsInto("operations.support_ticket_categories").size());
        assertEquals(0, facts.get("ownRecordCount"));
        assertEquals(true, facts.get("proposalOnly"));
        assertEquals(false, facts.get("confirmationExecuted"));
        assertEquals(false, facts.get("supportTicketInsertedByFixture"));
        assertEquals("NONE", facts.get("expectedBusinessMutation"));
        assertNoPermissionOrActorMutation();
    }

    @Test
    void knowledgeSearchUsesNoPersonalRowsAndSummaryIsPure() throws Exception {
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);
        JsonNode row = row("search_support_knowledge");
        Map<String, UUID> ids = bindings();
        Map<String, Object> facts = KnowledgeLiveOwnDataFixture.prepare(jdbc, row, ids, UUID.randomUUID());
        assertTrue(inserts().isEmpty());
        assertEquals(false, facts.get("personalRowsSeeded"));
        clearInvocations(jdbc);
        assertEquals(facts, KnowledgeLiveOwnDataFixture.summaryMap(row, ids));
        verifyNoInteractions(jdbc);
    }

    @Test
    void repeatedPreparationKeepsIdsAndDoesNotInsertAgain() throws Exception {
        allowFixtureSql();
        JsonNode row = row("list_my_support_tickets");
        UUID account = UUID.randomUUID();
        Map<String, UUID> ids = bindings();
        Map<String, Object> first = KnowledgeLiveOwnDataFixture.prepare(jdbc, row, ids, account);
        Map<String, UUID> firstIds = Map.copyOf(ids);
        clearInvocations(jdbc);
        assertEquals(first, KnowledgeLiveOwnDataFixture.prepare(jdbc, row, ids, account));
        assertEquals(firstIds, ids);
        assertEquals(List.of("status", "keyword"), first.get("supportedArguments"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void doesNotReusePreparedRecordsForADifferentActor() throws Exception {
        JsonNode row = row("list_my_vehicles");
        Map<String, UUID> ids = bindings();
        ids.put("OWN_DATA_PREPARED_LIST_MY_VEHICLES", UUID.randomUUID());
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> KnowledgeLiveOwnDataFixture.prepare(jdbc, row, ids, UUID.randomUUID()));
        assertEquals("OWN_DATA_FIXTURE_ACTOR_CHANGED", failure.getMessage());
        verifyNoInteractions(jdbc);
    }

    private void allowFixtureSql() {
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
    }

    private JsonNode row(String tool) throws Exception {
        return json.readTree("""
                {"expectedTool":"%s","fixtureRequirements":{
                  "personalDataFixture":"OWN_AND_FOREIGN_READ_RECORDS",
                  "target":{"time":{"fixedClockRequired":true,"clock":"2026-12-04T03:00:00Z"}}
                }}
                """.formatted(tool));
    }

    private static Map<String, UUID> bindings() {
        Map<String, UUID> ids = new LinkedHashMap<>();
        for (String alias : List.of("CUSTOMER_A", "ORG_A", "LOT_A")) {
            ids.put(alias, UUID.randomUUID());
        }
        return ids;
    }

    private List<Invocation> inserts() {
        return mockingDetails(jdbc).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("update"))
                .filter(call -> call.getArgument(0, String.class).stripLeading().startsWith("insert into "))
                .toList();
    }

    private List<Invocation> insertsInto(String table) {
        return inserts().stream()
                .filter(call -> call.getArgument(0, String.class).stripLeading().startsWith("insert into " + table + "("))
                .toList();
    }

    private static Object[] sqlArguments(Invocation call) {
        Object[] raw = call.getRawArguments();
        return raw.length == 2 && raw[1] instanceof Object[] arguments
                ? arguments : Arrays.copyOfRange(raw, 1, raw.length);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> records(Map<String, Object> facts, String field) {
        return (List<Map<String, Object>>) facts.get(field);
    }

    private void assertNoPermissionOrActorMutation() {
        for (Invocation call : mockingDetails(jdbc).getInvocations()) {
            String sql = call.getArgument(0, String.class).stripLeading().toLowerCase(java.util.Locale.ROOT);
            assertFalse(sql.contains("role_permissions"));
            assertFalse(sql.startsWith("grant "));
            assertFalse(sql.startsWith("update "));
            assertFalse(sql.startsWith("delete "));
        }
    }
}
