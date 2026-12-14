package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.infrastructure.mapper.catalog.PricePlanPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.PricePlanEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.PricePlanRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog.PriceRuleRepository;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class PricePlanPersistenceAdapterTest {

    @Mock
    private PricePlanRepository pricePlanRepository;

    @Mock
    private PriceRuleRepository priceRuleRepository;

    @Mock
    private PricePlanPersistenceMapper pricePlanPersistenceMapper;

    @InjectMocks
    private PricePlanPersistenceAdapter pricePlanPersistenceAdapter;











    @Test
    void shouldUseMaxDateWhenCheckingOverlapWithOpenEndedEffectiveTo() {
        UUID excludedPricePlanId = UUID.randomUUID();
        LocalDate effectiveFrom = LocalDate.of(2027, 1, 1);

        when(pricePlanRepository.existsActiveOverlap(
                PricePlanAppliesTo.VISITOR,
                effectiveFrom,
                LocalDate.of(9999, 12, 31),
                excludedPricePlanId
        )).thenReturn(true);

        boolean exists = pricePlanPersistenceAdapter.existsActiveOverlap(
                PricePlanAppliesTo.VISITOR,
                effectiveFrom,
                null,
                excludedPricePlanId
        );

        assertTrue(exists);
        verify(pricePlanRepository).existsActiveOverlap(
                PricePlanAppliesTo.VISITOR,
                effectiveFrom,
                LocalDate.of(9999, 12, 31),
                excludedPricePlanId
        );
    }


}
