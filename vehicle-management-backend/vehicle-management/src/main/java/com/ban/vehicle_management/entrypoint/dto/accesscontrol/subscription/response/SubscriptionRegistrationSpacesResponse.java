package com.ban.vehicle_management.entrypoint.dto.accesscontrol.subscription.response;

import java.util.List;
import java.util.UUID;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SubscriptionRegistrationSpacesResponse {
    private boolean spaceSelectionRequired;
    private List<SubscriptionRegistrationZoneResponse> zones;
    private UUID holdId;
    private UUID selectedParkingSpaceId;
    private String selectedParkingSpaceCode;
    private Instant holdExpiresAt;
}
