package com.ban.vehicle_management.infrastructure.persistence.adapter.hardware;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.infrastructure.mapper.hardware.DevicePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.hardware.DeviceEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.hardware.DeviceRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.LaneRepository;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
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
class DevicePersistenceAdapterTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private LaneRepository laneRepository;

    @Mock
    private DevicePersistenceMapper devicePersistenceMapper;

    @InjectMocks
    private DevicePersistenceAdapter adapter;









    @Test
    void shouldNotQueryDevicesWhenNoParkingLotIsAccessible() {
        List<Device> result = adapter.findAll(null, null, null, null, null, java.util.Set.of());

        assertTrue(result.isEmpty());
        verifyNoInteractions(deviceRepository);
    }








}
