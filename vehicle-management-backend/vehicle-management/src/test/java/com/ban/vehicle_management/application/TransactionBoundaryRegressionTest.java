package com.ban.vehicle_management.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.card.usecase.CardUseCaseImpl;
import com.ban.vehicle_management.application.accesscontrol.subscription.port.out.SubscriptionPortOut;
import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.catalog.seed.port.out.PartnerCatalogSeedPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.AccountAccessInvalidationPortIn;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.authorization.OrganizationAccessGuard;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.iam.organization.usecase.OrganizationUseCaseImpl;
import com.ban.vehicle_management.application.iam.role.port.out.RolePortOut;
import com.ban.vehicle_management.application.iam.role.usecase.RoleUseCaseImpl;
import com.ban.vehicle_management.application.parking.parkinglevel.port.out.ParkingLevelPortOut;
import com.ban.vehicle_management.application.parking.parkinglot.port.out.ParkingLotPortOut;
import com.ban.vehicle_management.application.parking.parkingspace.port.out.ParkingSpacePortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.port.out.ParkingSpaceAllocationPortOut;
import com.ban.vehicle_management.application.parking.parkingspaceallocation.usecase.ParkingSpaceAllocationUseCaseImpl;
import com.ban.vehicle_management.application.parking.zone.port.out.ZonePortOut;
import com.ban.vehicle_management.domain.accesscontrol.subscription.model.Subscription;
import com.ban.vehicle_management.domain.iam.organization.policy.OrganizationPolicy;
import com.ban.vehicle_management.domain.iam.role.model.Role;
import com.ban.vehicle_management.domain.parking.parkinglevel.model.ParkingLevel;
import com.ban.vehicle_management.domain.parking.parkinglot.model.ParkingLot;
import com.ban.vehicle_management.domain.parking.parkingspace.model.ParkingSpace;
import com.ban.vehicle_management.domain.parking.parkingspaceallocation.model.ParkingSpaceAllocation;
import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class TransactionBoundaryRegressionTest {

    @Mock private RolePortOut rolePortOut;
    @Mock private AccountAccessInvalidationPortIn invalidationPortIn;
    @Mock private CurrentAccountPortIn currentAccountPortIn;
    @Mock private OrganizationPortOut organizationPortOut;
    @Mock private OrganizationAccessGuard organizationAccessGuard;
    @Mock private OrganizationPolicy organizationPolicy;
    @Mock private PartnerCatalogSeedPortOut partnerCatalogSeedPortOut;
    @Mock private ParkingSpaceAllocationPortOut allocationPortOut;
    @Mock private ParkingSpacePortOut parkingSpacePortOut;
    @Mock private ZonePortOut zonePortOut;
    @Mock private ParkingLevelPortOut parkingLevelPortOut;
    @Mock private ParkingLotPortOut parkingLotPortOut;
    @Mock private SubscriptionPortOut subscriptionPortOut;
    @Mock private AuditLogPortOut auditLogPortOut;

    @InjectMocks private RoleUseCaseImpl roles;
    @InjectMocks private OrganizationUseCaseImpl organizations;
    @InjectMocks private ParkingSpaceAllocationUseCaseImpl allocations;
    @InjectMocks private CardUseCaseImpl cards;

    private final RecordingTransactionManager transactions = new RecordingTransactionManager();

    @Test
    void orderedRoleQueryRunsInsideReadOnlyTransaction() {
        Role later = new Role();
        later.setCode("B");
        Role first = new Role();
        first.setCode("A");
        when(rolePortOut.findAll(true, null, null)).thenAnswer(invocation -> {
            assertTransaction(true);
            return List.of(later, first);
        });

        List<Role> result = proxied(roles, RoleUseCaseImpl.class).getActiveRolesOrderedByCode();

        assertEquals(List.of(first, later), result);
        assertCommittedAndCleanedUp();
    }

    @Test
    void managerScopeQueryRunsInsideReadOnlyTransaction() {
        UUID organizationId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        when(organizationPortOut.allParkingLotsBelongToOrganization(organizationId, Set.of(lotId)))
                .thenReturn(true);
        when(organizationPortOut.findActiveParkingManagerAccountIdsByParkingLotId(lotId))
                .thenAnswer(invocation -> {
                    assertTransaction(true);
                    return Set.of(UUID.randomUUID());
                });

        var result = proxied(organizations, OrganizationUseCaseImpl.class)
                .getAssignedParkingManagerScope(organizationId, lotId);

        assertNotNull(result);
        assertCommittedAndCleanedUp();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void spaceQueryRunsBothBranchesInsideReadOnlyTransaction(boolean activeOnly) {
        UUID lotId = UUID.randomUUID();
        UUID levelId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        UUID spaceId = UUID.randomUUID();
        ParkingSpace space = new ParkingSpace();
        space.setZoneId(zoneId);
        Zone zone = new Zone();
        zone.setParkingLevelId(levelId);
        zone.setParkingLotId(lotId);
        ParkingLevel level = new ParkingLevel();
        level.setParkingLotId(lotId);
        when(parkingSpacePortOut.findById(spaceId)).thenReturn(Optional.of(space));
        when(zonePortOut.findById(zoneId)).thenReturn(Optional.of(zone));
        when(parkingLevelPortOut.findById(levelId)).thenReturn(Optional.of(level));
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(new ParkingLot()));
        LocalDate date = activeOnly ? LocalDate.of(2026, 12, 22) : null;
        List<ParkingSpaceAllocation> expected = List.of(new ParkingSpaceAllocation());
        if (activeOnly) {
            when(allocationPortOut.findActiveAllocationsForSpaceOnDate(spaceId, date))
                    .thenAnswer(invocation -> { assertTransaction(true); return expected; });
        } else {
            when(allocationPortOut.findByParkingSpaceId(spaceId))
                    .thenAnswer(invocation -> { assertTransaction(true); return expected; });
        }

        var result = proxied(allocations, ParkingSpaceAllocationUseCaseImpl.class)
                .findAllocationsForSpace(spaceId, date);

        assertSame(expected, result);
        assertCommittedAndCleanedUp();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void subscriptionQueryRunsBothBranchesInsideReadOnlyTransaction(boolean activeOnly) {
        UUID subscriptionId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        Subscription subscription = new Subscription();
        subscription.setParkingLotId(lotId);
        when(subscriptionPortOut.findById(subscriptionId)).thenReturn(Optional.of(subscription));
        when(parkingLotPortOut.findById(lotId)).thenReturn(Optional.of(new ParkingLot()));
        List<ParkingSpaceAllocation> expected = List.of(new ParkingSpaceAllocation());
        if (activeOnly) {
            when(allocationPortOut.findActiveAllocationsBySubscription(subscriptionId))
                    .thenAnswer(invocation -> { assertTransaction(true); return expected; });
        } else {
            when(allocationPortOut.findBySubscriptionId(subscriptionId))
                    .thenAnswer(invocation -> { assertTransaction(true); return expected; });
        }

        var result = proxied(allocations, ParkingSpaceAllocationUseCaseImpl.class)
                .findAllocationsForSubscription(subscriptionId, activeOnly);

        assertSame(expected, result);
        assertCommittedAndCleanedUp();
    }

    @Test
    void legacyCardIssuanceStartsWriteTransactionAndRollsBackOnFailure() {
        IllegalStateException failure = new IllegalStateException("Simulated issuance failure");
        doAnswer(invocation -> {
            assertTransaction(false);
            throw failure;
        }).when(currentAccountPortIn).requirePermission("CARD_CREATE_ALL");
        CardUseCaseImpl proxy = proxied(cards, CardUseCaseImpl.class);
        UUID cardTypeId = UUID.randomUUID();

        IllegalStateException actual = assertThrows(IllegalStateException.class,
                () -> proxy.createCards(cardTypeId, 1));

        assertSame(failure, actual);
        assertEquals(1, transactions.rollbacks);
        assertEquals(0, transactions.commits);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertFalse(TransactionSynchronizationManager.isSynchronizationActive());
    }

    private static void assertTransaction(boolean readOnly) {
        assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                "The public entry point must establish a transaction before calling output ports");
        assertEquals(readOnly, TransactionSynchronizationManager.isCurrentTransactionReadOnly());
    }

    private void assertCommittedAndCleanedUp() {
        assertEquals(1, transactions.commits);
        assertEquals(0, transactions.rollbacks);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertFalse(TransactionSynchronizationManager.isSynchronizationActive());
    }

    private <T> T proxied(T target, Class<T> targetType) {
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        return targetType.cast(factory.getProxy());
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager {
        private int commits;
        private int rollbacks;

        @Override
        protected Object doGetTransaction() { return new Object(); }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) { }

        @Override
        protected void doCommit(DefaultTransactionStatus status) { commits++; }

        @Override
        protected void doRollback(DefaultTransactionStatus status) { rollbacks++; }
    }
}
