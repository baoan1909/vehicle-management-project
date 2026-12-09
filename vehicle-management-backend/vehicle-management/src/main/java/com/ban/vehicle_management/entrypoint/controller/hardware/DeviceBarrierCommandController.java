package com.ban.vehicle_management.entrypoint.controller.hardware;

import com.ban.vehicle_management.application.hardware.device.port.in.BarrierCommandPortIn;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.response.BarrierCommandResponse;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hardware/barrier-commands")
public class DeviceBarrierCommandController {
    private final BarrierCommandPortIn commands;

    public DeviceBarrierCommandController(BarrierCommandPortIn commands) {
        this.commands = commands;
    }

    @GetMapping("/next")
    public ResponseEntity<ApiResponse<BarrierCommandResponse>> next(
            @RequestParam String deviceCode,
            @RequestHeader(value = "X-Device-Key", required = false) String deviceToken) {
        return commands.pending(deviceCode, deviceToken)
                .map(command -> ResponseEntity.ok(ApiResponse.ok("Barrier command pending",
                        new BarrierCommandResponse(command.commandId(), command.action()))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{commandId}/ack")
    public ResponseEntity<Void> acknowledge(
            @PathVariable UUID commandId,
            @RequestParam String deviceCode,
            @RequestHeader(value = "X-Device-Key", required = false) String deviceToken) {
        commands.acknowledge(deviceCode, commandId, deviceToken);
        return ResponseEntity.noContent().build();
    }
}
