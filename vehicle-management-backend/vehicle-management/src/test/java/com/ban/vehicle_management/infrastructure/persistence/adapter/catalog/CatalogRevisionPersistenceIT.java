package com.ban.vehicle_management.infrastructure.persistence.adapter.catalog;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.voucher.authorization.VoucherAccessGuard;
import com.ban.vehicle_management.application.catalog.revision.port.in.CatalogRevisionPortIn;
import com.ban.vehicle_management.application.catalog.revision.model.command.*;
import com.ban.vehicle_management.application.catalog.revision.model.result.CatalogRevisionResult;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import jakarta.persistence.EntityManager;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CatalogRevisionPersistenceIT extends PostgresIntegrationTestSupport {
    @Autowired CatalogRevisionPortIn revisions;
    @Autowired com.ban.vehicle_management.application.catalog.cardtype.port.in.CardTypePortIn cardTypes;
    @Autowired PartnerCatalogSeedPersistenceAdapter seed;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    @MockitoBean CurrentAccountPortIn account;
    @MockitoBean CatalogAccessGuard catalogGuard;
    @MockitoBean VoucherAccessGuard voucherGuard;
    @MockitoBean NotificationPortIn notifications;

    @BeforeEach void permissions() {
        UUID actor = jdbc.queryForObject("select account_id from iam.accounts limit 1", UUID.class);
        when(account.getCurrentAccountIdOrThrow()).thenReturn(actor);
        when(account.hasPermission(anyString())).thenReturn(true);
    }

    @ParameterizedTest @EnumSource(CatalogRevisionKind.class)
    void sourceStaysLiveUntilLatestProposalIsPublished(CatalogRevisionKind kind) {
        Fixture fixture = fixture(kind);
        String table = kind.targetTable(); String column = kind == CatalogRevisionKind.PRICE_RULE ? "rule_name" : "name";
        String original = value(table, column, fixture.sourceId());
        CatalogRevisionResult draft = revisions.create(kind, fixture.sourceId(), fixture.lotId());
        assertEquals("DRAFT", draft.state());
        assertEquals(draft.revisionId(), revisions.create(kind, fixture.sourceId(), fixture.lotId()).revisionId());
        String field = kind == CatalogRevisionKind.PRICE_RULE ? "ruleName" : "name";
        draft = revisions.save(kind, draft.revisionId(), draft.parkingLotId(), new UpdateCatalogRevisionCommand(draft.revision(), Map.of(field, "Replacement configuration")));
        assertEquals(original, value(table, column, fixture.sourceId()));
        draft = revisions.transition(kind, draft.revisionId(), draft.parkingLotId(), "submit", new ReviewCatalogRevisionCommand(draft.revision(), null));
        assertEquals("PENDING", draft.state());
        assertEquals(original, value(table, column, fixture.sourceId()));
        var published = revisions.transition(kind, draft.revisionId(), draft.parkingLotId(), "publish", new ReviewCatalogRevisionCommand(draft.revision(), null));
        entityManager.flush(); entityManager.clear();
        assertEquals("PUBLISHED", published.state());
        assertEquals("Replacement configuration", value(table, column, published.publishedId()));
        if (kind == CatalogRevisionKind.PRICE_RULE) {
            assertNotEquals(fixture.sourceId(), published.publishedId());
            assertEquals(original, value(table, column, fixture.sourceId()));
            assertEquals("INACTIVE", value(table, "lifecycle_status", fixture.sourceId()));
            assertEquals("ACTIVE", value(table, "lifecycle_status", published.publishedId()));
        } else assertEquals(fixture.sourceId(), published.publishedId());
        assertEquals("APPROVED", jdbc.queryForObject("select status from operations.approval_requests where approval_request_id=?", String.class, draft.revisionId()));
        assertFalse(revisions.get(kind, draft.revisionId()).originalFields().isEmpty());
    }

    @Test void pendingEditPersistsNewRevisionAndRejectsOldReview() {
        Fixture f = fixture(CatalogRevisionKind.CARD_TYPE);
        var draft = revisions.create(CatalogRevisionKind.CARD_TYPE, f.sourceId(), null);
        var pending = revisions.transition(draft.kind(), draft.revisionId(), null, "submit", new ReviewCatalogRevisionCommand(draft.revision(), null));
        var newest = revisions.save(pending.kind(), pending.revisionId(), null, new UpdateCatalogRevisionCommand(pending.revision(), Map.of("description", "Latest review content")));
        assertEquals("PENDING", newest.state()); assertTrue(newest.revision() > pending.revision());
        assertThrows(ConflictException.class, () -> revisions.transition(pending.kind(), pending.revisionId(), null, "publish", new ReviewCatalogRevisionCommand(pending.revision(), null)));
        assertNotEquals("Latest review content", value("card_types", "description", f.sourceId()));
    }

    @Test void externallyChangedSourceCannotBeOverwrittenByOldDraft() {
        Fixture f = fixture(CatalogRevisionKind.CARD_TYPE);
        var draft = revisions.create(CatalogRevisionKind.CARD_TYPE, f.sourceId(), null);
        var pending = revisions.transition(draft.kind(), draft.revisionId(), null, "submit", new ReviewCatalogRevisionCommand(draft.revision(), null));
        entityManager.flush(); entityManager.clear();
        jdbc.update("update catalog.card_types set description='Concurrent source change' where card_type_id=?", f.sourceId());
        assertThrows(ConflictException.class, () -> revisions.transition(pending.kind(), pending.revisionId(), null, "publish", new ReviewCatalogRevisionCommand(pending.revision(), null)));
        assertEquals("Concurrent source change", value("card_types", "description", f.sourceId()));
    }

    @Test void rejectedProposalLeavesOriginalActive() {
        Fixture f = fixture(CatalogRevisionKind.VOUCHER);
        var draft = revisions.create(CatalogRevisionKind.VOUCHER, f.sourceId(), f.lotId());
        var pending = revisions.transition(draft.kind(), draft.revisionId(), draft.parkingLotId(), "submit", new ReviewCatalogRevisionCommand(draft.revision(), null));
        var rejected = revisions.transition(pending.kind(), pending.revisionId(), pending.parkingLotId(), "reject", new ReviewCatalogRevisionCommand(pending.revision(), "Review changes"));
        assertEquals("REJECTED", rejected.state());
        assertEquals("ACTIVE", value("vouchers", "status", f.sourceId()));
        assertNotEquals(draft.revisionId(), revisions.create(draft.kind(), f.sourceId(), f.lotId()).revisionId());
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedReplacementPublicationRollsBackOldRuleDeactivation() {
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        Fixture f = transaction.execute(status -> fixture(CatalogRevisionKind.PRICE_RULE));
        var draft = revisions.create(CatalogRevisionKind.PRICE_RULE, f.sourceId(), f.lotId());
        var invalidForVisitor = revisions.save(draft.kind(), draft.revisionId(), draft.parkingLotId(),
                new UpdateCatalogRevisionCommand(draft.revision(), Map.of("unit", "MONTH")));
        var pending = revisions.transition(draft.kind(), draft.revisionId(), draft.parkingLotId(), "submit",
                new ReviewCatalogRevisionCommand(invalidForVisitor.revision(), null));
        assertThrows(com.ban.vehicle_management.shared.exception.BadRequestException.class,
                () -> revisions.transition(pending.kind(), pending.revisionId(), pending.parkingLotId(), "publish",
                        new ReviewCatalogRevisionCommand(pending.revision(), null)));
        assertEquals("ACTIVE", value("price_rules", "lifecycle_status", f.sourceId()));
        assertEquals("TURN", value("price_rules", "unit", f.sourceId()));
        assertEquals(1L, jdbc.queryForObject("select count(*) from catalog.price_rules where parking_lot_id=?", Long.class, f.lotId()));
        assertEquals("PENDING", revisions.get(pending.kind(), pending.revisionId()).state());
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void simultaneousCloneRequestsResumeOneOpenDraft() throws Exception {
        Fixture f = fixture(CatalogRevisionKind.CARD_TYPE);
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<UUID> clone = () -> {
                start.await();
                return revisions.create(CatalogRevisionKind.CARD_TYPE, f.sourceId(), null).revisionId();
            };
            var first = executor.submit(clone); var second = executor.submit(clone);
            start.countDown();
            assertEquals(first.get(30, java.util.concurrent.TimeUnit.SECONDS), second.get(30, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertEquals(1L, jdbc.queryForObject("select count(*) from operations.approval_requests where request_type='CATALOG_CONFIGURATION_REVISION' and target_id=? and status='PENDING'", Long.class, f.sourceId()));
        assertTrue(jdbc.queryForObject("select is_active from catalog.card_types where card_type_id=?", Boolean.class, f.sourceId()));
    }

    @Test
    void reservedCardsPreventTypeDeactivation() {
        Fixture type = fixture(CatalogRevisionKind.CARD_TYPE);
        UUID lot = fixture(CatalogRevisionKind.PRICE_RULE).lotId();
        UUID cardId = UUID.randomUUID();
        jdbc.update("insert into access_control.cards(card_id,card_number,uid,card_type_id,parking_lot_id,status) values (?,?,?,?,?,'RESERVED')",
                cardId, "TEST_" + cardId, cardId.toString(), type.sourceId(), lot);
        assertThrows(ConflictException.class, () -> cardTypes.deleteCardType(type.sourceId()));
        assertTrue(jdbc.queryForObject("select is_active from catalog.card_types where card_type_id=?", Boolean.class, type.sourceId()));
    }

    @Test
    void deactivationPreservesTheForeignKeyOfRetiredCards() {
        Fixture type = fixture(CatalogRevisionKind.CARD_TYPE);
        UUID lot = fixture(CatalogRevisionKind.PRICE_RULE).lotId();
        UUID cardId = UUID.randomUUID();
        jdbc.update("insert into access_control.cards(card_id,card_number,uid,card_type_id,parking_lot_id,status) values (?,?,?,?,?,'RETIRED')",
                cardId, "TEST_" + cardId, cardId.toString(), type.sourceId(), lot);
        cardTypes.deleteCardType(type.sourceId());
        entityManager.flush(); entityManager.clear();
        assertFalse(jdbc.queryForObject("select is_active from catalog.card_types where card_type_id=?", Boolean.class, type.sourceId()));
        assertEquals(type.sourceId(), jdbc.queryForObject("select card_type_id from access_control.cards where card_id=?", UUID.class, cardId));
    }

    @Test
    void seededCardTypeGrantsMatchInternalStaffResponsibilities() {
        var grants = jdbc.queryForList("""
                select r.code || ':' || p.permission_code from iam.role_permissions rp
                join iam.roles r on r.role_id=rp.role_id
                join iam.permissions p on p.permission_id=rp.permission_id
                where rp.is_active=true and r.code in ('SYSTEM_ADMIN','PARTNER_ADMIN','PARKING_MANAGER','EMPLOYEE')
                  and p.permission_code like 'CARD_TYPE_%'
                """, String.class);
        assertEquals(Set.of("PARTNER_ADMIN:CARD_TYPE_CREATE_ALL", "PARTNER_ADMIN:CARD_TYPE_READ_ALL",
                "PARTNER_ADMIN:CARD_TYPE_UPDATE_ALL", "PARTNER_ADMIN:CARD_TYPE_DELETE_ALL",
                "PARKING_MANAGER:CARD_TYPE_READ_ALL", "EMPLOYEE:CARD_TYPE_READ_ALL"), new HashSet<>(grants));
    }

    private Fixture fixture(CatalogRevisionKind kind) {
        if (kind == CatalogRevisionKind.CARD_TYPE) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into catalog.card_types(card_type_id,code,name,is_active,is_return_required) values (?,?, 'Revision card',true,true)", id, "REV_" + id.toString().substring(0, 8));
            return new Fixture(id, null);
        }
        UUID org = UUID.randomUUID(); UUID lot = UUID.randomUUID();
        jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?, 'Revision test','ACTIVE')", org, "REV_" + org);
        seed.copySharedCatalog(org);
        jdbc.update("insert into parking.parking_lots(parking_lot_id,organization_id,code,name,total_capacity,status) values (?,?,?,'Revision lot',10,'SETUP')", lot, org, "REV_" + lot.toString().substring(0, 8));
        jdbc.update("update catalog.price_plans set lifecycle_status='ACTIVE',is_active=true,effective_from=current_date-1,effective_to=null where organization_id=?", org);
        jdbc.update("update catalog.vehicle_types set lifecycle_status='ACTIVE',is_active=true where organization_id=?", org);
        jdbc.update("update catalog.ticket_types set status='ACTIVE' where organization_id=?", org);
        if (kind == CatalogRevisionKind.VOUCHER) {
            UUID id = UUID.randomUUID();
            jdbc.update("""
                    insert into catalog.vouchers(voucher_id,scope_type,organization_id,parking_lot_id,code,name,discount_type,discount_value,minimum_subscription_amount,max_redemptions_per_customer,valid_from,status)
                    values (?,'PARKING_LOT',?,?,?,'Revision voucher','PERCENTAGE',10,0,1,now()-interval '1 day','ACTIVE')
                    """, id, org, lot, "REV_" + id.toString().substring(0, 8));
            return new Fixture(id, lot);
        }
        if (kind == CatalogRevisionKind.PRICE_RULE) {
            UUID id = UUID.randomUUID();
            jdbc.update("""
                    insert into catalog.price_rules(price_rule_id,organization_id,parking_lot_id,price_plan_id,vehicle_type_id,ticket_type_id,rule_name,base_price,unit,lost_card_fee,priority,is_active,lifecycle_status,time_from,time_to)
                    values (?,?,?,?,?,?,'Original rule',1000,'TURN',50000,1,true,'ACTIVE','00:00:00','23:59:59')
                    """, id, org, lot, id("price_plans", org, "VISITOR-2026"), id("vehicle_types", org, "BICYCLE"), id("ticket_types", org, "DAILY"));
            return new Fixture(id, lot);
        }
        String code = kind == CatalogRevisionKind.PRICE_PLAN ? "VISITOR-2026" : kind == CatalogRevisionKind.TICKET_TYPE ? "MONTHLY" : "BICYCLE";
        return new Fixture(id(kind.targetTable(), org, code), null);
    }
    private UUID id(String table, UUID org, String code) {
        return jdbc.queryForObject("select " + idColumn(table) + " from catalog." + table + " where organization_id=? and code=?", UUID.class, org, code);
    }
    private String value(String table, String column, UUID id) {
        return jdbc.queryForObject("select " + column + " from catalog." + table + " where " + idColumn(table) + "=?", String.class, id);
    }
    private String idColumn(String table) {
        return switch (table) {
            case "price_plans" -> "price_plan_id"; case "price_rules" -> "price_rule_id"; case "ticket_types" -> "ticket_type_id";
            case "vehicle_types" -> "vehicle_type_id"; case "vouchers" -> "voucher_id"; case "card_types" -> "card_type_id";
            default -> throw new IllegalArgumentException(table);
        };
    }
    private record Fixture(UUID sourceId, UUID lotId) {}
}
