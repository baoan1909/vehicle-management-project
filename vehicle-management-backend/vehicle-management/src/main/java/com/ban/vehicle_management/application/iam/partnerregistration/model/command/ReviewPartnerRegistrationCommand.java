package com.ban.vehicle_management.application.iam.partnerregistration.model.command;

public record ReviewPartnerRegistrationCommand(
        String note,
        Long expectedReviewRevision
) {
    public ReviewPartnerRegistrationCommand(
            String note
    ) {
        this(note, null);
    }

}
