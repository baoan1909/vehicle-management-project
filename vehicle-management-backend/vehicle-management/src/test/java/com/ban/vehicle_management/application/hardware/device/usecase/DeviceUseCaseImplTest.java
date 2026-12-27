package com.ban.vehicle_management.application.hardware.device.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.application.hardware.device.port.out.DevicePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.domain.hardware.device.model.Device;
import com.ban.vehicle_management.domain.hardware.device.model.DeviceLaneOption;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import com.ban.vehicle_management.shared.enumeration.parking.LaneStatus;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceStatus;
import com.ban.vehicle_management.shared.enumeration.hardware.DeviceType;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class DeviceUseCaseImplTest {

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private DevicePortOut devicePortOut;

    @Mock
    private ParkingLotPortOut parkingLotPortOut;

    @Mock
    private OrganizationAccessGuard organizationAccessGuard;

    @InjectMocks
    private DeviceUseCaseImpl useCase;

    @BeforeEach
    void defaultParkingLotLookup() {
        lenient().when(parkingLotPortOut.findById(any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
    }

    private DeviceLaneOption laneOption(UUID lotId) {
        return new DeviceLaneOption(UUID.randomUUID(), lotId, UUID.randomUUID(), "IN-1", "Entry",
                LaneDirection.IN, LaneStatus.MAINTENANCE, "Gate", "Zone");
    }

    @Test
    void laneLookupRequiresDeviceReadBeforeAnyScopeOrDatabaseAccess() {
        doThrow(new AccessDeniedException("missing device read"))
                .when(currentAccountPortIn).requirePermission("DEVICE_READ_ALL");
        assertThrows(AccessDeniedException.class, () -> useCase.getLaneOptions(null));
        verifyNoInteractions(devicePortOut, organizationAccessGuard);
    }

    @Test
    void laneLookupIncludesNonActiveLanesButNeverReturnsOutOfScopeRows() {
        UUID assignedLot = UUID.randomUUID();
        var permittedLane = laneOption(assignedLot);
        when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut)).thenReturn(Set.of(assignedLot));
        when(devicePortOut.findLaneOptions(Set.of(assignedLot))).thenReturn(List.of(permittedLane, laneOption(UUID.randomUUID())));
        assertEquals(List.of(permittedLane), useCase.getLaneOptions(null));
        verify(currentAccountPortIn).requirePermission("DEVICE_READ_ALL");
    }

    @Test
    void laneLookupWithEmptyScopeDoesNotQueryAllLanes() {
        when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut)).thenReturn(Set.of());
        assertTrue(useCase.getLaneOptions(null).isEmpty());
        verifyNoInteractions(devicePortOut);
    }

    @Test
    void laneLookupRejectsRequestedLotOutsideScopeBeforeQuerying() {
        UUID otherLot = UUID.randomUUID();
        doThrow(new AccessDeniedException("out of scope"))
                .when(organizationAccessGuard).ensureCanAccessParkingLot(any(ParkingLot.class));
        assertThrows(AccessDeniedException.class, () -> useCase.getLaneOptions(otherLot));
        verifyNoInteractions(devicePortOut);
    }

    @Test
    void shouldCreateDeviceWhenValid() {
        UUID parkingLotId = UUID.randomUUID();
        UUID laneId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, laneId);
        request.setDeviceCode(null);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.existsLaneInParkingLot(laneId, parkingLotId))
                .thenReturn(true);
        when(devicePortOut.save(request))
                .thenReturn(request);

        Device result = useCase.createDevice(request);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_CREATE_ALL");
        assertNotNull(result.getDeviceId());
        assertEquals(IdentifierGenerationUtils.generateDeviceCode(result.getDeviceId(), DeviceType.CAMERA), result.getDeviceCode());
        assertEquals(DeviceStatus.ACTIVE, result.getStatus());
        verify(devicePortOut).save(request);
    }

    @Test
    void readerOptionsNeedOperationPermissionBeforeAnyResourceLookup() {
        assertThrows(AccessDeniedException.class, () -> useCase.getCardReaderOptions(UUID.randomUUID()));
        verifyNoInteractions(devicePortOut, parkingLotPortOut, organizationAccessGuard);
    }

    @Test
    void readerOptionsIncludeOnlyActiveCardReadersOfRequestedLot() {
        UUID lotId = UUID.randomUUID();
        when(currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_IN_ALL")).thenReturn(true);
        Device reader = validDevice(lotId, null);
        reader.setDeviceType(DeviceType.CARD_READER);
        Device offline = validDevice(lotId, null);
        offline.setDeviceType(DeviceType.CARD_READER);
        offline.setStatus(DeviceStatus.OFFLINE);
        Device foreign = validDevice(UUID.randomUUID(), null);
        foreign.setDeviceType(DeviceType.CARD_READER);
        when(devicePortOut.findAll(lotId, null, DeviceType.CARD_READER, DeviceStatus.ACTIVE, null, Set.of(lotId)))
                .thenReturn(List.of(reader, offline, foreign, validDevice(lotId, null)));
        assertEquals(List.of(reader), useCase.getCardReaderOptions(lotId));
        verify(organizationAccessGuard).ensureCanAccessParkingLot(any(ParkingLot.class));
        verify(currentAccountPortIn, never()).requirePermission("DEVICE_READ_ALL");
    }

    @Test
    void checkoutOperatorCanReadReaderOptionsWithoutDeviceAdministrationPermission() {
        UUID lotId = UUID.randomUUID();
        when(currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_IN_ALL")).thenReturn(false);
        when(currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_OUT_ALL")).thenReturn(true);
        when(devicePortOut.findAll(lotId, null, DeviceType.CARD_READER, DeviceStatus.ACTIVE, null, Set.of(lotId)))
                .thenReturn(List.of());
        assertTrue(useCase.getCardReaderOptions(lotId).isEmpty());
        verify(currentAccountPortIn, never()).requirePermission("DEVICE_READ_ALL");
    }

    @Test
    void readerOptionsRejectForeignLotBeforeQueryingDevices() {
        when(currentAccountPortIn.hasPermission("PARKING_SESSION_CHECK_IN_ALL")).thenReturn(true);
        doThrow(new AccessDeniedException("out of scope"))
                .when(organizationAccessGuard).ensureCanAccessParkingLot(any(ParkingLot.class));
        assertThrows(AccessDeniedException.class, () -> useCase.getCardReaderOptions(UUID.randomUUID()));
        verifyNoInteractions(devicePortOut);
    }

    @Test
    void partnerAdminCannotCreateDeviceInAnotherPartnersLot() {
        UUID parkingLotId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, null);
        ParkingLot parkingLot = parkingLot(ParkingLotStatus.ACTIVE);
        parkingLot.setParkingLotId(parkingLotId);
        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(parkingLot));
        doThrow(new AccessDeniedException("Other partner"))
                .when(organizationAccessGuard).ensureCanConfigureParkingLot(parkingLot);

        assertThrows(AccessDeniedException.class, () -> useCase.createDevice(request));
        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void partnerAdminCannotReadDeviceInAnotherPartnersLot() {
        UUID parkingLotId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device device = validDevice(parkingLotId, null);
        device.setDeviceId(deviceId);
        ParkingLot parkingLot = parkingLot(ParkingLotStatus.ACTIVE);
        parkingLot.setParkingLotId(parkingLotId);
        when(devicePortOut.findById(deviceId)).thenReturn(Optional.of(device));
        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(parkingLot));
        doThrow(new AccessDeniedException("Other partner"))
                .when(organizationAccessGuard).ensureCanAccessParkingLot(parkingLot);

        assertThrows(AccessDeniedException.class, () -> useCase.getDeviceById(deviceId));
    }

    @Test
    void partnerAdminCanCreateDeviceInOwnLot() {
        UUID parkingLotId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, null);
        ParkingLot parkingLot = parkingLot(ParkingLotStatus.ACTIVE);
        parkingLot.setParkingLotId(parkingLotId);
        when(parkingLotPortOut.findById(parkingLotId)).thenReturn(Optional.of(parkingLot));
        when(devicePortOut.save(request)).thenReturn(request);

        Device created = useCase.createDevice(request);

        assertEquals(request, created);
        verify(organizationAccessGuard).ensureCanConfigureParkingLot(parkingLot);
    }

    @Test
    void assignedManagerOnlyListsDevicesFromAssignedLots() {
        UUID ownLotId = UUID.randomUUID();
        Device ownDevice = validDevice(ownLotId, null);
        Device foreignDevice = validDevice(UUID.randomUUID(), null);
        when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut))
                .thenReturn(Set.of(ownLotId));
        when(devicePortOut.findAll(null, null, null, null, null, Set.of(ownLotId)))
                .thenReturn(List.of(ownDevice, foreignDevice));

        assertEquals(List.of(ownDevice), useCase.getDevices(null, null, null, null, null));
    }

    @Test
    void assignedManagerCannotReadDeviceInAnotherLotById() {
        UUID foreignLotId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device foreignDevice = validDevice(foreignLotId, null);
        ParkingLot foreignLot = parkingLot(ParkingLotStatus.ACTIVE);
        foreignLot.setParkingLotId(foreignLotId);
        when(devicePortOut.findById(deviceId)).thenReturn(Optional.of(foreignDevice));
        when(parkingLotPortOut.findById(foreignLotId)).thenReturn(Optional.of(foreignLot));
        doThrow(new AccessDeniedException("Unassigned lot"))
                .when(organizationAccessGuard).ensureCanAccessParkingLot(foreignLot);

        assertThrows(AccessDeniedException.class, () -> useCase.getDeviceById(deviceId));
    }

    @Test
    void assignedManagerCannotChangeDeviceInAnotherLot() {
        UUID foreignLotId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device foreignDevice = validDevice(foreignLotId, null);
        ParkingLot foreignLot = parkingLot(ParkingLotStatus.ACTIVE);
        foreignLot.setParkingLotId(foreignLotId);
        when(devicePortOut.findById(deviceId)).thenReturn(Optional.of(foreignDevice));
        when(parkingLotPortOut.findById(foreignLotId)).thenReturn(Optional.of(foreignLot));
        doThrow(new AccessDeniedException("Unassigned lot"))
                .when(organizationAccessGuard).ensureCanConfigureParkingLot(foreignLot);

        assertThrows(AccessDeniedException.class, () -> useCase.markDeviceOffline(deviceId));
        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void assignedManagerCannotRequestDevicesFromAnotherLot() {
        UUID foreignLotId = UUID.randomUUID();
        ParkingLot foreignLot = parkingLot(ParkingLotStatus.ACTIVE);
        foreignLot.setParkingLotId(foreignLotId);
        when(parkingLotPortOut.findById(foreignLotId)).thenReturn(Optional.of(foreignLot));
        doThrow(new AccessDeniedException("Unassigned lot"))
                .when(organizationAccessGuard).ensureCanAccessParkingLot(foreignLot);

        assertThrows(AccessDeniedException.class,
                () -> useCase.getDevices(foreignLotId, null, null, null, null));
        verifyNoInteractions(devicePortOut);
    }

    @Test
    void assignedManagerCannotMoveDeviceToAnotherLot() {
        UUID ownLotId = UUID.randomUUID();
        UUID foreignLotId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(ownLotId, null);
        existing.setDeviceId(deviceId);
        Device request = validDevice(foreignLotId, null);
        ParkingLot foreignLot = parkingLot(ParkingLotStatus.ACTIVE);
        foreignLot.setParkingLotId(foreignLotId);
        when(devicePortOut.findById(deviceId)).thenReturn(Optional.of(existing));
        when(parkingLotPortOut.findById(foreignLotId)).thenReturn(Optional.of(foreignLot));
        doAnswer(invocation -> {
            ParkingLot lot = invocation.getArgument(0);
            if (foreignLotId.equals(lot.getParkingLotId())) {
                throw new AccessDeniedException("Unassigned lot");
            }
            return null;
        }).when(organizationAccessGuard).ensureCanConfigureParkingLot(any(ParkingLot.class));

        assertThrows(AccessDeniedException.class, () -> useCase.updateDevice(deviceId, request));
        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldRejectCreateWhenParkingLotNotFound() {
        UUID parkingLotId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, null);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> useCase.createDevice(request)
        );

        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldRejectCreateWhenParkingLotClosed() {
        UUID parkingLotId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, null);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.CLOSED)));

        assertThrows(
                ConflictException.class,
                () -> useCase.createDevice(request)
        );

        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldRejectCreateWhenLaneDoesNotBelongToParkingLot() {
        UUID parkingLotId = UUID.randomUUID();
        UUID laneId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, laneId);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.existsLaneInParkingLot(laneId, parkingLotId))
                .thenReturn(false);

        assertThrows(
                ConflictException.class,
                () -> useCase.createDevice(request)
        );

        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldRejectCreateOnTheUnlikelyGeneratedCodeCollision() {
        UUID parkingLotId = UUID.randomUUID();
        Device request = validDevice(parkingLotId, null);

        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.existsByDeviceCode(anyString())).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> useCase.createDevice(request)
        );

        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldReturnDeviceById() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));

        Device result = useCase.getDeviceById(deviceId);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_READ_ALL");
        assertEquals(deviceId, result.getDeviceId());
    }

    @Test
    void shouldThrowWhenDeviceNotFound() {
        UUID deviceId = UUID.randomUUID();

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> useCase.getDeviceById(deviceId)
        );
    }

    @Test
    void shouldTrimKeywordWhenListingDevices() {
        UUID parkingLotId = UUID.randomUUID();
        Device matchingDevice = validDevice(parkingLotId, null);
        when(organizationAccessGuard.resolveAccessibleParkingLotIds(parkingLotPortOut))
                .thenReturn(Set.of(parkingLotId));

        when(devicePortOut.findAll(
                parkingLotId,
                null,
                DeviceType.CAMERA,
                DeviceStatus.ACTIVE,
                "Camera",
                Set.of(parkingLotId)
        )).thenReturn(List.of(matchingDevice));

        List<Device> result = useCase.getDevices(
                parkingLotId,
                null,
                DeviceType.CAMERA,
                DeviceStatus.ACTIVE,
                "  Camera  "
        );

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_READ_ALL");
        assertEquals(1, result.size());
    }

    @Test
    void shouldUpdateMutableFieldsAndKeepStatus() {
        UUID deviceId = UUID.randomUUID();
        UUID parkingLotId = UUID.randomUUID();
        Device existing = validDevice(parkingLotId, null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.MAINTENANCE);

        Device request = validDevice(parkingLotId, null);
        request.setDeviceCode("cam-new-01");
        request.setName(" Camera moi ");
        request.setStatus(DeviceStatus.ACTIVE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.save(existing))
                .thenReturn(existing);

        Device result = useCase.updateDevice(deviceId, request);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_UPDATE_ALL");
        assertEquals("CAM-01", result.getDeviceCode());
        assertEquals("Camera moi", result.getName());
        assertEquals(DeviceStatus.MAINTENANCE, result.getStatus());
    }

    @Test
    void shouldIgnoreDeviceCodeChangesDuringUpdate() {
        UUID deviceId = UUID.randomUUID();
        UUID parkingLotId = UUID.randomUUID();
        Device existing = validDevice(parkingLotId, null);
        existing.setDeviceId(deviceId);
        Device request = validDevice(parkingLotId, null);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        request.setDeviceCode("MANUAL-CODE");
        when(devicePortOut.save(existing)).thenReturn(existing);

        Device result = useCase.updateDevice(deviceId, request);

        assertEquals("CAM-01", result.getDeviceCode());
        verify(devicePortOut, never()).existsByDeviceCodeAndDeviceIdNot(anyString(), any(UUID.class));
    }

    @Test
    void shouldActivateDeviceWhenParentResourcesAreOperational() {
        UUID deviceId = UUID.randomUUID();
        UUID parkingLotId = UUID.randomUUID();
        UUID laneId = UUID.randomUUID();
        Device existing = validDevice(parkingLotId, laneId);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.OFFLINE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.existsNonClosedLaneById(laneId))
                .thenReturn(true);
        when(devicePortOut.save(existing))
                .thenReturn(existing);

        Device result = useCase.activateDevice(deviceId);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_STATUS_UPDATE_ALL");
        assertEquals(DeviceStatus.ACTIVE, result.getStatus());
    }

    @Test
    void shouldReturnExistingDeviceWhenAlreadyActive() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.ACTIVE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));

        Device result = useCase.activateDevice(deviceId);

        assertSame(existing, result);
        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldRejectActivateWhenLaneClosed() {
        UUID deviceId = UUID.randomUUID();
        UUID parkingLotId = UUID.randomUUID();
        UUID laneId = UUID.randomUUID();
        Device existing = validDevice(parkingLotId, laneId);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.OFFLINE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(parkingLotPortOut.findById(parkingLotId))
                .thenReturn(Optional.of(parkingLot(ParkingLotStatus.ACTIVE)));
        when(devicePortOut.existsNonClosedLaneById(laneId))
                .thenReturn(false);

        assertThrows(
                ConflictException.class,
                () -> useCase.activateDevice(deviceId)
        );

        verify(devicePortOut, never()).save(any(Device.class));
    }

    @Test
    void shouldMarkDeviceOffline() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.ACTIVE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(devicePortOut.save(existing))
                .thenReturn(existing);

        Device result = useCase.markDeviceOffline(deviceId);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_STATUS_UPDATE_ALL");
        assertEquals(DeviceStatus.OFFLINE, result.getStatus());
    }

    @Test
    void shouldRejectOfflineWhenDeviceRetired() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.RETIRED);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));

        assertThrows(
                ConflictException.class,
                () -> useCase.markDeviceOffline(deviceId)
        );
    }

    @Test
    void shouldMarkDeviceMaintenance() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.ACTIVE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));
        when(devicePortOut.save(existing))
                .thenReturn(existing);

        Device result = useCase.markDeviceMaintenance(deviceId);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_STATUS_UPDATE_ALL");
        assertEquals(DeviceStatus.MAINTENANCE, result.getStatus());
    }

    @Test
    void shouldRetireDeviceWhenDeleting() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.ACTIVE);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));

        useCase.deleteDevice(deviceId);

        verify(currentAccountPortIn)
                .requirePermission("DEVICE_DELETE_ALL");
        assertEquals(DeviceStatus.RETIRED, existing.getStatus());
        verify(devicePortOut).save(existing);
    }

    @Test
    void shouldDoNothingWhenDeletingAlreadyRetiredDevice() {
        UUID deviceId = UUID.randomUUID();
        Device existing = validDevice(UUID.randomUUID(), null);
        existing.setDeviceId(deviceId);
        existing.setStatus(DeviceStatus.RETIRED);

        when(devicePortOut.findById(deviceId))
                .thenReturn(Optional.of(existing));

        useCase.deleteDevice(deviceId);

        verify(devicePortOut, never()).save(any(Device.class));
    }

    private Device validDevice(UUID parkingLotId, UUID laneId) {
        Device device = new Device();
        device.setParkingLotId(parkingLotId);
        device.setLaneId(laneId);
        device.setDeviceCode("CAM-01");
        device.setDeviceType(DeviceType.CAMERA);
        device.setName("Camera cong chinh");
        device.setIpAddress("192.168.1.10");
        device.setStatus(DeviceStatus.ACTIVE);
        return device;
    }

    private ParkingLot parkingLot(ParkingLotStatus status) {
        ParkingLot parkingLot = new ParkingLot();
        parkingLot.setParkingLotId(UUID.randomUUID());
        parkingLot.setCode("HCMUTE");
        parkingLot.setName("HCMUTE Parking");
        parkingLot.setTotalCapacity(1000);
        parkingLot.setStatus(status);
        return parkingLot;
    }

}
