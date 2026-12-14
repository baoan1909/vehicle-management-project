package com.ban.vehicle_management.application.catalog.price_plans.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.catalog.priceplan.usecase.PricePlanUseCaseImpl;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricePlanUseCaseImplTest {

    private static final UUID ORGANIZATION_ID = UUID.fromString("00000000-0000-0000-0000-000000009011");

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;

    @Mock
    private CatalogAccessGuard catalogAccessGuard;

    @BeforeEach
    void setUp() {
        lenient().when(pricePlanPortOut.findOrganizationIdById(any(UUID.class))).thenAnswer(invocation ->
                pricePlanPortOut.findById(invocation.getArgument(0)).map(item -> item.getOrganizationId() == null ? ORGANIZATION_ID : item.getOrganizationId()));
        lenient().when(pricePlanPortOut.findByIdForUpdate(any(UUID.class))).thenAnswer(invocation -> pricePlanPortOut.findById(invocation.getArgument(0)));
        lenient().when(catalogAccessGuard.writableOrganizationId()).thenReturn(ORGANIZATION_ID);
        lenient().when(catalogAccessGuard.visibleOrganizationIds()).thenReturn(Set.of(ORGANIZATION_ID));
    }

    @Mock
    private PricePlanPortOut pricePlanPortOut;

    @InjectMocks
    private PricePlanUseCaseImpl pricePlanUseCase;

    @Test
    void shouldCreatePricePlanWhenValid() {
        PricePlan request = validVisitorPricePlan();

        when(pricePlanPortOut.save(any(PricePlan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PricePlan createdPricePlan = pricePlanUseCase.createPricePlan(request);

        assertNotNull(createdPricePlan.getPricePlanId());
        assertEquals("VISITOR-2027", createdPricePlan.getCode());
        assertEquals(Boolean.FALSE, createdPricePlan.getIsActive());
        assertEquals(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.DRAFT, createdPricePlan.getLifecycleStatus());
        assertEquals(ORGANIZATION_ID, createdPricePlan.getOrganizationId());
    }

    @Test
    void shouldRejectCreateWhenCodeAlreadyExists() {
        PricePlan request = validVisitorPricePlan();

        when(pricePlanPortOut.existsByCodeInOrganization("VISITOR-2027", ORGANIZATION_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> pricePlanUseCase.createPricePlan(request));
        verify(pricePlanPortOut, never()).save(any(PricePlan.class));
    }

    @Test
    void shouldRejectActivationWhenActivePeriodOverlaps() {
        PricePlan request = validVisitorPricePlan();
        UUID id = UUID.randomUUID();
        request.setPricePlanId(id);
        request.setOrganizationId(ORGANIZATION_ID);
        when(pricePlanPortOut.findById(id)).thenReturn(Optional.of(request));

        when(pricePlanPortOut.existsActiveOverlapInOrganization(
                ORGANIZATION_ID,
                PricePlanAppliesTo.VISITOR,
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 12, 31),
                id
        )).thenReturn(true);

        assertThrows(ConflictException.class, () -> pricePlanUseCase.activatePricePlan(id));
        verify(pricePlanPortOut, never()).save(any(PricePlan.class));
    }

    @Test
    void shouldReturnFilteredPricePlansWithTrimmedKeyword() {
        when(pricePlanPortOut.findAll(
                Boolean.TRUE,
                PricePlanAppliesTo.VISITOR,
                LocalDate.of(2027, 1, 1),
                "VISITOR", Set.of(ORGANIZATION_ID)
        )).thenReturn(List.of(new PricePlan(), new PricePlan()));

        List<PricePlan> pricePlans = pricePlanUseCase.getPricePlans(
                Boolean.TRUE,
                PricePlanAppliesTo.VISITOR,
                LocalDate.of(2027, 1, 1),
                " VISITOR "
        );

        assertEquals(2, pricePlans.size());
        verify(pricePlanPortOut).findAll(
                Boolean.TRUE,
                PricePlanAppliesTo.VISITOR,
                LocalDate.of(2027, 1, 1),
                "VISITOR", Set.of(ORGANIZATION_ID)
        );
    }

    @Test
    void shouldDeactivatePricePlanOnDelete() {
        UUID pricePlanId = UUID.randomUUID();
        PricePlan existingPricePlan = validVisitorPricePlan();
        existingPricePlan.setPricePlanId(pricePlanId);
        existingPricePlan.setIsActive(Boolean.TRUE);

        when(pricePlanPortOut.findById(pricePlanId)).thenReturn(Optional.of(existingPricePlan));
        when(pricePlanPortOut.save(any(PricePlan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pricePlanUseCase.deletePricePlan(pricePlanId);

        assertEquals(Boolean.FALSE, existingPricePlan.getIsActive());
        verify(pricePlanPortOut).save(existingPricePlan);
    }

    @Test
    void shouldActivatePricePlanWhenNoOverlap() {
        UUID pricePlanId = UUID.randomUUID();
        PricePlan existingPricePlan = validVisitorPricePlan();
        existingPricePlan.setPricePlanId(pricePlanId);
        existingPricePlan.setIsActive(Boolean.FALSE);

        when(pricePlanPortOut.findById(pricePlanId)).thenReturn(Optional.of(existingPricePlan));
        when(pricePlanPortOut.save(any(PricePlan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PricePlan activatedPricePlan = pricePlanUseCase.activatePricePlan(pricePlanId);

        assertEquals(Boolean.TRUE, activatedPricePlan.getIsActive());
    }

    @Test
    void shouldThrowWhenPricePlanDoesNotExist() {
        UUID pricePlanId = UUID.randomUUID();

        when(pricePlanPortOut.findById(pricePlanId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> pricePlanUseCase.getPricePlanById(pricePlanId));
    }

    private PricePlan validVisitorPricePlan() {
        PricePlan pricePlan = new PricePlan();
        pricePlan.setOrganizationId(ORGANIZATION_ID);
        pricePlan.setCode(" VISITOR-2027 ");
        pricePlan.setName(" Bang gia vang lai 2027 ");
        pricePlan.setDescription("Visitor price plan");
        pricePlan.setAppliesTo(PricePlanAppliesTo.VISITOR);
        pricePlan.setEffectiveFrom(LocalDate.of(2027, 1, 1));
        pricePlan.setEffectiveTo(LocalDate.of(2027, 12, 31));
        return pricePlan;
    }

    @Test
    void activeContentCannotBeEditedEvenWithoutUsage() {
        UUID id = UUID.randomUUID();
        PricePlan existing = new PricePlan();
        existing.setPricePlanId(id);
        existing.setOrganizationId(ORGANIZATION_ID);
        existing.setIsActive(true);
        when(pricePlanPortOut.findById(id)).thenReturn(Optional.of(existing));

        assertThrows(com.ban.vehicle_management.shared.exception.ConflictException.class,
                () -> pricePlanUseCase.updatePricePlan(id, new PricePlan()));

        verify(currentAccountPortIn).requirePermission("PRICE_PLAN_UPDATE_ALL");
        verify(pricePlanPortOut).findByIdForUpdate(id);
        verify(pricePlanPortOut, never()).save(any(PricePlan.class));
    }

    @Test
    void draftPlanRemainsEditable() {
        UUID id = UUID.randomUUID();
        PricePlan existing = validVisitorPricePlan();
        existing.setPricePlanId(id);
        existing.setLifecycleStatus(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.DRAFT);
        PricePlan edit = validVisitorPricePlan();
        edit.setName("Updated draft plan");
        when(pricePlanPortOut.findById(id)).thenReturn(Optional.of(existing));
        when(pricePlanPortOut.save(any(PricePlan.class))).thenAnswer(invocation -> invocation.getArgument(0));
        PricePlan result = pricePlanUseCase.updatePricePlan(id, edit);
        assertEquals("Updated draft plan", result.getName());
        assertEquals(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.DRAFT, result.getLifecycleStatus());
    }

    @Test
    void updateUsesStateReloadedAfterScopeLockInsteadOfAnEarlierDraft() {
        UUID id = UUID.randomUUID();
        PricePlan active = validVisitorPricePlan();
        active.setPricePlanId(id);
        active.setLifecycleStatus(com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus.ACTIVE);
        org.mockito.Mockito.doReturn(Optional.of(ORGANIZATION_ID)).when(pricePlanPortOut).findOrganizationIdById(id);
        org.mockito.Mockito.doReturn(Optional.of(active)).when(pricePlanPortOut).findByIdForUpdate(id);
        org.mockito.Mockito.clearInvocations(pricePlanPortOut, catalogAccessGuard);
        assertThrows(ConflictException.class, () -> pricePlanUseCase.updatePricePlan(id, validVisitorPricePlan()));
        verify(pricePlanPortOut, never()).findById(id);
        verify(pricePlanPortOut, never()).save(any(PricePlan.class));
        var order = org.mockito.Mockito.inOrder(catalogAccessGuard, pricePlanPortOut);
        order.verify(catalogAccessGuard).ensureWritable(ORGANIZATION_ID);
        order.verify(pricePlanPortOut).findByIdForUpdate(id);
    }
}
