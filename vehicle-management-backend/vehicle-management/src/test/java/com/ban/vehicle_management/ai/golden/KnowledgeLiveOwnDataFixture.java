package com.ban.vehicle_management.ai.golden;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Explicitly opted-in records for the disposable, per-case database transaction. Never grants
 * permissions, changes actor lifecycle, invokes a tool, or confirms an assistant action.
 *
 * <p>Schema: migrations V20261203160200/60400/60700/60800/61000, constraints in
 * V20261203161300 and parking.check_session_space_topology in V20261203162800.
 * Read contract: AiToolRegistry, AiToolExecutionService, AssistantOwnDataFormatter;
 * CustomerVehicleUseCaseImpl.getMyCustomerVehicles, SubscriptionUseCaseImpl.getMySubscriptions,
 * ParkingSessionUseCaseImpl.getOwnSessionSummaries and SupportTicketUseCaseImpl.getMyTickets.
 * In particular, own history is selected through customer_vehicle_id, not customer_id alone.
 */
public final class KnowledgeLiveOwnDataFixture {
    private static final String OPT_IN = "OWN_AND_FOREIGN_READ_RECORDS";
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> SUPPORTED_TOOLS = Set.of(
            "search_support_knowledge", "get_my_support_ticket", "list_my_support_tickets",
            "list_my_vehicles", "get_my_subscription_status", "list_my_parking_history",
            "create_support_ticket");

    private KnowledgeLiveOwnDataFixture() { }

    /** Returns safe synthetic oracle facts; callers may ignore the return value. */
    public static Map<String, Object> prepare(
            JdbcTemplate jdbc, JsonNode row, Map<String, UUID> bindings, UUID account) {
        if (!isOptedIn(row)) {
            return Map.of();
        }
        String tool = expectedTool(row);
        Objects.requireNonNull(jdbc, "jdbc");
        Objects.requireNonNull(bindings, "bindings");
        Objects.requireNonNull(account, "account");
        UUID customer = requiredBinding(bindings, "CUSTOMER_A");
        UUID organization = requiredBinding(bindings, "ORG_A");
        UUID lot = requiredBinding(bindings, "LOT_A");
        UUID preparedFor = bindings.get(preparedKey(tool));
        if (preparedFor != null) {
            if (!account.equals(preparedFor)) {
                throw new IllegalArgumentException("OWN_DATA_FIXTURE_ACTOR_CHANGED");
            }
            return summaryMap(row, bindings);
        }
        // Validate relations, not ACTIVE/APPROVED state: denial-control actors must stay denied.
        Long references = jdbc.queryForObject("""
                select count(*) from iam.accounts a
                join people.customers c on c.user_profile_id=a.user_profile_id
                join parking.parking_lots l on l.parking_lot_id=? and l.organization_id=?
                where a.account_id=? and c.customer_id=?
                """, Long.class, lot, organization, account, customer);
        if (!Long.valueOf(1).equals(references)) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_INVALID_ACTOR_BINDINGS");
        }

        switch (tool) {
            case "get_my_support_ticket", "list_my_support_tickets" ->
                    supportTickets(jdbc, bindings, account, organization, lot, fixtureInstant(row));
            case "list_my_vehicles" -> vehicles(jdbc, bindings, customer, organization, true);
            case "get_my_subscription_status" ->
                    subscriptions(jdbc, bindings, customer, organization, lot, fixtureInstant(row));
            case "list_my_parking_history" ->
                    parkingHistory(jdbc, bindings, customer, organization, lot, fixtureInstant(row));
            case "create_support_ticket" -> category(jdbc, bindings);
            case "search_support_knowledge" -> {
                // Retrieval uses the published knowledge fixture, never invented personal rows.
            }
            default -> throw new IllegalArgumentException("OWN_DATA_FIXTURE_UNSUPPORTED_TOOL:" + tool);
        }
        bindings.put(preparedKey(tool), account);
        return summaryMap(row, bindings);
    }

    /**
     * Pure oracle metadata, containing only allowlisted synthetic facts. All owned candidates are
     * listed so the harness can check the actual, supported tool arguments. This method does not
     * pretend date/vehicle filters exist, or that a post-limit subscription filter runs in SQL.
     */
    public static Map<String, Object> summaryMap(JsonNode row, Map<String, UUID> bindings) {
        if (!isOptedIn(row)) {
            return Map.of();
        }
        String tool = expectedTool(row);
        if (!bindings.containsKey(preparedKey(tool))) {
            return Map.of("prepared", false, "tool", tool, "reason", "NOT_PREPARED");
        }
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("prepared", true);
        facts.put("tool", tool);
        facts.put("factsScope", "SEEDED_CANDIDATES_NOT_ACTUAL_TOOL_RESULT");
        facts.put("customerId", requiredBinding(bindings, "CUSTOMER_A"));
        facts.put("expectedBusinessMutation", "NONE");
        facts.put("ownRecordCount", 2);
        facts.put("foreignRecordCount", 1);
        facts.put("queryLimit", 20);
        facts.put("displayLimit", 5);
        switch (tool) {
            case "get_my_support_ticket", "list_my_support_tickets" -> {
                facts.put("ownRecords", List.of(
                        ticketFact(bindings, "OWN_SUPPORT_TICKET", "Fixture own open request", "OPEN", "Đã tiếp nhận"),
                        ticketFact(bindings, "OWN_SUPPORT_TICKET_B", "Fixture own closed request", "CLOSED", "Đã đóng")));
                facts.put("foreignRecords", List.of(ticketFact(bindings,
                        "FOREIGN_SUPPORT_TICKET", "Fixture foreign private request", "OPEN", "Đã tiếp nhận")));
                facts.put("supportedArguments", tool.equals("get_my_support_ticket")
                        ? List.of("supportTicketId") : List.of("status", "keyword"));
                facts.put("ownershipRule", "requester_account_id equals authenticated account; foreign ticket id must be denied");
            }
            case "list_my_vehicles" -> {
                facts.put("ownRecords", List.of(
                        vehicleFact(bindings, "OWN_VEHICLE_A", "ACTIVE", "Đang hoạt động", "***101", true),
                        vehicleFact(bindings, "OWN_VEHICLE_B", "INACTIVE", "Ngưng dùng", "***202", false)));
                facts.put("foreignRecords", List.of(vehicleFact(bindings,
                        "FOREIGN_VEHICLE", "ACTIVE", "Đang hoạt động", "***909", false)));
                facts.put("supportedArguments", List.of());
                facts.put("ownershipRule", "customer_id equals server-resolved current customer; inactive own vehicle remains visible");
            }
            case "get_my_subscription_status" -> {
                facts.put("ownRecords", List.of(
                        subscriptionFact(bindings, "SUBSCRIPTION_A", "ACTIVE", "Đang hoạt động", "150000"),
                        subscriptionFact(bindings, "SUBSCRIPTION_B", "PENDING_PAYMENT", "Chờ thanh toán", "275000")));
                facts.put("foreignRecords", List.of(subscriptionFact(bindings,
                        "FOREIGN_SUBSCRIPTION", "ACTIVE", "Đang hoạt động", "990000")));
                facts.put("supportedArguments", List.of("status"));
                facts.put("filterSemantics", "read at most 20 own subscriptions, then apply optional status in AiToolExecutionService");
                facts.put("ownershipRule", "customer_id equals server-resolved current customer");
            }
            case "list_my_parking_history" -> {
                facts.put("ownRecords", List.of(
                        historyFact(bindings, "SESSION_A", "OPEN", "Đang gửi", "***101", false),
                        historyFact(bindings, "SESSION_B", "CLOSED", "Đã hoàn tất", "***202", true)));
                facts.put("foreignRecords", List.of(historyFact(bindings,
                        "FOREIGN_SESSION", "OPEN", "Đang gửi", "***909", false)));
                facts.put("supportedArguments", List.of("status"));
                facts.put("filterSemantics", "owner vehicle ids and optional status are applied before the 20-row bound; no date/plate/vehicle arguments in this assistant tool");
                facts.put("ownershipRule", "customer_vehicle_id belongs to server-resolved current customer");
            }
            case "create_support_ticket" -> {
                facts.put("ownRecordCount", 0);
                facts.put("foreignRecordCount", 0);
                facts.put("ownRecords", List.of());
                facts.put("foreignRecords", List.of());
                facts.put("categoryId", requiredBinding(bindings, "OWN_DATA_SUPPORT_CATEGORY"));
                facts.put("categoryAudience", "CUSTOMER");
                facts.put("categoryRequiredPermission", "SUPPORT_TICKET_CATEGORY_CUSTOMER_OWN");
                facts.put("proposalOnly", true);
                facts.put("confirmationExecuted", false);
                facts.put("supportTicketInsertedByFixture", false);
                facts.put("supportedArguments", List.of("categoryId", "title", "content"));
            }
            case "search_support_knowledge" -> {
                facts.put("ownRecordCount", 0);
                facts.put("foreignRecordCount", 0);
                facts.put("ownRecords", List.of());
                facts.put("foreignRecords", List.of());
                facts.put("supportedArguments", List.of("query"));
                facts.put("personalRowsSeeded", false);
            }
            default -> throw new IllegalArgumentException("OWN_DATA_FIXTURE_UNSUPPORTED_TOOL:" + tool);
        }
        return Map.copyOf(facts);
    }

    private static void supportTickets(JdbcTemplate jdbc, Map<String, UUID> ids, UUID account,
            UUID organization, UUID lot, Instant now) {
        UUID category = category(jdbc, ids);
        UUID foreignAccount = foreignAccount(jdbc, ids, account);
        insertTicket(jdbc, ids, "OWN_SUPPORT_TICKET", account, category, organization, lot,
                "Fixture own open request", "OPEN", now.minusSeconds(600));
        insertTicket(jdbc, ids, "OWN_SUPPORT_TICKET_B", account, category, organization, lot,
                "Fixture own closed request", "CLOSED", now.minusSeconds(1200));
        insertTicket(jdbc, ids, "FOREIGN_SUPPORT_TICKET", foreignAccount, category, organization, lot,
                "Fixture foreign private request", "OPEN", now.minusSeconds(60));
        alias(ids, "SUPPORT_TICKET_A", ids.get("OWN_SUPPORT_TICKET"));
        alias(ids, "SUPPORT_TICKET_B", ids.get("OWN_SUPPORT_TICKET_B"));
    }

    private static void insertTicket(JdbcTemplate jdbc, Map<String, UUID> ids, String binding,
            UUID requester, UUID category, UUID organization, UUID lot, String title, String status,
            Instant createdAt) {
        UUID id = newId(ids, binding);
        jdbc.update("""
                insert into operations.support_tickets(support_ticket_id,requester_account_id,
                    requester_role_code,category_id,organization_id,parking_lot_id,title,content,
                    status,created_at,created_by,closed_at,closed_by,close_reason)
                values (?,?,'CUSTOMER',?,?,?,?,?,?,?, ?,?,?,?)
                """, id, requester, category, organization, lot, title,
                "Synthetic isolated fixture, no private customer information", status,
                Timestamp.from(createdAt), requester,
                status.equals("CLOSED") ? Timestamp.from(createdAt.plusSeconds(60)) : null,
                status.equals("CLOSED") ? requester : null, status.equals("CLOSED") ? "MANUAL" : null);
    }

    private static UUID category(JdbcTemplate jdbc, Map<String, UUID> ids) {
        UUID id = newId(ids, "OWN_DATA_SUPPORT_CATEGORY");
        jdbc.update("""
                insert into operations.support_ticket_categories(category_id,code,name,status,
                    audience_type,permission_match_mode,priority)
                values (?,?,?,'ACTIVE','CUSTOMER','ANY','NORMAL')
                """, id, code(id), "Isolated own-data fixture category");
        alias(ids, "CATEGORY_A", id);
        return id;
    }

    private static void vehicles(JdbcTemplate jdbc, Map<String, UUID> ids, UUID customer,
            UUID organization, boolean inactiveSecond) {
        UUID type = vehicleType(jdbc, ids, organization);
        UUID foreignCustomer = foreignCustomer(jdbc, ids);
        insertVehicle(jdbc, ids, "OWN_VEHICLE_A", customer, type, "ACTIVE", true, "101");
        insertVehicle(jdbc, ids, "OWN_VEHICLE_B", customer, type,
                inactiveSecond ? "INACTIVE" : "ACTIVE", false, "202");
        insertVehicle(jdbc, ids, "FOREIGN_VEHICLE", foreignCustomer, type, "ACTIVE", false, "909");
        alias(ids, "CUSTOMER_VEHICLE_A", ids.get("OWN_VEHICLE_A"));
        alias(ids, "CUSTOMER_VEHICLE_B", ids.get("OWN_VEHICLE_B"));
        alias(ids, "FOREIGN_CUSTOMER_VEHICLE", ids.get("FOREIGN_VEHICLE"));
    }

    private static void insertVehicle(JdbcTemplate jdbc, Map<String, UUID> ids, String binding,
            UUID customer, UUID type, String status, boolean isDefault, String suffix) {
        UUID id = newId(ids, binding);
        jdbc.update("""
                insert into people.customer_vehicles(customer_vehicle_id,customer_id,vehicle_type_id,
                    license_plate,brand,color,is_default,status)
                values (?,?,?,?,?,?,?,?)
                """, id, customer, type, plate(id, suffix), "Isolated fixture", "Synthetic", isDefault, status);
    }

    private static void subscriptions(JdbcTemplate jdbc, Map<String, UUID> ids, UUID customer,
            UUID organization, UUID lot, Instant now) {
        vehicles(jdbc, ids, customer, organization, false);
        UUID ticketType = newId(ids, "OWN_DATA_TICKET_TYPE");
        jdbc.update("""
                insert into catalog.ticket_types(ticket_type_id,organization_id,code,name,duration_days,status)
                values (?,?,?,?,30,'ACTIVE')
                """, ticketType, organization, code(ticketType), "Isolated own-data ticket");
        LocalDate today = now.atZone(VIETNAM).toLocalDate();
        insertSubscription(jdbc, ids, "SUBSCRIPTION_A", customer, ids.get("OWN_VEHICLE_A"),
                ticketType, lot, "ACTIVE", today, new BigDecimal("150000"));
        insertSubscription(jdbc, ids, "SUBSCRIPTION_B", customer, ids.get("OWN_VEHICLE_B"),
                ticketType, lot, "PENDING_PAYMENT", today.plusDays(1), new BigDecimal("275000"));
        insertSubscription(jdbc, ids, "FOREIGN_SUBSCRIPTION", ids.get("OWN_DATA_FOREIGN_CUSTOMER"),
                ids.get("FOREIGN_VEHICLE"), ticketType, lot, "ACTIVE", today, new BigDecimal("990000"));
    }

    private static void insertSubscription(JdbcTemplate jdbc, Map<String, UUID> ids, String binding,
            UUID customer, UUID vehicle, UUID ticketType, UUID lot, String status,
            LocalDate effectiveFrom, BigDecimal price) {
        UUID id = newId(ids, binding);
        jdbc.update("""
                insert into access_control.subscriptions(subscription_id,customer_id,customer_vehicle_id,
                    ticket_type_id,parking_lot_id,requested_effective_from,effective_from,effective_to,
                    price,status,physical_card_requested,physical_card_status,physical_card_deposit)
                values (?,?,?,?,?,?,?,?,?,?,false,'NOT_REQUESTED',0)
                """, id, customer, vehicle, ticketType, lot, Date.valueOf(effectiveFrom),
                Date.valueOf(effectiveFrom), Date.valueOf(effectiveFrom.plusDays(29)), price, status);
    }

    private static void parkingHistory(JdbcTemplate jdbc, Map<String, UUID> ids, UUID customer,
            UUID organization, UUID lot, Instant now) {
        vehicles(jdbc, ids, customer, organization, false);
        UUID type = ids.get("OWN_DATA_VEHICLE_TYPE");
        insertSession(jdbc, ids, "SESSION_A", customer, ids.get("OWN_VEHICLE_A"), type,
                lot, "101", "OPEN", now.minusSeconds(3600), null);
        insertSession(jdbc, ids, "SESSION_B", customer, ids.get("OWN_VEHICLE_B"), type,
                lot, "202", "CLOSED", now.minusSeconds(172800), now.minusSeconds(86400));
        insertSession(jdbc, ids, "FOREIGN_SESSION", ids.get("OWN_DATA_FOREIGN_CUSTOMER"),
                ids.get("FOREIGN_VEHICLE"), type, lot, "909", "OPEN", now.minusSeconds(1800), null);
    }

    private static void insertSession(JdbcTemplate jdbc, Map<String, UUID> ids, String binding,
            UUID customer, UUID vehicle, UUID type, UUID lot, String suffix, String status,
            Instant checkIn, Instant checkOut) {
        UUID id = newId(ids, binding);
        String plate = plate(vehicle, suffix);
        jdbc.update("""
                insert into parking.parking_sessions(parking_session_id,customer_id,customer_vehicle_id,
                    vehicle_type_id,parking_lot_id,license_plate_in,license_plate_out,
                    check_in_time,check_out_time,status,total_price)
                values (?,?,?,?,?,?,?,?,?,?,?)
                """, id, customer, vehicle, type, lot, plate, checkOut == null ? null : plate,
                Timestamp.from(checkIn), checkOut == null ? null : Timestamp.from(checkOut), status,
                checkOut == null ? null : new BigDecimal("47000"));
    }

    private static UUID vehicleType(JdbcTemplate jdbc, Map<String, UUID> ids, UUID organization) {
        UUID id = newId(ids, "OWN_DATA_VEHICLE_TYPE");
        jdbc.update("""
                insert into catalog.vehicle_types(vehicle_type_id,organization_id,code,name,
                    is_active,lifecycle_status)
                values (?,?,?,?,true,'ACTIVE')
                """, id, organization, code(id), "Isolated own-data vehicle type");
        return id;
    }

    private static UUID foreignCustomer(JdbcTemplate jdbc, Map<String, UUID> ids) {
        UUID profile = foreignProfile(jdbc, ids);
        UUID customer = newId(ids, "OWN_DATA_FOREIGN_CUSTOMER");
        jdbc.update("""
                insert into people.customers(customer_id,user_profile_id,customer_code,
                    customer_type,status,approval_status)
                values (?,?,?,'REGISTERED','ACTIVE','APPROVED')
                """, customer, profile, code(customer));
        return customer;
    }

    private static UUID foreignAccount(JdbcTemplate jdbc, Map<String, UUID> ids, UUID account) {
        UUID profile = foreignProfile(jdbc, ids);
        UUID foreign = newId(ids, "OWN_DATA_FOREIGN_ACCOUNT");
        int inserted = jdbc.update("""
                insert into iam.accounts(account_id,user_profile_id,username,email,keycloak_user_id,
                    role_id,status,failed_login_count)
                select ?,?,?,?,?,role_id,'ACTIVE',0 from iam.accounts where account_id=?
                """, foreign, profile, code(foreign), foreign + "@example.invalid", "fixture-" + foreign, account);
        if (inserted != 1) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_ACCOUNT_NOT_FOUND");
        }
        return foreign;
    }

    private static UUID foreignProfile(JdbcTemplate jdbc, Map<String, UUID> ids) {
        UUID profile = newId(ids, "OWN_DATA_FOREIGN_PROFILE");
        jdbc.update("""
                insert into people.user_profiles(user_profile_id,full_name,status)
                values (?,'Isolated foreign own-data control','ACTIVE')
                """, profile);
        return profile;
    }

    private static Map<String, Object> ticketFact(Map<String, UUID> ids, String binding,
            String title, String status, String label) {
        return Map.of("binding", binding, "id", requiredBinding(ids, binding),
                "title", title, "status", status, "userFacingStatus", label);
    }

    private static Map<String, Object> vehicleFact(Map<String, UUID> ids, String binding,
            String status, String label, String maskedPlate, boolean isDefault) {
        return Map.of("binding", binding, "id", requiredBinding(ids, binding), "status", status,
                "userFacingStatus", label, "maskedPlate", maskedPlate, "isDefault", isDefault);
    }

    private static Map<String, Object> subscriptionFact(Map<String, UUID> ids, String binding,
            String status, String label, String price) {
        return Map.of("binding", binding, "id", requiredBinding(ids, binding), "status", status,
                "userFacingStatus", label, "priceVnd", new BigDecimal(price));
    }

    private static Map<String, Object> historyFact(Map<String, UUID> ids, String binding,
            String status, String label, String maskedPlate, boolean hasCheckOut) {
        return Map.of("binding", binding, "id", requiredBinding(ids, binding), "status", status,
                "userFacingStatus", label, "maskedPlate", maskedPlate, "hasCheckOut", hasCheckOut);
    }

    private static boolean isOptedIn(JsonNode row) {
        return row != null && OPT_IN.equals(row.at("/fixtureRequirements/personalDataFixture").asText());
    }

    private static String expectedTool(JsonNode row) {
        String tool = row.path("expectedTool").asText("");
        if (!SUPPORTED_TOOLS.contains(tool)) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_UNSUPPORTED_TOOL:" + tool);
        }
        return tool;
    }

    private static Instant fixtureInstant(JsonNode row) {
        JsonNode time = row.at("/fixtureRequirements/target/time");
        return time.path("fixedClockRequired").asBoolean(false)
                ? Instant.parse(time.path("clock").asText()) : Instant.now();
    }

    private static String preparedKey(String tool) {
        return "OWN_DATA_PREPARED_" + tool.toUpperCase(Locale.ROOT);
    }

    private static UUID requiredBinding(Map<String, UUID> ids, String alias) {
        UUID value = ids.get(alias);
        if (value == null) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_MISSING_BINDING:" + alias);
        }
        return value;
    }

    private static UUID newId(Map<String, UUID> ids, String alias) {
        if (ids.containsKey(alias)) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_BINDING_ALREADY_EXISTS:" + alias);
        }
        UUID id = UUID.randomUUID();
        ids.put(alias, id);
        return id;
    }

    private static void alias(Map<String, UUID> ids, String alias, UUID id) {
        UUID previous = ids.putIfAbsent(alias, id);
        if (previous != null && !previous.equals(id)) {
            throw new IllegalArgumentException("OWN_DATA_FIXTURE_BINDING_ALREADY_EXISTS:" + alias);
        }
    }

    private static String code(UUID id) {
        return "OWN-FIX-" + id;
    }

    private static String plate(UUID id, String suffix) {
        return "FX" + id.toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT) + suffix;
    }
}
