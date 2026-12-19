package com.ban.vehicle_management.application.catalog.revision.usecase;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import com.ban.vehicle_management.application.catalog.revision.service.CatalogRevisionCatalogService;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRuleScope;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class CatalogRevisionCatalogServiceTest {
    @Mock CurrentAccountPortIn account;
    @Mock CatalogAccessGuard catalogGuard;
    @Mock PriceRulePortOut priceRuleOut;
    @Mock PricePlanPortOut pricePlanOut;
    @InjectMocks CatalogRevisionCatalogService service;

    @ParameterizedTest @EnumSource(CatalogRevisionKind.class)
    void actionPermissionRequiredEvenWithPublicationScope(CatalogRevisionKind kind) {
        when(account.hasPermission(kind.updatePermission())).thenReturn(false);
        assertFalse(service.canWrite(kind)); assertFalse(service.canPublish(kind));
    }
    @Test void assignedPermissionAllowsRuleEditsButCannotPublish() {
        Set<String> permissions = Set.of("PRICE_RULE_UPDATE_ALL", "VEHICLE_TYPE_UPDATE_ALL", "PARKING_SCOPE_ASSIGNED");
        when(account.hasPermission(anyString())).thenAnswer(call -> permissions.contains(call.getArgument(0)));
        assertTrue(service.canWrite(CatalogRevisionKind.PRICE_RULE));
        assertTrue(service.canWrite(CatalogRevisionKind.VEHICLE_TYPE));
        assertFalse(service.canPublish(CatalogRevisionKind.PRICE_RULE));
        assertFalse(service.canPublish(CatalogRevisionKind.VEHICLE_TYPE));
        assertThrows(AccessDeniedException.class, () -> service.requirePublisher(CatalogRevisionKind.PRICE_RULE, UUID.randomUUID(), UUID.randomUUID()));
    }
    @Test void partnerPublicationUsesEffectivePermissionCodes() {
        Set<String> permissions = Set.of("PRICE_RULE_UPDATE_ALL", "PARKING_SCOPE_PARTNER");
        when(account.hasPermission(anyString())).thenAnswer(call -> permissions.contains(call.getArgument(0)));
        assertTrue(service.canPublish(CatalogRevisionKind.PRICE_RULE));
        assertFalse(service.canPublish(CatalogRevisionKind.TICKET_TYPE));
    }

    @Test void cardTypeChangesRequirePartnerScopeEvenWithAnUpdateGrant() {
        when(account.hasPermission("CARD_TYPE_UPDATE_ALL")).thenReturn(true);
        assertFalse(service.canWrite(CatalogRevisionKind.CARD_TYPE));
        assertFalse(service.canPublish(CatalogRevisionKind.CARD_TYPE));
        when(account.hasPermission("PARKING_SCOPE_PARTNER")).thenReturn(true);
        assertTrue(service.canWrite(CatalogRevisionKind.CARD_TYPE));
        assertTrue(service.canPublish(CatalogRevisionKind.CARD_TYPE));
    }
    @Test void deniedSourceScopeStopsBeforeLoadingOrLockingRow() {
        UUID id = UUID.randomUUID(), organization = UUID.randomUUID(), lot = UUID.randomUUID();
        when(priceRuleOut.findScopeById(id)).thenReturn(Optional.of(new PriceRuleScope(organization, lot)));
        doThrow(new AccessDeniedException("Outside assigned scope")).when(catalogGuard).ensureWritable(organization, lot);
        assertThrows(AccessDeniedException.class, () -> service.load(CatalogRevisionKind.PRICE_RULE, id, lot, true));
        verify(priceRuleOut, never()).findByIdForUpdate(any());
        verify(account).requirePermission("PRICE_RULE_READ_ALL");
        verify(account).requirePermission("PRICE_RULE_UPDATE_ALL");
    }
    @Test void readDeniedBeforeAnyTargetLookup() {
        UUID id = UUID.randomUUID();
        doThrow(new AccessDeniedException("No permission")).when(account).requirePermission("PRICE_PLAN_READ_ALL");
        assertThrows(AccessDeniedException.class, () -> service.load(CatalogRevisionKind.PRICE_PLAN, id, null, true));
        verifyNoInteractions(pricePlanOut, catalogGuard);
    }
}
