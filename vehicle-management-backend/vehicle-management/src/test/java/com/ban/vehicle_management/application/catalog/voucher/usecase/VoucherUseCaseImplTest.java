package com.ban.vehicle_management.application.catalog.voucher.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.application.catalog.voucher.authorization.VoucherAccessGuard;
import com.ban.vehicle_management.application.catalog.voucher.port.out.VoucherPortOut;
import com.ban.vehicle_management.application.catalog.voucher.port.out.VoucherFundingPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.domain.catalog.voucher.model.Voucher;
import com.ban.vehicle_management.shared.enumeration.catalog.VoucherDiscountType;
import com.ban.vehicle_management.shared.enumeration.catalog.VoucherScopeType;
import com.ban.vehicle_management.shared.enumeration.catalog.VoucherStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class VoucherUseCaseImplTest {
    @Mock VoucherPortOut voucherPortOut;
    @Mock ParkingLotPortOut parkingLotPortOut;
    @Mock VoucherFundingPortOut voucherFundingPortOut;
    @Mock VoucherAccessGuard voucherAccessGuard;
    @InjectMocks VoucherUseCaseImpl useCase;

    @Test
    void activeVoucherCannotBeEditedEvenBeforeRedemption() {
        Voucher existing = voucher(VoucherStatus.ACTIVE);
        when(voucherPortOut.findVoucherByIdForUpdate(existing.getVoucherId())).thenReturn(Optional.of(existing));
        Voucher edit = voucher(VoucherStatus.DRAFT);
        edit.setName("Changed promotion");
        assertThrows(ConflictException.class, () -> useCase.updateVoucher(existing.getVoucherId(), edit));
        assertEquals("Promotion", existing.getName());
        verify(voucherAccessGuard).ensureCanUpdate(existing);
        verify(voucherPortOut, never()).saveVoucher(any());
    }

    @Test
    void draftVoucherRemainsEditableWithUpdatePermission() {
        Voucher existing = voucher(VoucherStatus.DRAFT);
        when(voucherPortOut.findVoucherByIdForUpdate(existing.getVoucherId())).thenReturn(Optional.of(existing));
        when(voucherPortOut.saveVoucher(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Voucher edit = voucher(VoucherStatus.DRAFT);
        edit.setName("Updated promotion");
        Voucher saved = useCase.updateVoucher(existing.getVoucherId(), edit);
        assertEquals("Updated promotion", saved.getName());
        assertEquals(VoucherStatus.DRAFT, saved.getStatus());
    }

    @Test
    void updatePermissionCannotBeBypassedByEditingAnInactiveVoucher() {
        Voucher existing = voucher(VoucherStatus.PAUSED);
        when(voucherPortOut.findVoucherByIdForUpdate(existing.getVoucherId())).thenReturn(Optional.of(existing));
        doThrow(new AccessDeniedException("update permission required")).when(voucherAccessGuard).ensureCanUpdate(existing);
        assertThrows(AccessDeniedException.class, () -> useCase.updateVoucher(existing.getVoucherId(), voucher(VoucherStatus.DRAFT)));
        verify(voucherPortOut, never()).saveVoucher(any());
    }

    private Voucher voucher(VoucherStatus status) {
        Voucher voucher = new Voucher();
        voucher.setVoucherId(UUID.randomUUID());
        voucher.setCode("PROMOTION");
        voucher.setName("Promotion");
        voucher.setScopeType(VoucherScopeType.PLATFORM);
        voucher.setStatus(status);
        voucher.setDiscountType(VoucherDiscountType.FIXED_AMOUNT);
        voucher.setDiscountValue(new BigDecimal("1000"));
        voucher.setMinimumSubscriptionAmount(BigDecimal.ZERO);
        voucher.setMaxRedemptionsPerCustomer(1);
        voucher.setValidFrom(Instant.parse("2020-01-01T00:00:00Z"));
        return voucher;
    }
}
