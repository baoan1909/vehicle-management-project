package com.ban.vehicle_management.application.parking.availability;

import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ParkingVehicleAdmissionService implements ParkingVehicleAdmissionPortIn {
    private final ParkingAvailabilityQuery availability;
    private final ParkingLotCatalogAvailabilityPortOut catalog;

    public ParkingVehicleAdmissionService(ParkingAvailabilityQuery availability, ParkingLotCatalogAvailabilityPortOut catalog) {
        this.availability = availability;
        this.catalog = catalog;
    }

    @Override
    public boolean acceptsNew(Zone zone, UUID vehicleTypeId) {
        return zone.getStatus() == com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE
                && catalog.isVehicleTypeEnabled(zone.getParkingLotId(), vehicleTypeId) && availability.acceptsNew(zone, vehicleTypeId);
    }

    @Override
    public void requireNew(Zone zone, UUID vehicleTypeId) {
        if (zone.getStatus() != com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE)
            throw new ConflictException("Khu vực hiện không nhận xe mới.");
        if (!catalog.isVehicleTypeEnabled(zone.getParkingLotId(), vehicleTypeId))
            throw new ConflictException("Loại xe này đang ngừng nhận mới tại bãi.");
        availability.requireNewAdmission(zone, vehicleTypeId);
    }

    @Override
    public boolean stopped(Zone zone, UUID vehicleTypeId) {
        if (!catalog.isVehicleTypeEnabled(zone.getParkingLotId(), vehicleTypeId)) return true;
        var configurations = zone.getVehicleTypeConfigurations();
        return configurations != null && (configurations.get(vehicleTypeId) == null
                || !Boolean.TRUE.equals(configurations.get(vehicleTypeId).getAcceptingNew()));
    }

    @Override
    public void requireExistingRight(Zone zone, UUID vehicleTypeId, Instant establishedAt) {
        var configurations = zone.getVehicleTypeConfigurations();
        if (configurations != null) {
            var configuration = configurations.get(vehicleTypeId);
            if (configuration == null) throw new ConflictException("Quyền sử dụng không thuộc loại xe của khu vực.");
            requireBefore(establishedAt, configuration.getStoppedAt());
        }
        catalog.findVehicleTypeStoppedAt(zone.getParkingLotId(), vehicleTypeId)
                .ifPresent(stoppedAt -> requireBefore(establishedAt, stoppedAt));
    }

    private void requireBefore(Instant establishedAt, Instant stoppedAt) {
        if (stoppedAt != null && (establishedAt == null || establishedAt.isAfter(stoppedAt)))
            throw new ConflictException("Quyền sử dụng chưa được giữ hợp lệ trước thời điểm ngừng nhận mới.");
    }
}
