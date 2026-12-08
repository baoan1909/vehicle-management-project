package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.system.dataexport.port.out.DataExportProjectionPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.in.PriceRulePortIn;
import com.ban.vehicle_management.application.people.customervehicle.port.in.CustomerVehiclePortIn;
import com.ban.vehicle_management.application.catalog.availability.port.in.ParkingLotCatalogAvailabilityPortIn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportSelection;
import com.ban.vehicle_management.application.operations.supportticket.port.in.SupportTicketPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.port.in.SupportTicketEscalationPortIn;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.application.ai.port.in.AiModelAdminPortIn;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Enrich only foreign keys from an already authorized list; no client field/table identifiers are accepted. */
@Component
public class DataExportProjectionAdapter implements DataExportProjectionPortOut {
    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentAccountPortIn currentAccount;
    private final PriceRulePortIn priceRules;
    private final CustomerVehiclePortIn customerVehicles;
    private final PermissionMatrixExportAdapter matrix;
    private final ParkingLotCatalogAvailabilityPortIn availability;
    private final SupportTicketPortIn supportTickets;
    private final SupportTicketEscalationPortIn escalations;
    private final AiModelAdminPortIn aiModels;
    public DataExportProjectionAdapter(NamedParameterJdbcTemplate jdbc, CurrentAccountPortIn currentAccount,
                                       PriceRulePortIn priceRules, CustomerVehiclePortIn customerVehicles, PermissionMatrixExportAdapter matrix,
                                       ParkingLotCatalogAvailabilityPortIn availability, SupportTicketPortIn supportTickets,
                                       SupportTicketEscalationPortIn escalations, AiModelAdminPortIn aiModels) {
        this.jdbc = jdbc; this.currentAccount = currentAccount; this.priceRules = priceRules; this.customerVehicles = customerVehicles;
        this.matrix = matrix;
        this.availability = availability;
        this.supportTickets = supportTickets; this.escalations = escalations;
        this.aiModels = aiModels;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> enrich(String datasetId, List<Map<String, Object>> scopedRows, List<ExportSelection.Filter> context) {
        if ("role-permissions".equals(datasetId)) return matrix.rows(scopedRows);
        if (scopedRows.isEmpty()) return List.of();
        List<Map<String, Object>> rows = scopedRows.stream().map(row -> (Map<String, Object>) new LinkedHashMap<>(row)).toList();
        if ("review-support-tickets".equals(datasetId)) {
            Set<UUID> pending = escalations.getAll(ApprovalRequestStatus.PENDING).stream()
                    .map(item -> item.supportTicketId()).collect(java.util.stream.Collectors.toSet());
            rows = rows.stream().filter(row -> pending.contains(uuid(row.get("supportTicketId")))).toList();
        }
        lookup(rows, "parkingLotId", "parkingLotName", "select parking_lot_id id, name from parking.parking_lots where parking_lot_id in (:ids)");
        if (Set.of("cards").contains(datasetId)) {
            lookup(rows, "cardTypeId", "cardTypeName", "select card_type_id id, concat(code, ' • ', name) name from catalog.card_types where card_type_id in (:ids)");
            rows.forEach(row -> {
                row.put("lostCardStatus", "LOST".equals(row.get("status")) ? "OPEN" : "NONE");
                String subscription = string(row.get("subscriptionStatus"));
                row.put("subscriptionState", subscription.isEmpty() ? "none" :
                        Set.of("PENDING", "PENDING_PAYMENT", "PENDING_SPACE", "RESERVED").contains(subscription) ? "pending" :
                        Set.of("EXPIRED", "CANCELLED", "REJECTED").contains(subscription) ? "expired" : "active");
            });
        }
        if (Set.of("price-rules", "subscriptions", "customer-vehicles").contains(datasetId)) {
            lookup(rows, "vehicleTypeId", "vehicleTypeName", "select vehicle_type_id id, name from catalog.vehicle_types where vehicle_type_id in (:ids)");
            lookup(rows, "ticketTypeId", "ticketTypeName", "select ticket_type_id id, name from catalog.ticket_types where ticket_type_id in (:ids)");
            lookup(rows, "pricePlanId", "pricePlanName", "select price_plan_id id, name from catalog.price_plans where price_plan_id in (:ids)");
            if ("price-rules".equals(datasetId)) {
                lookup(rows, "pricePlanId", "pricePlanCode", "select price_plan_id id, code name from catalog.price_plans where price_plan_id in (:ids)");
                lookup(rows, "pricePlanId", "planIsActive", "select price_plan_id id, is_active::text name from catalog.price_plans where price_plan_id in (:ids)");
                lookup(rows, "pricePlanId", "planEffectiveFrom", "select price_plan_id id, effective_from::text name from catalog.price_plans where price_plan_id in (:ids)");
                lookup(rows, "pricePlanId", "planEffectiveTo", "select price_plan_id id, effective_to::text name from catalog.price_plans where price_plan_id in (:ids)");
            }
        }
        if ("subscriptions".equals(datasetId)) {
            lookup(rows, "customerId", "customerName", "select c.customer_id id, p.full_name name from people.customers c join people.user_profiles p on p.user_profile_id=c.user_profile_id where c.customer_id in (:ids)");
            lookup(rows, "customerVehicleId", "licensePlate", "select customer_vehicle_id id, license_plate name from people.customer_vehicles where customer_vehicle_id in (:ids)");
        }
        if ("devices".equals(datasetId)) lookup(rows, "laneId", "laneName", "select lane_id id, name from parking.lanes where lane_id in (:ids)");
        if (Set.of("shift-assignments", "own-shift-assignments", "roster-rules", "parking-assignments").contains(datasetId)) {
            lookup(rows, "employeeId", "employeeName", "select e.employee_id id, p.full_name name from people.employees e join people.user_profiles p on p.user_profile_id=e.user_profile_id where e.employee_id in (:ids)");
            lookup(rows, "shiftId", "shiftCode", "select shift_id id, shift_code name from operations.shifts where shift_id in (:ids)");
            lookup(rows, "gateId", "gateName", "select gate_id id, name from parking.gates where gate_id in (:ids)");
        }
        if ("wallets".equals(datasetId)) {
            lookup(rows, "customerId", "ownerName", "select c.customer_id id, p.full_name name from people.customers c join people.user_profiles p on p.user_profile_id=c.user_profile_id where c.customer_id in (:ids)");
            lookup(rows, "organizationId", "ownerName", "select organization_id id, name from iam.organizations where organization_id in (:ids)");
        }
        if ("parking-zones".equals(datasetId)) lookup(rows, "parkingLevelId", "parkingLevelName", "select parking_level_id id, name from parking.parking_levels where parking_level_id in (:ids)");
        if ("parking-gates".equals(datasetId)) {
            lookup(rows, "zoneId", "zoneName", "select zone_id id, name from parking.zones where zone_id in (:ids)");
            lookup(rows, "zoneId", "parkingLotId", "select zone_id id, parking_lot_id::text name from parking.zones where zone_id in (:ids)");
        }
        if ("parking-lanes".equals(datasetId)) {
            lookup(rows, "gateId", "gateName", "select gate_id id, name from parking.gates where gate_id in (:ids)");
            lookup(rows, "gateId", "parkingLotId", "select g.gate_id id, z.parking_lot_id::text name from parking.gates g join parking.zones z on z.zone_id=g.zone_id where g.gate_id in (:ids)");
        }
        if ("knowledge-documents".equals(datasetId)) {
            lookup(rows, "sourceId", "sourceName", "select source_id id, title name from ai.knowledge_sources where source_id in (:ids)");
            lookup(rows, "documentId", "workflowState", "select distinct on (document_id) document_id id, concat(current_stage, ' • ', status, ' • ', progress_percent, '%') name from ai.knowledge_ingestion_jobs where document_id in (:ids) order by document_id, created_at desc, ingestion_job_id desc");
        }
        if ("knowledge-jobs".equals(datasetId)) lookup(rows, "documentId", "documentName", "select document_id id, title name from ai.knowledge_documents where document_id in (:ids)");
        if ("user-guides".equals(datasetId)) lookup(rows, "guideId", "guideTitle", "select g.guide_id id, v.title name from notification.user_guides g left join notification.user_guide_versions v on v.guide_id=g.guide_id and v.version_number=g.current_version where g.guide_id in (:ids)");
        if ("support-categories".equals(datasetId)) supportCategoryCounts(rows);
        if ("ai-models".equals(datasetId)) aiModelMetadata(rows);
        if ("platform-fees".equals(datasetId)) effectiveFeeVersions(rows);
        if (Set.of("ticket-types", "vehicle-types").contains(datasetId)) {
            UUID lotId = context.stream().filter(filter -> filter.fields().equals(List.of("parkingLotId"))
                    && "eq".equals(filter.operator()) && filter.values().size() == 1)
                    .map(filter -> uuid(filter.values().getFirst())).filter(java.util.Objects::nonNull).findFirst().orElse(null);
            catalogAvailability(datasetId, rows, lotId);
            catalogCounts(datasetId, rows, lotId);
        }
        rows.forEach(row -> compositeColumns(datasetId, row));
        if ("partner-allocations".equals(datasetId)) return allocationGroups(rows);
        return rows;
    }

    private void supportCategoryCounts(List<Map<String, Object>> rows) {
        Map<String, Long> counts = new HashMap<>();
        if (currentAccount.hasPermission("SUPPORT_TICKET_READ_ALL")) {
            supportTickets.getTickets(null, null, null, null, null, null, null, null, null, null).stream()
                    .filter(ticket -> ticket.getStatus() != null && !Set.of("RESOLVED", "CLOSED", "CANCELLED").contains(ticket.getStatus().name()))
                    .filter(ticket -> ticket.getCategoryId() != null)
                    .forEach(ticket -> counts.merge(ticket.getCategoryId().toString(), 1L, Long::sum));
        }
        rows.forEach(row -> row.put("openTicketCount", counts.getOrDefault(string(row.get("categoryId")), 0L)));
    }

    private void aiModelMetadata(List<Map<String, Object>> rows) {
        Map<String, String> actions = new HashMap<>();
        aiModels.listCatalog().forEach(model -> actions.put(model.provider() + ":" + model.modelId(),
                model.supportedActions() == null || model.supportedActions().isEmpty() ? "Chưa có thao tác" : String.join(", ", model.supportedActions())));
        Map<UUID, Long> warnings = aiModels.listWarnings().stream().filter(item -> item.getConfigurationId() != null)
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getConfigurationId(), java.util.stream.Collectors.counting()));
        rows.forEach(row -> {
            row.put("capabilities", (Boolean.TRUE.equals(row.get("requiresFunctionCalling")) ? "Gọi hàm" : "Văn bản")
                    + " / " + (Boolean.TRUE.equals(row.get("requiresStructuredOutput")) ? "Có cấu trúc" : "Văn bản tự do")
                    + " / " + (Boolean.TRUE.equals(row.get("freeTierApproved")) ? "Cho phép gói miễn phí" : "Chỉ dùng gói trả phí"));
            row.put("catalogActions", actions.getOrDefault(row.get("provider") + ":" + row.get("modelId"), "Chưa có trong danh mục"));
            long count = warnings.getOrDefault(uuid(row.get("configurationId")), 0L);
            row.put("warningsLabel", count == 0 ? "Bình thường" : count + " cảnh báo");
        });
    }

    private void catalogAvailability(String dataset, List<Map<String, Object>> rows, UUID lotId) {
        if (lotId == null) return;
        var state = availability.getAvailability(lotId); // Reuses the existing parking-lot read/scope guard.
        Set<UUID> excluded = "ticket-types".equals(dataset) ? state.excludedTicketTypeIds() : state.excludedVehicleTypeIds();
        rows.forEach(row -> {
            row.put("parkingLotId", lotId.toString());
            String field = "ticket-types".equals(dataset) ? "status" : "lifecycleStatus";
            UUID id = uuid(row.get("ticket-types".equals(dataset) ? "ticketTypeId" : "vehicleTypeId"));
            if (!"DRAFT".equals(row.get(field)) && excluded != null && excluded.contains(id)) row.put(field, "INACTIVE");
        });
    }

    private void catalogCounts(String dataset, List<Map<String, Object>> rows, UUID lotId) {
        Map<String, Long> rules = new HashMap<>();
        if (currentAccount.hasPermission("PRICE_RULE_READ_ALL")) {
            priceRules.getPriceRules(null, null, null, null, null, null).forEach(rule -> {
                if (lotId != null && !lotId.equals(rule.getParkingLotId())) return;
                UUID id = "ticket-types".equals(dataset) ? rule.getTicketTypeId() : rule.getVehicleTypeId();
                if (id != null) rules.merge(id.toString(), 1L, Long::sum);
            });
        }
        Map<String, Long> vehicles = new HashMap<>();
        if ("vehicle-types".equals(dataset) && currentAccount.hasPermission("CUSTOMER_VEHICLE_READ_ALL")) {
            customerVehicles.getAllCustomerVehicle(null, null, null, null, null).forEach(vehicle -> {
                if (vehicle.getVehicleTypeId() != null) vehicles.merge(vehicle.getVehicleTypeId().toString(), 1L, Long::sum);
            });
        }
        rows.forEach(row -> {
            String id = string(row.get("ticket-types".equals(dataset) ? "ticketTypeId" : "vehicleTypeId"));
            row.put("priceRuleCount", rules.getOrDefault(id, 0L));
            row.put("hasPrice", rules.getOrDefault(id, 0L) > 0);
            row.put("linkedCount", vehicles.getOrDefault(id, 0L));
        });
    }

    private void compositeColumns(String dataset, Map<String, Object> row) {
        switch (dataset) {
            case "devices" -> {
                row.put("deviceLabel", join(row.get("deviceCode"), row.get("name")));
                row.put("locationLabel", join(row.get("parkingLotName"), row.get("laneName")));
                row.put("connectionLabel", row.getOrDefault("ipAddress", ""));
            }
            case "parking-sessions" -> {
                row.put("sessionCode", row.get("parkingSessionId"));
                row.put("plateLabel", join(row.get("licensePlateIn"), row.get("licensePlateOut")));
                row.put("vehicleLabel", join(row.get("customerType"), row.get("vehicleTypeName")));
                row.put("locationLabel", join(row.get("parkingLotName"), row.get("zoneName"), row.get("parkingSpaceCode")));
                boolean missing = !(row.get("events") instanceof List<?> events) || events.isEmpty() || events.stream().anyMatch(event ->
                        event instanceof Map<?, ?> item && (string(item.get("licensePlateImagePath")).isEmpty()
                                || string(item.get("vehicleImagePath")).isEmpty() || string(item.get("personImagePath")).isEmpty()));
                row.put("hasMissingEvidence", missing);
                row.put("evidenceLabel", missing ? "Thiếu bằng chứng" : "Đủ bằng chứng");
            }
            case "price-rules" -> {
                row.put("timeWindow", join(row.get("timeFrom"), row.get("timeTo")));
                row.put("priceWithUnit", join(row.get("basePrice"), row.get("unit")));
                row.put("pricingStatus", pricingStatus("DRAFT".equals(row.get("lifecycleStatus")),
                        Boolean.TRUE.equals(row.get("isActive")) && "true".equals(row.get("planIsActive")),
                        string(row.get("planEffectiveFrom")), string(row.get("planEffectiveTo"))));
            }
            case "price-plans" -> {
                row.put("pricingStatus", pricingStatus("DRAFT".equals(row.get("lifecycleStatus")),
                        Boolean.TRUE.equals(row.get("isActive")), string(row.get("effectiveFrom")), string(row.get("effectiveTo"))));
            }
            case "wallets" -> {
                row.put("walletKind", "ORGANIZATION".equals(row.get("ownerType")) ? "PARTNER" : "CUSTOMER");
                row.put("walletState", "ACTIVE".equals(row.get("status")) ? "active" : "locked");
                String id = string(row.get("walletId")).replace("-", "");
                row.put("walletCode", "WAL-" + ("PARTNER".equals(row.get("walletKind")) ? "PAR-" : "CUS-") + id.substring(0, Math.min(4, id.length())).toUpperCase(java.util.Locale.ROOT));
            }
            case "vouchers" -> {
                row.put("voucherLabel", join(row.get("code"), row.get("name")));
                row.put("discountLabel", join(row.get("discountValue"), row.get("discountType")));
                row.put("conditionsLabel", join(row.get("minimumSubscriptionAmount"), row.get("maxDiscountAmount"), row.get("maxRedemptions")));
                row.put("effectiveLabel", join(row.get("validFrom"), row.get("validTo")));
            }
            case "accounts" -> {
                row.put("accountLabel", join(nested(row, "account", "username"), nested(row, "account", "email")));
                row.put("accountLifecycle", join(nested(row, "account", "accountStatus"), nested(row, "lifecycle", "operationalAccessState")));
                int roleCount = nested(row, "role", "permissionCodes") instanceof Collection<?> codes ? codes.size() : 0;
                row.put("permissionCounts", roleCount + " / " + string(nested(row, "lifecycle", "effectivePermissionCount")));
            }
            case "invoices" -> row.put("customerLabel", join(row.get("customerName"), row.get("licensePlate")));
            case "subscriptions" -> row.put("effectiveLabel", join(row.get("effectiveFrom"), row.get("effectiveTo")));
            case "knowledge-indexes" -> {
                row.put("usingModel", join(row.get("provider"), row.get("modelId")));
                row.put("preparedContent", string(row.get("embeddedChunkCount")) + " / " + string(row.get("expectedChunkCount")));
            }
            case "announcements" -> {
                row.put("createdOrPublishedAt", row.get("publishedAt") == null ? row.get("createdAt") : row.get("publishedAt"));
                int count = row.get("roleCodes") instanceof List<?> roles ? roles.size() : 0;
                row.put("expectedRecipients", "ALL_ACTIVE_ACCOUNTS".equals(row.get("audienceType"))
                        ? "Tính theo toàn bộ tài khoản đang hoạt động lúc gửi" : count == 0 ? "Chưa chọn vai trò nhận"
                        : count + " vai trò được chọn, chỉ gửi tới tài khoản đang hoạt động");
            }
            default -> { }
        }
    }

    private List<Map<String, Object>> allocationGroups(List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        for (var row : rows) {
            String timestamp = string(row.get("createdAt"));
            if (timestamp.isEmpty()) continue;
            String day = DateTimeUtils.toVietnamLocalDate(DateTimeUtils.parseIsoInstant(timestamp)).toString();
            String key = day + ":" + string(row.get("parkingLotId"));
            var group = groups.computeIfAbsent(key, ignored -> {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("groupKey", key); result.put("createdAt", day);
                result.put("parkingLotId", row.get("parkingLotId")); result.put("parkingLotName", row.get("parkingLotName"));
                result.put("txCount", 0); result.put("settled", true); return result;
            });
            group.put("txCount", (Integer) group.get("txCount") + 1);
            group.put("settled", Boolean.TRUE.equals(group.get("settled")) && row.get("settledAt") != null);
            for (String amount : List.of("grossAmount", "platformFeeAmount", "voucherCommissionAmount", "partnerPayableAmount")) {
                BigDecimal old = (BigDecimal) group.getOrDefault(amount, BigDecimal.ZERO);
                Object value = row.get(amount);
                group.put(amount, old.add(value == null ? BigDecimal.ZERO : new BigDecimal(value.toString())));
            }
        }
        return groups.values().stream().sorted(java.util.Comparator.comparing((Map<String, Object> row) -> string(row.get("groupKey"))).reversed()).toList();
    }

    private static Object nested(Map<String, Object> row, String object, String key) {
        return row.get(object) instanceof Map<?, ?> map ? map.get(key) : null;
    }
    private static String pricingStatus(boolean draft, boolean active, String from, String to) {
        String today = DateTimeUtils.toVietnamLocalDate(java.time.Instant.now()).toString();
        return draft ? "DRAFT" : !active ? "INACTIVE" : !from.isEmpty() && from.compareTo(today) > 0 ? "UPCOMING"
                : !to.isEmpty() && to.compareTo(today) < 0 ? "EXPIRED" : "ACTIVE";
    }
    private static String string(Object value) { return value == null ? "" : value.toString(); }
    private static String join(Object... values) {
        return java.util.Arrays.stream(values).map(DataExportProjectionAdapter::string).filter(value -> !value.isBlank())
                .distinct().collect(java.util.stream.Collectors.joining(" • "));
    }

    private void lookup(List<Map<String, Object>> rows, String foreignKey, String displayKey, String sql) {
        List<UUID> ids = rows.stream().map(row -> uuid(row.get(foreignKey))).filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return;
        Map<UUID, Object> names = new HashMap<>();
        for (int offset = 0; offset < ids.size(); offset += 500) {
            jdbc.query(sql, Map.of("ids", ids.subList(offset, Math.min(offset + 500, ids.size()))), result -> {
                names.put(result.getObject("id", UUID.class), result.getString("name"));
            });
        }
        rows.forEach(row -> {
            if (row.get(displayKey) == null || row.get(displayKey).toString().isBlank()) {
                Object name = names.get(uuid(row.get(foreignKey)));
                if (name != null) row.put(displayKey, name);
            }
        });
    }

    private void effectiveFeeVersions(List<Map<String, Object>> rows) {
        List<UUID> ids = rows.stream().map(row -> uuid(row.get("platformFeeTypeId"))).filter(java.util.Objects::nonNull).toList();
        if (ids.isEmpty()) return;
        Map<UUID, Map<String, Object>> versions = new HashMap<>();
        for (int offset = 0; offset < ids.size(); offset += 500) {
            jdbc.query("select distinct on (platform_fee_type_id) platform_fee_type_id, fee_rate, effective_from "
                            + "from billing.platform_fee_rule_versions where platform_fee_type_id in (:ids) and status='ACTIVE' "
                            + "and effective_from <= current_timestamp and (effective_to is null or effective_to > current_timestamp) "
                            + "order by platform_fee_type_id, effective_from desc, version desc",
                    Map.of("ids", ids.subList(offset, Math.min(offset + 500, ids.size()))), result -> {
                        Map<String, Object> version = new LinkedHashMap<>();
                        version.put("feeRate", result.getBigDecimal("fee_rate"));
                        version.put("effectiveFrom", DateTimeUtils.formatInstant(result.getTimestamp("effective_from").toInstant()));
                        versions.put(result.getObject("platform_fee_type_id", UUID.class), version);
                    });
        }
        rows.forEach(row -> row.put("effectiveVersion", versions.get(uuid(row.get("platformFeeTypeId")))));
    }

    private UUID uuid(Object value) {
        if (value == null) return null;
        try { return UUID.fromString(value.toString()); } catch (IllegalArgumentException ignored) { return null; }
    }
}
