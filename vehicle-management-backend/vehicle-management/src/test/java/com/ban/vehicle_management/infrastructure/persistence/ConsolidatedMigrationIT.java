package com.ban.vehicle_management.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.junit.jupiter.api.parallel.Isolated;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Verifies the new installation without changing application mappings or business rules. */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Isolated("Migration contracts require pristine seed data, independent of committed fixtures in other integration tests")
class ConsolidatedMigrationIT {
    // Keep the current head in sync with intentional migrations; historical checkpoints below stay fixed.
    private static final int CURRENT_MIGRATION_COUNT = 47;
    private static final String CURRENT_MIGRATION_VERSION = "20261222143000";
    // This suite asserts exact installation contents; the shared application-test
    // container can legitimately contain committed concurrency-test fixtures.
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse(System.getenv().getOrDefault("POSTGRES_SPATIAL_TEST_IMAGE",
                    "vehicle-management/postgres-pgvector-postgis:17")).asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("migration_contract_test")
            .withUsername("migration_test_owner")
            .withPassword("migration_test_password");
    static { POSTGRES.start(); }

    @DynamicPropertySource
    static void pristineDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.hikari.minimum-idle", () -> 0);
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> 4);
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;
    @Autowired Environment environment;

    @Test
    void installsAndUpgradesBaselineConfirmationAndShiftMigrations() {
        flyway.validate();
        assertEquals(CURRENT_MIGRATION_COUNT, flyway.info().applied().length);
        assertEquals(CURRENT_MIGRATION_VERSION, flyway.info().current().getVersion().toString());
        assertEquals(0, flyway.info().pending().length);
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertEquals("Asia/Ho_Chi_Minh", jdbc.queryForObject("SHOW timezone", String.class));
        assertEquals(32, jdbc.queryForObject("""
                SELECT character_maximum_length FROM information_schema.columns
                WHERE table_schema='ai' AND table_name='ai_tool_calls' AND column_name='status'
                """, Integer.class));
        assertEquals(List.of(
                "gemini-3.6-flash:ACTIVE:100",
                "gemini-3.1-flash-lite:FALLBACK:0",
                "gemini-3.5-flash-lite:FALLBACK:0",
                "gemini-3-flash-preview:FALLBACK:0",
                "gemini-3.5-flash:FALLBACK:0",
                "gemini-2.5-flash-lite:FALLBACK:0",
                "gemini-2.5-flash:FALLBACK:0"
        ), jdbc.queryForList("""
                SELECT concat(model_id, ':', status, ':', rollout_percentage)
                FROM ai.ai_model_configurations
                WHERE provider = 'GEMINI' AND use_case = 'SUPPORT_CHAT'
                ORDER BY priority
                """, String.class));
        var toolCallId = java.util.UUID.randomUUID();
        try {
            jdbc.update("INSERT INTO ai.ai_tool_calls(tool_call_id,tool_name,status,tool_type) VALUES (?,?,?,?)",
                    toolCallId, "create_support_ticket", "AWAITING_CONFIRMATION", "WRITE");
            assertEquals("AWAITING_CONFIRMATION", jdbc.queryForObject(
                    "SELECT status FROM ai.ai_tool_calls WHERE tool_call_id=?", String.class, toolCallId));
        } finally {
            jdbc.update("DELETE FROM ai.ai_tool_calls WHERE tool_call_id=?", toolCallId);
        }
        verifyUpgradeFromExistingBaseline();
    }
    private void verifyUpgradeFromExistingBaseline() {
        withIsolatedDatabase((url, baselineJdbc) -> {
            Flyway baseline = migrationsFor(url, "20261206110000");
            assertEquals(29, baseline.migrate().migrationsExecuted);
            Map<String, Integer> checksums = java.util.Arrays.stream(baseline.info().applied())
                    .collect(java.util.stream.Collectors.toMap(
                            info -> info.getVersion().toString(), info -> info.getChecksum()));
            Flyway upgrade = migrationsFor(url, null);
            assertEquals(CURRENT_MIGRATION_COUNT - 29, upgrade.migrate().migrationsExecuted);
            upgrade.validate();
            assertEquals(CURRENT_MIGRATION_COUNT, upgrade.info().applied().length);
            assertEquals(CURRENT_MIGRATION_VERSION, upgrade.info().current().getVersion().toString());
            assertEquals(0, upgrade.info().pending().length);
            assertEquals(0, upgrade.migrate().migrationsExecuted);
            java.util.Arrays.stream(upgrade.info().applied())
                    .filter(info -> checksums.containsKey(info.getVersion().toString()))
                    .forEach(info -> assertEquals(checksums.get(info.getVersion().toString()), info.getChecksum()));
        });
    }

    @Test
    void preservesTheHistoricalAuthorizationMatrixWhileFixingDisplayNames() {
        withIsolatedDatabase((url, historicalJdbc) -> {
            // Freeze the historical matrix before the explicit card-type scope change.
            Flyway historical = migrationsFor(url, "20261218130000");
            assertEquals(42, historical.migrate().migrationsExecuted);
            // Fingerprint captured from a clean replay of all 169 pre-consolidation migrations.
            assertEquals("d952dab077b14522f8b710c4fbce980f", historicalJdbc.queryForObject("""
                    SELECT md5(string_agg(r.code || ':' || p.permission_code || ':' || rp.is_active::text,
                        E'\n' ORDER BY r.code, p.permission_code))
                    FROM iam.role_permissions rp
                    JOIN iam.roles r USING(role_id)
                    JOIN iam.permissions p USING(permission_id)
                    """, String.class));
            assertEquals(252, historicalJdbc.queryForObject("SELECT count(*) FROM iam.permissions", Integer.class));
            assertEquals(514, historicalJdbc.queryForObject("SELECT count(*) FROM iam.role_permissions", Integer.class));
            List<String> unrelatedGrants = nonCardTypeGrants(historicalJdbc);
            var permissionNames = historicalJdbc.queryForList(
                    "SELECT permission_code, name FROM iam.permissions ORDER BY permission_code");

            Flyway upgrade = migrationsFor(url, null);
            assertEquals(CURRENT_MIGRATION_COUNT - 42, upgrade.migrate().migrationsExecuted);
            upgrade.validate();
            assertEquals(unrelatedGrants, nonCardTypeGrants(historicalJdbc));
            assertEquals(permissionNames, historicalJdbc.queryForList(
                    "SELECT permission_code, name FROM iam.permissions ORDER BY permission_code"));
            assertEquals(List.of(
                    "EMPLOYEE:CARD_TYPE_READ_ALL:true",
                    "PARKING_MANAGER:CARD_TYPE_CREATE_ALL:false",
                    "PARKING_MANAGER:CARD_TYPE_DELETE_ALL:false",
                    "PARKING_MANAGER:CARD_TYPE_READ_ALL:true",
                    "PARKING_MANAGER:CARD_TYPE_UPDATE_ALL:false",
                    "PARTNER_ADMIN:CARD_TYPE_CREATE_ALL:true",
                    "PARTNER_ADMIN:CARD_TYPE_DELETE_ALL:true",
                    "PARTNER_ADMIN:CARD_TYPE_READ_ALL:true",
                    "PARTNER_ADMIN:CARD_TYPE_UPDATE_ALL:true",
                    "SYSTEM_ADMIN:CARD_TYPE_READ_ALL:false"
            ), historicalJdbc.queryForList("""
                    SELECT r.code || ':' || p.permission_code || ':' || rp.is_active::text
                    FROM iam.role_permissions rp
                    JOIN iam.roles r USING(role_id)
                    JOIN iam.permissions p USING(permission_id)
                    WHERE left(p.permission_code, 10) = 'CARD_TYPE_'
                    ORDER BY r.code, p.permission_code
                    """, String.class));
        });
        assertEquals(252, count("iam.permissions"));
        assertEquals(517, count("iam.role_permissions"));
        assertEquals(23, jdbc.queryForObject("""
                SELECT count(*) FROM iam.permissions
                WHERE left(permission_code, 7) = 'WALLET_'
                """, Integer.class));
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM iam.permissions
                WHERE btrim(name) = '' OR name = permission_code OR name ~ '^[A-Z][A-Z0-9_]+$'
                """, Integer.class));
        assertEquals("Xem ví của mình", jdbc.queryForObject("""
                SELECT name FROM iam.permissions WHERE permission_code = 'WALLET_READ_OWN'
                """, String.class));
    }

    @Test
    void retainsOnlyBootstrapAccountsAndTheInternalCatalogTemplates() {
        assertEquals(2, count("iam.accounts"));
        assertEquals(1, count("people.user_profiles"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM iam.accounts a JOIN iam.roles r USING(role_id)
                WHERE a.email = 'vehiclemanagement.noreply@gmail.com'
                  AND a.keycloak_user_id = '54fd8e18-9f9d-4d93-8f63-f4f0374da001'
                  AND a.status = 'ACTIVE' AND r.code = 'SYSTEM_ADMIN'
                """, Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM iam.accounts WHERE username='SYSTEM'", Integer.class));
        assertEquals(5, count("catalog.vehicle_types"));
        assertEquals(5, count("catalog.ticket_types"));
        assertEquals(2, count("catalog.card_types"));
        assertEquals(2, count("catalog.price_plans"));
        assertEquals(30, jdbc.queryForObject("""
                SELECT count(*) FROM catalog.price_rules rule JOIN iam.organizations org USING(organization_id)
                WHERE org.code = 'COPARKING_INTERNAL' AND rule.parking_lot_id IS NULL
                  AND NOT rule.is_active AND rule.lifecycle_status = 'INACTIVE'
                """, Integer.class));
        assertEquals(0, count("parking.parking_lots"));
        assertEquals(0, count("access_control.subscriptions"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema='parking' AND table_name='parking_events'
                  AND column_name='vehicle_match_status' AND character_maximum_length=20
                """, Integer.class));
    }

    @Test
    void preservesAddressesGuidesAndFunctionalReferenceData() {
        Map.ofEntries(
                Map.entry("reference.provinces", 34), Map.entry("reference.wards", 3321),
                Map.entry("reference.legacy_provinces", 63), Map.entry("reference.legacy_districts", 696),
                Map.entry("reference.legacy_wards", 10035), Map.entry("reference.gis_wards", 3321),
                Map.entry("notification.user_guides", 49), Map.entry("notification.user_guide_versions", 51),
                Map.entry("notification.user_guide_steps", 304), Map.entry("notification.user_guide_audiences", 75),
                Map.entry("notification.user_guide_journey_step_configs", 36), Map.entry("billing.ledger_accounts", 9),
                Map.entry("operations.support_ticket_categories", 41)
        ).forEach((table, expected) -> assertEquals(expected, count(table), table));
        assertEquals(23, jdbc.queryForObject("SELECT count(*) FROM notification.user_guides WHERE status='DRAFT'", Integer.class));
        assertEquals(26, jdbc.queryForObject("SELECT count(*) FROM notification.user_guides WHERE status='PUBLISHED'", Integer.class));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM notification.user_guides guide
                JOIN notification.user_guide_versions version ON version.guide_id=guide.guide_id
                    AND version.version_number=guide.current_version
                WHERE guide.code='PRICE_RULE_SETUP' AND guide.status='PUBLISHED'
                  AND guide.current_version=2 AND version.published_at IS NOT NULL
                """, Integer.class));
        assertEquals(23, jdbc.queryForObject("SELECT count(*) FROM operations.support_ticket_categories WHERE status='ACTIVE'", Integer.class));
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM reference.gis_wards
                WHERE public.ST_SRID(geom) <> 4326 OR public.ST_IsEmpty(geom) OR NOT public.ST_IsValid(geom)
                """, Integer.class));
        assertFalse(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM information_schema.tables
                WHERE table_schema='ai' AND table_name='runtime_mode')
                """, Boolean.class));
    }

    private List<String> nonCardTypeGrants(JdbcTemplate database) {
        return database.queryForList("""
                SELECT r.code || ':' || p.permission_code || ':' || rp.is_active::text
                FROM iam.role_permissions rp
                JOIN iam.roles r USING(role_id)
                JOIN iam.permissions p USING(permission_id)
                WHERE left(p.permission_code, 10) <> 'CARD_TYPE_'
                ORDER BY r.code, p.permission_code
                """, String.class);
    }

    private Flyway migrationsFor(String url, String target) {
        var configuration = Flyway.configure().dataSource(url,
                        environment.getRequiredProperty("spring.datasource.username"),
                        environment.getRequiredProperty("spring.datasource.password"))
                .locations("classpath:db/migration");
        if (target != null) {
            configuration.target(target);
        }
        return configuration.load();
    }

    private void withIsolatedDatabase(BiConsumer<String, JdbcTemplate> assertions) {
        // Separate database inside the disposable test container; never the local application DB.
        String database = "upgrade_" + java.util.UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE DATABASE " + database);
        try {
            String url = environment.getRequiredProperty("spring.datasource.url")
                    .replaceFirst("/[^/?]+(?=\\?|$)", "/" + database);
            JdbcTemplate isolatedJdbc = new JdbcTemplate(new DriverManagerDataSource(url,
                    environment.getRequiredProperty("spring.datasource.username"),
                    environment.getRequiredProperty("spring.datasource.password")));
            assertions.accept(url, isolatedJdbc);
        } finally {
            jdbc.execute("DROP DATABASE " + database + " WITH (FORCE)");
        }
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }
}
