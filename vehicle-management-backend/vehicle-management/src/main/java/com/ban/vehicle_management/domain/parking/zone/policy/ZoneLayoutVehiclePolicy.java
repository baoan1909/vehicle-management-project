package com.ban.vehicle_management.domain.parking.zone.policy;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.parkinglayout.model.ParkingSpaceLayoutItem;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Published, explicitly typed spaces are the operational capacity of a SPACE zone. */
public class ZoneLayoutVehiclePolicy {
    public void validate(Zone zone, List<ParkingSpaceLayoutItem> items) {
        if (items.stream().anyMatch(item -> item.getVehicleTypeId() == null))
            throw new ConflictException("Mỗi ô xuất bản phải thuộc đúng một loại xe. Vui lòng gán loại xe cho các ô chưa xác định.");
        Map<UUID, Long> counts = items.stream().collect(Collectors.groupingBy(
                ParkingSpaceLayoutItem::getVehicleTypeId, Collectors.counting()));
        var configurations = zone.getVehicleTypeConfigurations();
        if (configurations == null || configurations.isEmpty())
            throw new ConflictException("Vui lòng cấu hình hạn mức từng loại xe trước khi xuất bản sơ đồ.");
        counts.forEach((typeId, count) -> {
            var configuration = configurations.get(typeId);
            if (configuration == null || configuration.getConfiguredCapacity() == null)
                throw new ConflictException("Sơ đồ có loại xe chưa được cấu hình hạn mức trong khu vực.");
            if (count > configuration.getConfiguredCapacity())
                throw new ConflictException("Số ô của loại xe " + typeId + " vượt hạn mức " + configuration.getConfiguredCapacity() + ".");
        });
        configurations.forEach((typeId, configuration) -> {
            if (Boolean.TRUE.equals(configuration.getAcceptingNew()) && counts.getOrDefault(typeId, 0L) == 0)
                throw new ConflictException("Loại xe đang phục vụ phải có ít nhất một ô trên sơ đồ: " + typeId);
        });
    }
}
