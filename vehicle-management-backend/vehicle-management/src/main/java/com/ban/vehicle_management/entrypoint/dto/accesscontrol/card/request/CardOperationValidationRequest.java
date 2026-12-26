package com.ban.vehicle_management.entrypoint.dto.accesscontrol.card.request;

import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CardOperationValidationRequest(
        @NotNull UUID parkingLotId,
        @NotBlank String cardUid,
        @NotNull LaneDirection direction
) {
}
