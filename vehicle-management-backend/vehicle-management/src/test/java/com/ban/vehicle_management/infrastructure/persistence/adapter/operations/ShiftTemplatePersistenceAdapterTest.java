package com.ban.vehicle_management.infrastructure.persistence.adapter.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.domain.operations.shifttemplate.model.ShiftTemplate;
import com.ban.vehicle_management.infrastructure.mapper.operations.ShiftTemplatePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ShiftTemplateEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ShiftTemplateRepository;
import com.ban.vehicle_management.shared.enumeration.operations.ShiftTemplateStatus;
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
    void shouldSaveAndFindMappedShiftTemplate() {
        UUID id = UUID.randomUUID();
        ShiftTemplate domain = new ShiftTemplate();
        domain.setShiftTemplateId(id);
        ShiftTemplateEntity entity = new ShiftTemplateEntity();
        when(mapper.toEntity(domain)).thenReturn(entity);
        when(repository.saveAndFlush(entity)).thenReturn(entity);
        when(mapper.toDomain(entity)).thenReturn(domain);

        assertSame(domain, adapter.save(domain));
        verify(repository).saveAndFlush(entity);

        when(repository.findById(id)).thenReturn(Optional.of(entity));
        Optional<ShiftTemplate> found = adapter.findById(id);
        assertTrue(found.isPresent());
        assertSame(domain, found.orElseThrow());
        assertEquals(id, found.orElseThrow().getShiftTemplateId());
        verify(repository).findById(id);

        UUID missingId = UUID.randomUUID();
        when(repository.findById(missingId)).thenReturn(Optional.empty());
        assertTrue(adapter.findById(missingId).isEmpty());
    }

    @Test
    void shouldReturnFilteredAndActiveTemplatesForParkingLot() {
        UUID parkingLotId = UUID.randomUUID();
        ShiftTemplateEntity activeEntity = new ShiftTemplateEntity();
        ShiftTemplateEntity inactiveEntity = new ShiftTemplateEntity();
        ShiftTemplate active = new ShiftTemplate();
        ShiftTemplate inactive = new ShiftTemplate();
        when(repository.findAll(any(Specification.class))).thenReturn(List.of(activeEntity, inactiveEntity));
        when(mapper.toDomain(activeEntity)).thenReturn(active);
        when(mapper.toDomain(inactiveEntity)).thenReturn(inactive);

        List<ShiftTemplate> filtered = adapter.findAll(parkingLotId, null, "Ca sang");
        assertEquals(List.of(active, inactive), filtered);
        verify(repository).findAll(any(Specification.class));

        when(repository.findAllByParkingLotIdAndStatus(parkingLotId, ShiftTemplateStatus.ACTIVE))
                .thenReturn(List.of(activeEntity));
        assertEquals(List.of(active), adapter.findActiveByParkingLotId(parkingLotId));
        verify(repository).findAllByParkingLotIdAndStatus(parkingLotId, ShiftTemplateStatus.ACTIVE);
    }
}
