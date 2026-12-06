package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.domain.operations.shifttemplate.model.ShiftTemplate;
import com.ban.vehicle_management.infrastructure.mapper.operations.ShiftTemplatePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ShiftTemplateEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ShiftTemplateRepository;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftType;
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
class ShiftTemplatePersistenceAdapterTest {

    @Mock
    private ShiftTemplateRepository repository;

    @Mock
    private ShiftTemplatePersistenceMapper mapper;

    @InjectMocks
    private ShiftTemplatePersistenceAdapter adapter;









    @Test
    void shouldCheckActiveTemplateByParkingLotAndShiftType() {
        UUID parkingLotId = UUID.randomUUID();

        when(repository.existsByParkingLotIdAndShiftTypeAndStatus(
                parkingLotId,
                ShiftType.MORNING,
                ShiftTemplateStatus.ACTIVE
        )).thenReturn(true);

        boolean result =
                adapter.existsActiveByParkingLotIdAndShiftType(
                        parkingLotId,
                        ShiftType.MORNING
                );

        assertTrue(result);
    }

    @Test
    void shouldCheckActiveTemplateAndExcludeCurrentId() {
        UUID parkingLotId = UUID.randomUUID();
        UUID shiftTemplateId = UUID.randomUUID();

        when(repository
                .existsByParkingLotIdAndShiftTypeAndStatusAndShiftTemplateIdNot(
                        parkingLotId,
                        ShiftType.MORNING,
                        ShiftTemplateStatus.ACTIVE,
                        shiftTemplateId
                )).thenReturn(true);

        boolean result =
                adapter.existsActiveByParkingLotIdAndShiftTypeAndIdNot(
                        parkingLotId,
                        ShiftType.MORNING,
                        shiftTemplateId
                );

        assertTrue(result);
    }
}