package com.ban.vehicle_management.domain.operations.approvalrequest.policy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OnboardingProfileReviewPolicyTest {
    @Test
    void uneditedRequestsRemainCompatibleWithExistingReviewClients() {
        ApprovalRequest request = pending();
        assertDoesNotThrow(() -> OnboardingProfileReviewPolicy.requireCurrent(request, null));
        assertDoesNotThrow(() -> OnboardingProfileReviewPolicy.requireCurrent(request, 0L));
    }

    @Test
    void updateKeepsPendingStateAndExistingRequestDataAndAdvancesRevision() {
        ApprovalRequest request = pending();
        Instant submittedAt = Instant.parse("2026-12-01T01:00:00Z");
        request.setCreatedAt(submittedAt);
        Instant editedAt = submittedAt.plusSeconds(60);
        OnboardingProfileReviewPolicy.recordUpdate(request, editedAt);
        assertEquals(ApprovalRequestStatus.PENDING, request.getStatus());
        assertEquals(submittedAt, request.getCreatedAt());
        assertEquals("QA_ORG", request.getRequestData().get("organizationCode"));
        assertEquals("1", request.getRequestData().get(OnboardingProfileReviewPolicy.REVISION_KEY));
        assertEquals(editedAt.toString(), request.getRequestData().get("onboardingProfileUpdatedAt"));
        assertNull(request.getApprovedBy());
    }

    @Test
    void editedRequestsRejectBothStaleAndUnversionedReviewDecisions() {
        ApprovalRequest request = pending();
        OnboardingProfileReviewPolicy.recordUpdate(request, Instant.now());
        assertThrows(ConflictException.class, () -> OnboardingProfileReviewPolicy.requireCurrent(request, 0L));
        assertThrows(ConflictException.class, () -> OnboardingProfileReviewPolicy.requireCurrent(request, null));
        assertDoesNotThrow(() -> OnboardingProfileReviewPolicy.requireCurrent(request, 1L));
    }

    @Test
    void aCompletedRequestCannotBeReopenedByAProfileUpdate() {
        ApprovalRequest request = pending();
        request.setStatus(ApprovalRequestStatus.APPROVED);
        assertThrows(ConflictException.class, () -> OnboardingProfileReviewPolicy.recordUpdate(request, Instant.now()));
        assertEquals(ApprovalRequestStatus.APPROVED, request.getStatus());
    }

    private ApprovalRequest pending() {
        ApprovalRequest request = new ApprovalRequest();
        request.setStatus(ApprovalRequestStatus.PENDING);
        request.setRequestData(Map.of("organizationCode", "QA_ORG"));
        return request;
    }
}
