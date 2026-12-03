package com.ban.vehicle_management.application.operations.approvalrequest.model.command;

public record ReviewInternalEmployeeApprovalCommand(
        String note,
        Long expectedReviewRevision
) {
    public ReviewInternalEmployeeApprovalCommand(
            String note
    ) {
        this(note, null);
    }

}
