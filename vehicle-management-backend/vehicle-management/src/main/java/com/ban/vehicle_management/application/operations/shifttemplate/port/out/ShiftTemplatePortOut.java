package com.ban.vehicle_management.application.operations.shifttemplate.port.out;

import com.ban.vehicle_management.domain.operations.shifttemplate.model.ShiftTemplate;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftTemplatePortOut {

    ShiftTemplate save(ShiftTemplate shiftTemplate);

    Optional<UUID> findParkingLotId(UUID shiftTemplateId);

    Optional<ShiftTemplate> findById(UUID shiftTemplateId);

    List<ShiftTemplate> findAll(
            UUID parkingLotId,
            ShiftTemplateStatus status,
            String keyword
    );

    List<ShiftTemplate> findActiveByParkingLotId(UUID parkingLotId);

}
