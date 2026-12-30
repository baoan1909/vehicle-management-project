package com.ban.vehicle_management.application.catalog.availability.usecase;

import com.ban.vehicle_management.application.catalog.availability.port.in.PublicParkingLotCatalogPortIn;
import com.ban.vehicle_management.application.catalog.availability.port.out.ParkingLotCatalogAvailabilityPortOut;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.util.List;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicParkingLotCatalogUseCaseImpl implements PublicParkingLotCatalogPortIn {
    private com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut zones;
    private com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn admission;
    @org.springframework.beans.factory.annotation.Autowired
    public void setZones(com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut value) { zones = value; }
    @org.springframework.beans.factory.annotation.Autowired
    public void setAdmission(com.ban.vehicle_management.application.parking.availability.ParkingVehicleAdmissionPortIn value) { admission = value; }

    private final VehicleTypePortOut vehicleTypePortOut;
    private final TicketTypePortOut ticketTypePortOut;
    private final OrganizationPortOut organizationPortOut;
    private final ParkingLotPortOut parkingLotPortOut;
    private final ParkingLotCatalogAvailabilityPortOut availabilityPortOut;
    private final PricePlanPortOut pricePlanPortOut;
    private final PriceRulePortOut priceRulePortOut;

    public PublicParkingLotCatalogUseCaseImpl(VehicleTypePortOut vehicleTypePortOut,
                                              TicketTypePortOut ticketTypePortOut,
                                              OrganizationPortOut organizationPortOut,
                                              ParkingLotPortOut parkingLotPortOut,
                                              ParkingLotCatalogAvailabilityPortOut availabilityPortOut,
                                              PricePlanPortOut pricePlanPortOut,
                                              PriceRulePortOut priceRulePortOut) {
        this.vehicleTypePortOut = vehicleTypePortOut;
        this.ticketTypePortOut = ticketTypePortOut;
        this.organizationPortOut = organizationPortOut;
        this.parkingLotPortOut = parkingLotPortOut;
        this.availabilityPortOut = availabilityPortOut;
        this.pricePlanPortOut = pricePlanPortOut;
        this.priceRulePortOut = priceRulePortOut;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PricePlan> getPricePlans(
            UUID parkingLotId,
            PricePlanAppliesTo appliesTo,
            LocalDate effectiveDate,
            String keyword
    ) {
        if (parkingLotId == null) return List.of();
        return pricePlanPortOut.findAll(
                true,
                appliesTo,
                effectiveDate == null ? com.ban.vehicle_management.shared.utils.DateTimeUtils.toVietnamLocalDate(java.time.Instant.now()) : effectiveDate,
                keyword,
                Set.of(resolveOrganizationId(parkingLotId))
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceRule> getPriceRules(
            UUID parkingLotId,
            UUID pricePlanId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            String keyword
    ) {
        if (parkingLotId == null) return List.of();
        List<PriceRule> rules = priceRulePortOut.findAll(
                parkingLotId,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                true,
                keyword,
                Set.of(parkingLotId)
        );
        java.time.LocalDate today = com.ban.vehicle_management.shared.utils.DateTimeUtils.toVietnamLocalDate(java.time.Instant.now());
        Set<UUID> effectivePlans = pricePlanPortOut.findAll(true, null, today, null,
                Set.of(resolveOrganizationId(parkingLotId))).stream().map(PricePlan::getPricePlanId)
                .collect(java.util.stream.Collectors.toSet());
        return filterAvailablePriceRules(parkingLotId, rules).stream()
                .filter(rule -> effectivePlans.contains(rule.getPricePlanId()))
                .filter(rule -> vehicleTypePortOut.findById(rule.getVehicleTypeId()).map(type -> Boolean.TRUE.equals(type.getIsActive())).orElse(false))
                .filter(rule -> rule.getTicketTypeId() == null || ticketTypePortOut.findById(rule.getTicketTypeId()).map(type -> type.getStatus() == TicketTypeStatus.ACTIVE).orElse(false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleType> getVehicleTypes(UUID parkingLotId) {
        UUID organizationId = resolveOrganizationId(parkingLotId);
        Set<UUID> excluded = parkingLotId == null ? Set.of() : availabilityPortOut.findExcludedVehicleTypeIds(parkingLotId);
        var lotZones = parkingLotId == null || zones == null ? java.util.List.<com.ban.vehicle_management.domain.parking.zone.model.Zone>of()
                : zones.findAll(parkingLotId, null, com.ban.vehicle_management.shared.enumeration.parking.ZoneStatus.ACTIVE, null);
        return vehicleTypePortOut.findAll(true, Set.of(organizationId)).stream()
                .filter(type -> parkingLotId == null || admission == null || lotZones.stream().anyMatch(zone -> admission.acceptsNew(zone, type.getVehicleTypeId())))
                .filter(type -> !excluded.contains(type.getVehicleTypeId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketType> getTicketTypes(UUID parkingLotId, String keyword) {
        UUID organizationId = resolveOrganizationId(parkingLotId);
        Set<UUID> excluded = parkingLotId == null ? Set.of() : availabilityPortOut.findExcludedTicketTypeIds(parkingLotId);
        return ticketTypePortOut.findAll(TicketTypeStatus.ACTIVE,
                        keyword == null || keyword.isBlank() ? null : keyword.trim(), Set.of(organizationId)).stream()
                .filter(type -> !excluded.contains(type.getTicketTypeId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceRule> filterAvailablePriceRules(UUID parkingLotId, List<PriceRule> rules) {
        if (parkingLotId == null) return rules;
        resolveOrganizationId(parkingLotId);
        Set<UUID> excludedVehicles = availabilityPortOut.findExcludedVehicleTypeIds(parkingLotId);
        Set<UUID> excludedTickets = availabilityPortOut.findExcludedTicketTypeIds(parkingLotId);
        Set<UUID> serving = getVehicleTypes(parkingLotId).stream().map(VehicleType::getVehicleTypeId).collect(java.util.stream.Collectors.toSet());
        return rules.stream()
                .filter(rule -> serving.contains(rule.getVehicleTypeId()))
                .filter(rule -> !excludedVehicles.contains(rule.getVehicleTypeId()))
                .filter(rule -> !excludedTickets.contains(rule.getTicketTypeId()))
                .toList();
    }

    private UUID resolveOrganizationId(UUID parkingLotId) {
        if (parkingLotId == null) {
            return organizationPortOut.findByCode("COPARKING_INTERNAL")
                    .orElseThrow(() -> new NotFoundException("Default catalog not found"))
                    .getOrganizationId();
        }
        ParkingLot lot = parkingLotPortOut.findById(parkingLotId)
                .orElseThrow(() -> new NotFoundException("Parking lot not found"));
        if (lot.getStatus() != ParkingLotStatus.ACTIVE) {
            throw new NotFoundException("Public parking lot not found");
        }
        return lot.getOrganizationId();
    }
}
