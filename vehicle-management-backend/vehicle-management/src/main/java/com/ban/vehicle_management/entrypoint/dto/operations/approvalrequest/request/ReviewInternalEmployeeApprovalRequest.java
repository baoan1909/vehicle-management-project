package com.ban.vehicle_management.entrypoint.dto.operations.approvalrequest.request;

public record ReviewInternalEmployeeApprovalRequest(
        String note,
        Long expectedReviewRevision
) {
    public ReviewInternalEmployeeApprovalRequest(
            String note
    ) {
        this(note, null);
    }

}
