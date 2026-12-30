package com.ban.vehicle_management.domain.parking.zone.policy;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.domain.parking.zone.model.ZoneVehicleConfiguration;
import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Historical membership and committed capacity survive stopping new admissions. */
public class ZoneVehicleCapacityPolicy {
    public void initializeLegacy(Zone zone) {
        if (zone.getVehicleTypeConfigurations() != null && !zone.getVehicleTypeConfigurations().isEmpty()) return;
        Set<UUID> ids = ids(zone);
        Map<UUID, ZoneVehicleConfiguration> configurations = new LinkedHashMap<>();
        for (UUID id : ids) {
            boolean inferable = ids.size() == 1 && zone.getTrackingMode() != TrackingMode.SPACE;
            configurations.put(id, new ZoneVehicleConfiguration(inferable ? zone.getCapacity() : null,
                    inferable && zone.getUnavailableCapacity() != null ? zone.getUnavailableCapacity() : 0, true, null));
        }
        zone.setVehicleTypeConfigurations(configurations);
    }

    public void configure(Zone zone, Zone requested, Instant now) {
        Map<UUID, ZoneVehicleConfiguration> incoming = requested.getVehicleTypeConfigurations();
        initializeLegacy(zone);
        Map<UUID, ZoneVehicleConfiguration> old = zone.getVehicleTypeConfigurations();
        boolean explicit = incoming != null;
        if (incoming == null) {
            Set<UUID> selected = ids(requested);
            if (zone.getTrackingMode() == TrackingMode.CAPACITY && old.size() > 1 && requested.getCapacity() != null
                    && !requested.getCapacity().equals(zone.getCapacity()))
                throw new BadRequestException("Vui lòng nhập số lượng riêng từng loại xe thay vì thay đổi tổng sức chứa.");
            incoming = new LinkedHashMap<>();
            for (UUID id : selected) {
                ZoneVehicleConfiguration previous = old.get(id);
                if (previous != null) {
                    Integer capacity = zone.getTrackingMode() == TrackingMode.CAPACITY && old.size() == 1 && selected.size() == 1
                            && requested.getCapacity() != null ? requested.getCapacity() : previous.getConfiguredCapacity();
                    incoming.put(id, new ZoneVehicleConfiguration(capacity, previous.getUnavailableCapacity(), true, null));
                } else {
                    if (selected.size() > 1) throw new BadRequestException("Vui lòng nhập số lượng riêng cho từng loại xe.");
                    incoming.put(id, new ZoneVehicleConfiguration(zone.getTrackingMode() == TrackingMode.CAPACITY
                            ? requested.getCapacity() : null, 0, true, null));
                }
            }
        }
        Map<UUID, ZoneVehicleConfiguration> merged = new LinkedHashMap<>();
        for (var entry : old.entrySet()) {
            ZoneVehicleConfiguration previous = entry.getValue();
            ZoneVehicleConfiguration next = incoming.get(entry.getKey());
            if (next == null) next = new ZoneVehicleConfiguration(previous.getConfiguredCapacity(), previous.getUnavailableCapacity(),
                    false, previous.getStoppedAt() == null ? now : previous.getStoppedAt());
            merged.put(entry.getKey(), next);
        }
        merged.putAll(incoming);
        if (merged.isEmpty()) throw new BadRequestException("Khu vực phải cấu hình ít nhất một loại xe.");
        for (var entry : merged.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) throw new BadRequestException("Cấu hình loại xe không hợp lệ.");
            ZoneVehicleConfiguration config = entry.getValue();
            if (config.getAcceptingNew() == null) config.setAcceptingNew(true);
            if (config.getUnavailableCapacity() == null) config.setUnavailableCapacity(0);
            Integer capacity = config.getConfiguredCapacity();
            if (capacity != null && capacity < 0 || config.getUnavailableCapacity() < 0
                    || capacity != null && config.getUnavailableCapacity() > capacity)
                throw new BadRequestException("Số lượng không sử dụng được phải nằm trong hạn mức của loại xe.");
            if (explicit && Boolean.TRUE.equals(config.getAcceptingNew()) && (capacity == null || capacity <= 0))
                throw new BadRequestException("Vui lòng nhập số lượng nguyên dương cho loại xe đang nhận mới.");
            if (Boolean.TRUE.equals(config.getAcceptingNew())) config.setStoppedAt(null);
            else {
                ZoneVehicleConfiguration previous = old.get(entry.getKey());
                config.setStoppedAt(previous != null && previous.getStoppedAt() != null ? previous.getStoppedAt() : now);
            }
        }
        zone.setVehicleTypeConfigurations(merged);
        zone.setVehicleTypeIds(new LinkedHashSet<>(merged.keySet()));
        zone.setVehicleTypeId(merged.entrySet().stream().filter(e -> Boolean.TRUE.equals(e.getValue().getAcceptingNew()))
                .map(Map.Entry::getKey).findFirst().orElse(merged.keySet().iterator().next()));
        if (zone.getTrackingMode() == TrackingMode.CAPACITY && merged.values().stream().allMatch(c -> c.getConfiguredCapacity() != null)) {
            long total = merged.values().stream().mapToLong(ZoneVehicleConfiguration::getConfiguredCapacity).sum();
            if (total > Integer.MAX_VALUE) throw new BadRequestException("Tổng sức chứa vượt giới hạn cho phép.");
            zone.setCapacity((int) total);
            zone.setUnavailableCapacity(merged.values().stream().mapToInt(ZoneVehicleConfiguration::getUnavailableCapacity).sum());
        }
    }

    public boolean acceptsNew(Zone zone, UUID vehicleTypeId) {
        if (zone.getVehicleTypeConfigurations() == null) return ids(zone).contains(vehicleTypeId);
        if (zone.getTrackingMode() == TrackingMode.CAPACITY && zone.getVehicleTypeConfigurations().values().stream()
                .anyMatch(configuration -> configuration.getConfiguredCapacity() == null)) return false;
        ZoneVehicleConfiguration config = zone.getVehicleTypeConfigurations().get(vehicleTypeId);
        return config != null && Boolean.TRUE.equals(config.getAcceptingNew()) && config.getConfiguredCapacity() != null
                && config.getConfiguredCapacity() > value(config.getUnavailableCapacity());
    }

    public void requireNewAdmission(Zone zone, UUID vehicleTypeId) {
        if (!acceptsNew(zone, vehicleTypeId)) throw new ConflictException(
                "Loại xe đang ngừng nhận mới hoặc chưa được cấu hình số lượng tại khu vực này.");
    }

    public int configuredCapacity(Zone zone, UUID vehicleTypeId) {
        if (zone.getVehicleTypeConfigurations() == null) return ids(zone).size() == 1 ? value(zone.getCapacity()) : 0;
        ZoneVehicleConfiguration config = zone.getVehicleTypeConfigurations().get(vehicleTypeId);
        return config == null ? 0 : value(config.getConfiguredCapacity());
    }

    public int unavailableCapacity(Zone zone, UUID vehicleTypeId) {
        if (zone.getVehicleTypeConfigurations() == null) return ids(zone).size() == 1 ? value(zone.getUnavailableCapacity()) : 0;
        ZoneVehicleConfiguration config = zone.getVehicleTypeConfigurations().get(vehicleTypeId);
        return config == null ? 0 : value(config.getUnavailableCapacity());
    }

    private Set<UUID> ids(Zone zone) {
        Set<UUID> result = new LinkedHashSet<>();
        if (zone.getVehicleTypeIds() != null) result.addAll(zone.getVehicleTypeIds());
        if (result.isEmpty() && zone.getVehicleTypeId() != null) result.add(zone.getVehicleTypeId());
        result.remove(null);
        return result;
    }
    private int value(Integer value) { return value == null ? 0 : value; }
}
