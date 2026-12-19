package com.ban.vehicle_management.application.accesscontrol.subscription.mapper;

import com.ban.vehicle_management.application.accesscontrol.subscription.model.result.SubscriptionRegistrationSpaces;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.model.ParkingSpaceAllocation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubscriptionRegistrationHoldMapper {
    @Mapping(target = "spaceSelectionRequired", source = "availability.spaceSelectionRequired")
    @Mapping(target = "zones", source = "availability.zones")
    @Mapping(target = "holdId", source = "allocation.allocationId")
    @Mapping(target = "selectedParkingSpaceId", source = "space.parkingSpaceId")
    @Mapping(target = "selectedParkingSpaceCode", source = "space.code")
    @Mapping(target = "holdExpiresAt", source = "allocation.holdExpiresAt")
    SubscriptionRegistrationSpaces withHold(SubscriptionRegistrationSpaces availability,
            ParkingSpaceAllocation allocation, ParkingSpace space);
}
