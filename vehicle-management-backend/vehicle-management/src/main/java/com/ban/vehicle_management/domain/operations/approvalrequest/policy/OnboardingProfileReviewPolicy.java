package com.ban.vehicle_management.domain.operations.approvalrequest.policy;

import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Version the content of an existing onboarding request without changing its workflow. */
public final class OnboardingProfileReviewPolicy {
    public static final String REVISION_KEY = "onboardingProfileRevision";

    private OnboardingProfileReviewPolicy() { }

    public static long revision(Map<String, String> requestData) {
        return requestData == null ? 0L : Long.parseLong(requestData.getOrDefault(REVISION_KEY, "0"));
    }

    public static void requireCurrent(ApprovalRequest request, Long expectedRevision) {
        long current = revision(request.getRequestData());
        // Existing clients remain compatible until the pending content is first edited.
        if (expectedRevision == null && current == 0L) return;
        if (expectedRevision == null || expectedRevision != current) {
            throw new ConflictException("Hồ sơ đã được cập nhật. Vui lòng tải lại và kiểm tra trước khi tiếp tục.");
        }
    }

    public static void recordUpdate(ApprovalRequest request, Instant updatedAt) {
        if (request.getStatus() != ApprovalRequestStatus.PENDING) {
            throw new ConflictException("Hồ sơ không còn chờ duyệt. Vui lòng tải lại.");
        }
        Map<String, String> data = new HashMap<>(request.getRequestData() == null ? Map.of() : request.getRequestData());
        data.put(REVISION_KEY, Long.toString(Math.addExact(revision(data), 1L)));
        data.put("onboardingProfileUpdatedAt", updatedAt.toString());
        request.setRequestData(Map.copyOf(data));
    }
}
