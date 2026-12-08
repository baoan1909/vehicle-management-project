package com.ban.vehicle_management.entrypoint.controller.hardware;

import com.ban.vehicle_management.application.hardware.device.model.CardScanResult;
import com.ban.vehicle_management.application.hardware.device.mapper.CardScanApiMapper;
import com.ban.vehicle_management.application.hardware.device.port.in.CardScanPortIn;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.request.CreateCardScanRequest;
import com.ban.vehicle_management.entrypoint.dto.hardware.device.response.CardScanResponse;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hardware/card-scans")
public class DeviceCardScanController {

    private final CardScanPortIn cardScanPortIn;
    private final CardScanApiMapper mapper;

    public DeviceCardScanController(CardScanPortIn cardScanPortIn, CardScanApiMapper mapper) {
        this.cardScanPortIn = cardScanPortIn;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CardScanResponse>> create(
            @RequestHeader(value = "X-Device-Key", required = false) String token,
            @RequestBody CreateCardScanRequest request) {
        CardScanResult result = cardScanPortIn.accept(mapper.toCommand(request), token);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok("Card scan accepted",
                mapper.toResponse(result)));
    }
}
