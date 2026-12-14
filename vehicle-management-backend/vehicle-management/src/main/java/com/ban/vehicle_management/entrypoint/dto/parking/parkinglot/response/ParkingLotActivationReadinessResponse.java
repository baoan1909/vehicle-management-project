package com.ban.vehicle_management.entrypoint.dto.parking.parkinglot.response;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ParkingLotActivationReadinessResponse {
    private boolean catalogAndPricingReady;
    private boolean vehicleTypesReady;
    private boolean ticketTypesReady;
    private boolean activeZoneReady;
    private boolean activeGateReady;
    private boolean activeInLaneReady;
    private boolean activeOutLaneReady;
    private boolean publishedSpaceLayoutsReady;
    private boolean locationReady;
    private boolean ready;
    private List<String> missingItems;
}
