package com.ban.vehicle_management.application.parking.parkinglot.model.result;

public record ParkingLotActivationReadiness(
        boolean catalogAndPricingReady,
        boolean activeZoneReady,
        boolean activeGateReady,
        boolean activeInLaneReady,
        boolean activeOutLaneReady,
        boolean publishedSpaceLayoutsReady,
        boolean vehicleTypesReady,
        boolean ticketTypesReady
) {
    public ParkingLotActivationReadiness(boolean catalogAndPricingReady, boolean activeZoneReady,
            boolean activeGateReady, boolean activeInLaneReady, boolean activeOutLaneReady,
            boolean publishedSpaceLayoutsReady) {
        this(catalogAndPricingReady, activeZoneReady, activeGateReady, activeInLaneReady,
                activeOutLaneReady, publishedSpaceLayoutsReady, catalogAndPricingReady, catalogAndPricingReady);
    }
    public java.util.List<String> missingItems() {
        java.util.List<String> missing = new java.util.ArrayList<>();
        if (!vehicleTypesReady) missing.add("Công bố và bật ít nhất một loại phương tiện phục vụ tại bãi");
        if (!ticketTypesReady) missing.add("Công bố và bật ít nhất một loại vé phục vụ tại bãi");
        if (!catalogAndPricingReady) missing.add("Bật dịch vụ tại bãi và xuất bản đầy đủ giá đang hiệu lực cho từng loại xe, loại vé và khung giờ phục vụ");
        if (!activeZoneReady) missing.add("Ít nhất một khu vực đang hoạt động");
        if (!activeGateReady) missing.add("Ít nhất một cổng đang hoạt động");
        if (!activeInLaneReady) missing.add("Ít nhất một làn vào đang hoạt động");
        if (!activeOutLaneReady) missing.add("Ít nhất một làn ra đang hoạt động");
        if (!publishedSpaceLayoutsReady) missing.add("Xuất bản sơ đồ cho mọi khu vực quản lý theo từng ô");
        return java.util.List.copyOf(missing);
    }
    public boolean ready() {
        return catalogAndPricingReady
                && vehicleTypesReady
                && ticketTypesReady
                && activeZoneReady
                && activeGateReady
                && activeInLaneReady
                && activeOutLaneReady
                && publishedSpaceLayoutsReady;
    }
}
