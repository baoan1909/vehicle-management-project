package com.ban.vehicle_management.infrastructure.persistence.database.repository.operations;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ShiftTemplateEntity;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface ShiftTemplateRepository
        extends JpaRepository<ShiftTemplateEntity, UUID>,
        JpaSpecificationExecutor<ShiftTemplateEntity> {

    @org.springframework.data.jpa.repository.Query("SELECT t.parkingLotId FROM ShiftTemplateEntity t WHERE t.shiftTemplateId = :templateId")
    java.util.Optional<UUID> findParkingLotId(@org.springframework.data.repository.query.Param("templateId") UUID templateId);

    List<ShiftTemplateEntity> findAllByParkingLotIdAndStatus(
            UUID parkingLotId,
            ShiftTemplateStatus status
    );
}
