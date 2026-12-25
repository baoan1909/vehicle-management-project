package com.ban.vehicle_management.application.operations.guestsupport.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.guestsupport.mapper.GuestSupportApiMapper;
import com.ban.vehicle_management.application.operations.guestsupport.port.in.GuestSupportManagementPortIn;
import com.ban.vehicle_management.application.operations.guestsupport.service.GuestSupportService;
import com.ban.vehicle_management.application.operations.supportticketcategory.port.in.SupportTicketCategoryPortIn;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request.CreateGuestSupportRequest;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "app.public-support.capability-secret=guest-management-integration-test-secret-32-bytes")
@ActiveProfiles("test")
class GuestSupportManagementPersistenceIT extends PostgresIntegrationTestSupport {
    @Autowired GuestSupportService guestService;
    @Autowired GuestSupportManagementPortIn management;
    @Autowired GuestSupportApiMapper mapper;
    @Autowired SupportTicketCategoryPortIn categoryPortIn;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean CurrentAccountPortIn currentAccountPortIn;
    @MockitoBean AuditLogPortOut auditLogPortOut;
    @MockitoBean TaskScheduler taskScheduler;
    @Test
    void persistsPersonalReadReceiptsIdempotentlyAndExcludesExpiredRequests() {
        UUID accountA = createAccount();
        UUID accountB = createAccount();
        UUID first = null;
        UUID second = null;
        try {
            first = createRequest();
            second = createRequest();
            when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountA);
            long initialCount = management.getUnreadCount();
            assertTrue(initialCount >= 2);
            management.getRequest(first);
            assertEquals(initialCount, management.getUnreadCount(), "Fetching data alone must not mark it as viewed");
            jdbc.update("update operations.guest_support_requests set capability_expires_at = CURRENT_TIMESTAMP - interval '1 day' where guest_support_request_id = ?", first);
            assertEquals(initialCount - 1, management.markRead(first), "Public lookup expiry must not hide a retained request from staff");
            assertEquals(initialCount - 1, management.markRead(first));
            assertEquals(initialCount - 1, management.getUnreadCount());
            assertEquals(1, jdbc.queryForObject("select count(*) from operations.guest_support_request_reads where account_id = ? and guest_support_request_id = ?", Integer.class, accountA, first));
            assertEquals("OPEN", jdbc.queryForObject("select status from operations.guest_support_requests where guest_support_request_id = ?", String.class, first));
            when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountB);
            assertEquals(initialCount, management.getUnreadCount(), "Another account has its own unread requests");
            assertEquals(initialCount - 1, management.markRead(first));
            jdbc.update("update operations.guest_support_requests set retention_expires_at = CURRENT_TIMESTAMP - interval '1 day' where guest_support_request_id = ?", second);
            assertEquals(initialCount - 2, management.getUnreadCount());
            UUID expiredId = second;
            assertThrows(com.ban.vehicle_management.shared.exception.NotFoundException.class, () -> management.markRead(expiredId));
            jdbc.update("delete from operations.guest_support_requests where guest_support_request_id = ?", first);
            assertEquals(0, jdbc.queryForObject("select count(*) from operations.guest_support_request_reads where guest_support_request_id = ?", Integer.class, first));
        } finally {
            for (UUID id : new UUID[]{first, second}) if (id != null) jdbc.update("delete from operations.guest_support_requests where guest_support_request_id = ?", id);
            for (UUID account : List.of(accountA, accountB)) {
                jdbc.update("delete from iam.accounts where account_id = ?", account);
                jdbc.update("delete from people.user_profiles where user_profile_id = ?", account);
            }
        }
    }
    private UUID createAccount() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,'Guest support read test','ACTIVE')", id);
        jdbc.update("insert into iam.accounts(account_id,user_profile_id,username,email,keycloak_user_id,role_id,status) values (?,?,?,?,?,(select role_id from iam.roles order by code limit 1),'ACTIVE')",
                id, id, "read-" + id, id + "@example.test", "subject-" + id);
        return id;
    }
    private UUID createRequest() {
        String suffix = UUID.randomUUID().toString();
        var input = new CreateGuestSupportRequest(categoryPortIn.getPublicCategories().getFirst().getCategoryId(),
                "Cần hỗ trợ tài khoản", "Vui lòng hướng dẫn đăng ký tài khoản.", suffix + "@example.test", null, suffix);
        return guestService.create(input, suffix, "127.0.0.1").request().getRequestId();
    }

    @Test
    void listsContactsPersistsTransitionsAndGuestLookupSeesTheUpdatedStatus() {
        String suffix = UUID.randomUUID().toString();
        String email = "guest-management-" + suffix + "@example.com";
        var input = new CreateGuestSupportRequest(categoryPortIn.getPublicCategories().getFirst().getCategoryId(),
                "Cần hỗ trợ đăng ký", "Không thể hoàn tất đăng ký tài khoản.", email, "0912345678", suffix);
        var created = guestService.create(input, suffix, "127.0.0.1");
        UUID id = created.request().getRequestId();
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        try {
            var page = management.getRequests(SupportTicketStatus.OPEN, suffix, 0, 10);
            assertEquals(1, page.getTotalElements());
            assertEquals(email, mapper.toAdminPage(page).content().getFirst().getEmail());
            assertEquals("0912345678", mapper.toAdminResponse(management.getRequest(id)).getPhone());
            management.updateStatus(id, SupportTicketStatus.IN_PROGRESS, SupportTicketStatus.OPEN);
            assertEquals("IN_PROGRESS", jdbc.queryForObject("select status from operations.guest_support_requests where guest_support_request_id = ?", String.class, id));
            assertEquals(SupportTicketStatus.IN_PROGRESS, guestService.access(created.request().getPublicReferenceCode(), created.capabilityToken()).getStatus());
            management.updateStatus(id, SupportTicketStatus.RESOLVED, SupportTicketStatus.IN_PROGRESS);
            assertEquals("RESOLVED", jdbc.queryForObject("select status from operations.guest_support_requests where guest_support_request_id = ?", String.class, id));
            assertTrue(management.getRequests(SupportTicketStatus.OPEN, suffix, 0, 10).isEmpty());
            assertEquals(1, management.getRequests(SupportTicketStatus.RESOLVED, email.toUpperCase(), 0, 10).getTotalElements());
            assertEquals(1, jdbc.queryForObject("select count(*) from operations.guest_support_requests where guest_support_request_id = ?", Integer.class, id));
        } finally {
            jdbc.update("delete from operations.guest_support_requests where guest_support_request_id = ?", id);
        }
    }
}
