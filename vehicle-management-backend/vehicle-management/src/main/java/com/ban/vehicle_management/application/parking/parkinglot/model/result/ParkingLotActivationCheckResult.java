package com.ban.vehicle_management.application.parking.parkinglot.model.result;

import java.util.List;

public record ParkingLotActivationCheckResult(
        ParkingLotActivationReadiness configuration,
        boolean locationReady,
        boolean ready,
        List<String> missingItems
) {}
