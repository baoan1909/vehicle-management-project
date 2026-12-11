package com.ban.vehicle_management.entrypoint.controller.hardware;

import com.ban.vehicle_management.application.hardware.device.mapper.BarrierCommandApiMapper;
import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.response.BarrierCommandResponse;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class BarrierCommandResponsePresenter {
    private final BarrierCommandApiMapper mapper;

    public BarrierCommandResponsePresenter(BarrierCommandApiMapper mapper) {
        this.mapper = mapper;
    }

    public ResponseEntity<ApiResponse<BarrierCommandResponse>> present(Optional<BarrierCommand> pending) {
        return pending.map(command -> ResponseEntity.ok(ApiResponse.ok("Barrier command pending",
                        mapper.toResponse(command))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
