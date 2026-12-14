package com.ban.vehicle_management.shared.enumeration.catalog;
import java.util.Set;
public enum CatalogRevisionKind {
    PRICE_PLAN("price_plans", "PRICE_PLAN", Set.of("code", "name", "description", "effectiveFrom", "effectiveTo")),
    PRICE_RULE("price_rules", "PRICE_RULE", Set.of("ruleName", "timeFrom", "timeTo", "basePrice", "unit", "lostCardFee", "priority")),
    TICKET_TYPE("ticket_types", "TICKET_TYPE", Set.of("code", "name", "description")),
    VEHICLE_TYPE("vehicle_types", "VEHICLE_TYPE", Set.of("code", "name", "description")),
    VOUCHER("vouchers", "VOUCHER", Set.of("code", "name", "description", "discountType", "discountValue", "maxDiscountAmount", "minimumSubscriptionAmount", "maxRedemptions", "maxRedemptionsPerCustomer", "validFrom", "validTo", "showOnDashboard", "showOnSubscriptionPage", "bannerTitle", "bannerDescription", "bannerPriority")),
    CARD_TYPE("card_types", "CARD_TYPE", Set.of("code", "name", "description", "isReturnRequired"));
    private final String targetTable;
    private final String permissionPrefix;
    private final Set<String> editableFields;
    CatalogRevisionKind(String targetTable, String permissionPrefix, Set<String> editableFields) {
        this.targetTable = targetTable; this.permissionPrefix = permissionPrefix; this.editableFields = editableFields;
    }
    public String targetTable() { return targetTable; }
    public String readPermission() { return permissionPrefix + "_READ_ALL"; }
    public String createPermission() { return permissionPrefix + "_CREATE_ALL"; }
    public String updatePermission() { return permissionPrefix + "_UPDATE_ALL"; }
    public Set<String> editableFields() { return editableFields; }
}
