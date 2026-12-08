package com.ban.vehicle_management.application.system.dataexport.usecase;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.model.result.DeletedAccountArchiveResult;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.AccountDeletionArchivePortOut;
import com.ban.vehicle_management.application.iam.account.port.out.DeletedIdentityFingerprintPortOut;
import com.ban.vehicle_management.application.iam.account.usecase.AccountDeletionArchiveUseCaseImpl;
import com.ban.vehicle_management.shared.enumeration.iam.AccountDeletionRequestStatus;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArchiveExportTest {
    @Mock AccountDeletionArchivePortOut archivePort;
    @Mock DeletedIdentityFingerprintPortOut identityFingerprintPort;
    @Mock CurrentAccountPortIn currentAccountPort;
    @Mock AuditLogPortOut auditLogPort;
    @InjectMocks AccountDeletionArchiveUseCaseImpl useCase;
    @Test void exportsPastTheExistingHundredRowLimitAndAuditsTheReasonAndFullCount() {
        var row = new DeletedAccountArchiveResult(UUID.randomUUID(), AccountStatus.DELETED, UUID.randomUUID(),
                AccountDeletionRequestStatus.COMPLETED, Instant.now(), Instant.now(), Instant.now());
        when(currentAccountPort.getCurrentAccountIdOrThrow()).thenReturn(UUID.randomUUID());
        when(archivePort.findDeletedAccountsPage(0, 100)).thenReturn(Collections.nCopies(100, row));
        when(archivePort.findDeletedAccountsPage(1, 100)).thenReturn(List.of(row));
        assertEquals(101, useCase.getDeletedAccountsForExport("Đối soát hỗ trợ").size());
        verify(currentAccountPort).requirePermission("DELETED_ACCOUNT_READ_ALL");
        verify(auditLogPort).save(argThat(log -> log.getAction().equals("EXPORT_DELETED_ACCOUNTS")
                && log.getNewData().get("reason").equals("Đối soát hỗ trợ") && log.getNewData().get("resultCount").equals(101)));
    }
    @Test void missingReasonDoesNotQueryOrAuditArchiveData() {
        assertThrows(IllegalArgumentException.class, () -> useCase.getDeletedAccountsForExport(" "));
        verifyNoInteractions(archivePort, auditLogPort);
    }
}
