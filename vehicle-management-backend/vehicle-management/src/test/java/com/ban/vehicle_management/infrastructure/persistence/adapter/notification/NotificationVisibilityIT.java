package com.ban.vehicle_management.infrastructure.persistence.adapter.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.iam.account.port.out.AccountAuthorizationPortOut;
import com.ban.vehicle_management.domain.iam.account.model.CurrentAccountAccess;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadSummary;
import com.ban.vehicle_management.infrastructure.mapper.notification.NotificationPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.AccountRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.notification.NotificationRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.time.Instant;
import java.util.*;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.*;

@SpringJUnitConfig(NotificationVisibilityIT.Config.class)
@Transactional
class NotificationVisibilityIT extends PostgresIntegrationTestSupport {
    @Configuration
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = NotificationRepository.class,
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = "(?!.*NotificationRepository$).*"))
    static class Config {
        @Bean DataSource dataSource(Environment env) {
            return new DriverManagerDataSource(env.getRequiredProperty("spring.datasource.url"),
                    env.getRequiredProperty("spring.datasource.username"), env.getRequiredProperty("spring.datasource.password"));
        }
        @Bean(initMethod = "migrate") Flyway flyway(DataSource source) {
            return Flyway.configure().dataSource(source).locations("classpath:db/migration").load();
        }
        @Bean @DependsOn("flyway") LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan("com.ban.vehicle_management.infrastructure.persistence.database.entity");
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            return factory;
        }
        @Bean JpaTransactionManager transactionManager(jakarta.persistence.EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
        @Bean JdbcTemplate jdbc(DataSource source) { return new JdbcTemplate(source); }
        @Bean AccountAuthorizationPortOut authorization() { return mock(AccountAuthorizationPortOut.class); }
        @Bean NotificationPersistenceAdapter adapter(NotificationRepository repository, AccountAuthorizationPortOut authorization) {
            return new NotificationPersistenceAdapter(repository, mock(AccountRepository.class),
                    Mappers.getMapper(NotificationPersistenceMapper.class), authorization);
        }
    }

    @Autowired NotificationPersistenceAdapter adapter;
    @Autowired AccountAuthorizationPortOut authorization;
    @Autowired JdbcTemplate jdbc;
    private UUID accountId;

    @BeforeEach void fixture() {
        reset(authorization);
        accountId = jdbc.queryForObject("select account_id from iam.accounts limit 1", UUID.class);
        jdbc.update("delete from notification.notifications where account_id=?", accountId);
    }

    @Test void customerHistoryAndUnreadExcludeOldInternalNotificationsBeforeApplyingLimit() {
        authorize("CUSTOMER", Set.of());
        for (int i = 0; i < 25; i++) insert("WEB", "SUPPORT_TICKET_RESPONDED", "SENT", false, -60);
        for (int i = 0; i < 30; i++) insert("WEB", "PRICE_RULE_CHANGED", "SENT", false, 0);
        insert("WEB", "PRICE_PLAN_CHANGED", "SENT", false, 0);
        insert("EMAIL", "SUPPORT_TICKET_RESPONDED", "SENT", false, 0);
        insert("WEB", "SUPPORT_TICKET_RESPONDED", "FAILED", false, 0);
        insert("WEB", "SUPPORT_TICKET_RESPONDED", "READ", false, 0);
        insert("WEB", "SUPPORT_TICKET_RESPONDED", "SENT", true, 0);

        var list = adapter.findByAccountId(accountId, true, Instant.now().plusSeconds(2), 20);
        assertEquals(20, list.size());
        assertTrue(list.stream().allMatch(n -> n.getNotificationType() == NotificationType.SUPPORT_TICKET_RESPONDED));
        var summary = NotificationUnreadSummary.from(adapter.countUnreadByAccountId(accountId));
        assertEquals(25, summary.unreadCount());
        assertEquals(Map.of(NotificationType.SUPPORT_TICKET_RESPONDED, 25L), summary.unreadCountByType());
        assertEquals(25, adapter.findPendingRealtimeNotifications(accountId, Instant.now().minusSeconds(300)).size());
        UUID hidden = jdbc.queryForObject("select notification_id from notification.notifications where account_id=? and notification_type='PRICE_RULE_CHANGED' limit 1", UUID.class, accountId);
        assertTrue(adapter.findByIdAndAccountId(hidden, accountId).isEmpty());
        assertEquals(25, adapter.markAllReadByAccountId(accountId, Instant.now()));
        assertEquals(0, NotificationUnreadSummary.from(adapter.countUnreadByAccountId(accountId)).unreadCount());
        assertEquals(31, jdbc.queryForObject("select count(*) from notification.notifications where account_id=? and notification_type in ('PRICE_RULE_CHANGED','PRICE_PLAN_CHANGED') and read_at is null", Integer.class, accountId));
    }

    @ParameterizedTest
    @CsvSource({"PARTNER_ADMIN,PARKING_SCOPE_PARTNER", "PARKING_MANAGER,PARKING_SCOPE_ASSIGNED", "EMPLOYEE,PARKING_SCOPE_ASSIGNED"})
    void operationalRolesSeeAndCountInternalPriceNotifications(String role, String scope) {
        authorize(role, Set.of(scope));
        insert("WEB", "PRICE_RULE_CHANGED", "SENT", false, 0);
        assertEquals(1, adapter.findByAccountId(accountId, true, Instant.now().plusSeconds(2), 20).size());
        assertEquals(1, NotificationUnreadSummary.from(adapter.countUnreadByAccountId(accountId)).unreadCount());
    }

    @Test
    void operationsGroupLoadsOlderCustomerSupportItemsBeforeApplyingThePageLimit() {
        authorize("CUSTOMER", Set.of());
        for (int i = 0; i < 29; i++) insert("WEB", "SUPPORT_TICKET_RESPONDED", "SENT", false, -100 - i);
        for (int i = 0; i < 25; i++) insert("WEB", "INVOICE_CREATED", "SENT", false, -i);
        insert("WEB", "DEVICE_OFFLINE", "SENT", false, 0);
        var first = adapter.findByAccountId(accountId, false, Instant.now().plusSeconds(2), 20, NotificationGroup.OPERATIONS);
        assertEquals(20, first.size());
        assertTrue(first.stream().allMatch(item -> item.getNotificationType() == NotificationType.SUPPORT_TICKET_RESPONDED));
        var second = adapter.findByAccountId(accountId, false, first.getLast().getCreatedAt(), 20, NotificationGroup.OPERATIONS);
        assertEquals(9, second.size());
        var ids = new HashSet<UUID>();
        first.forEach(item -> ids.add(item.getNotificationId()));
        second.forEach(item -> ids.add(item.getNotificationId()));
        assertEquals(29, ids.size());
        assertEquals(54, NotificationUnreadSummary.from(adapter.countUnreadByAccountId(accountId)).unreadCount());
    }

    private void authorize(String role, Set<String> permissions) {
        when(authorization.findByAccountId(accountId)).thenReturn(Optional.of(new CurrentAccountAccess(
                accountId, "subject", "actor", "actor@example.test", UUID.randomUUID(), role, true, true,
                Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID()), AccountStatus.ACTIVE, EmployeeStatus.ACTIVE,
                null, null, false, permissions)));
    }

    private void insert(String channel, String type, String status, boolean read, int seconds) {
        jdbc.update("insert into notification.notifications(notification_id,account_id,channel,notification_type,title,message,status,read_at,created_at) values (?,?,?,?, 'Notification test', 'Notification test', ?, case when ? then now() else null end, ?)",
                UUID.randomUUID(), accountId, channel, type, status, read, java.sql.Timestamp.from(Instant.now().plusSeconds(seconds)));
    }
}
