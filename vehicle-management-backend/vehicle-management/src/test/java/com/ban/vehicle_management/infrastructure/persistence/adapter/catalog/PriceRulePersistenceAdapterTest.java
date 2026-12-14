package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.infrastructure.mapper.catalog.PriceRulePersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.catalog.TicketTypePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.PriceRuleEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.TicketTypeEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.accesscontrol.SubscriptionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.PriceRuleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.TicketTypeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.VehicleTypeRepository;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class PriceRulePersistenceAdapterTest {

    private static final UUID PARKING_LOT_ID = UUID.fromString("00000000-0000-0000-0000-000000009012");

    @Mock
    private PriceRuleRepository priceRuleRepository;

    @Mock
    private VehicleTypeRepository vehicleTypeRepository;

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private PriceRulePersistenceMapper priceRulePersistenceMapper;

    @Mock
    private TicketTypePersistenceMapper ticketTypePersistenceMapper;

    @InjectMocks
    private PriceRulePersistenceAdapter priceRulePersistenceAdapter;

    @Test
    void shouldInitializeParkingLotDraftsFromInternalCatalog() {
        UUID organizationId = UUID.randomUUID();
        when(priceRuleRepository.initializeDraftsFromInternalCatalog(organizationId, PARKING_LOT_ID))
                .thenReturn(3);

        assertEquals(3, priceRulePersistenceAdapter.initializeDraftsFromInternalCatalog(
                organizationId, PARKING_LOT_ID));
    }









    @Test
    void shouldReturnEmptyWhenFindingActiveTicketTypeWithNullId() {
        Optional<TicketType> result = priceRulePersistenceAdapter.findActiveTicketTypeById(null);

        assertTrue(result.isEmpty());
        verify(ticketTypeRepository, never()).findById(any());
    }

    @Test
    void shouldMapTicketTypeWhenTicketTypeIsActive() {
        UUID ticketTypeId = UUID.randomUUID();
        TicketTypeEntity ticketTypeEntity = new TicketTypeEntity();
        ticketTypeEntity.setTicketTypeId(ticketTypeId);
        ticketTypeEntity.setStatus(TicketTypeStatus.ACTIVE);

        TicketType ticketType = new TicketType();
        ticketType.setTicketTypeId(ticketTypeId);

        when(ticketTypeRepository.findById(ticketTypeId)).thenReturn(Optional.of(ticketTypeEntity));
        when(ticketTypePersistenceMapper.toDomain(ticketTypeEntity)).thenReturn(ticketType);

        Optional<TicketType> result = priceRulePersistenceAdapter.findActiveTicketTypeById(ticketTypeId);

        assertTrue(result.isPresent());
        assertEquals(ticketTypeId, result.get().getTicketTypeId());
    }

    @Test
    void shouldReturnEmptyWhenTicketTypeIsInactive() {
        UUID ticketTypeId = UUID.randomUUID();
        TicketTypeEntity ticketTypeEntity = new TicketTypeEntity();
        ticketTypeEntity.setStatus(TicketTypeStatus.INACTIVE);

        when(ticketTypeRepository.findById(ticketTypeId)).thenReturn(Optional.of(ticketTypeEntity));

        Optional<TicketType> result = priceRulePersistenceAdapter.findActiveTicketTypeById(ticketTypeId);

        assertTrue(result.isEmpty());
        verify(ticketTypePersistenceMapper, never()).toDomain(any());
    }

    @Test
    void shouldDetectVisitorTimeOverlapForRegularRange() {
        UUID pricePlanId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        UUID excludedPriceRuleId = UUID.randomUUID();
        PriceRuleEntity existingRule = priceRuleEntity(LocalTime.of(6, 0), LocalTime.of(19, 59, 59));

        when(priceRuleRepository.findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                excludedPriceRuleId
        )).thenReturn(List.of(existingRule));

        boolean exists = priceRulePersistenceAdapter.existsActiveVisitorTimeOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                LocalTime.of(19, 0),
                LocalTime.of(20, 0),
                excludedPriceRuleId
        );

        assertTrue(exists);
        verify(priceRuleRepository).findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                excludedPriceRuleId
        );
    }

    @Test
    void shouldNotDetectVisitorTimeOverlapWhenDayAndOvernightRangesAreSeparated() {
        UUID pricePlanId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        PriceRuleEntity dayRule = priceRuleEntity(LocalTime.of(6, 0), LocalTime.of(19, 59, 59));

        when(priceRuleRepository.findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                null
        )).thenReturn(List.of(dayRule));

        boolean exists = priceRulePersistenceAdapter.existsActiveVisitorTimeOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                LocalTime.of(20, 0),
                LocalTime.of(5, 59, 59),
                null
        );

        assertFalse(exists);
    }

    @Test
    void shouldDetectVisitorTimeOverlapInsideEveningPartOfOvernightRange() {
        UUID pricePlanId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        PriceRuleEntity overnightRule = priceRuleEntity(LocalTime.of(20, 0), LocalTime.of(5, 59, 59));

        when(priceRuleRepository.findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                null
        )).thenReturn(List.of(overnightRule));

        boolean exists = priceRulePersistenceAdapter.existsActiveVisitorTimeOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                LocalTime.of(23, 0),
                LocalTime.of(23, 30),
                null
        );

        assertTrue(exists);
    }

    @Test
    void shouldDetectVisitorTimeOverlapInsideMidnightPartOfOvernightRange() {
        UUID pricePlanId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        PriceRuleEntity overnightRule = priceRuleEntity(LocalTime.of(20, 0), LocalTime.of(5, 59, 59));

        when(priceRuleRepository.findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                null
        )).thenReturn(List.of(overnightRule));

        boolean exists = priceRulePersistenceAdapter.existsActiveVisitorTimeOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                LocalTime.of(0, 30),
                LocalTime.of(2, 0),
                null
        );

        assertTrue(exists);
    }

    @Test
    void shouldDetectVisitorTimeOverlapWhenNewRangeCrossesOvernightBoundary() {
        UUID pricePlanId = UUID.randomUUID();
        UUID vehicleTypeId = UUID.randomUUID();
        UUID ticketTypeId = UUID.randomUUID();
        PriceRuleEntity overnightRule = priceRuleEntity(LocalTime.of(20, 0), LocalTime.of(5, 59, 59));

        when(priceRuleRepository.findActiveVisitorRulesForOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                null
        )).thenReturn(List.of(overnightRule));

        boolean exists = priceRulePersistenceAdapter.existsActiveVisitorTimeOverlap(
                PARKING_LOT_ID,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                LocalTime.of(5, 0),
                LocalTime.of(7, 0),
                null
        );

        assertTrue(exists);
    }







    private PriceRuleEntity priceRuleEntity(LocalTime timeFrom, LocalTime timeTo) {
        PriceRuleEntity priceRuleEntity = new PriceRuleEntity();
        priceRuleEntity.setTimeFrom(timeFrom);
        priceRuleEntity.setTimeTo(timeTo);
        return priceRuleEntity;
    }
}
