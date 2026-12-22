package com.ban.vehicle_management.entrypoint.dto.operations.shiftassignment.response;

import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AvailableShiftEmployeeResponse {
    private UUID employeeId;
    private String employeeCode;
    private String fullName;
}
