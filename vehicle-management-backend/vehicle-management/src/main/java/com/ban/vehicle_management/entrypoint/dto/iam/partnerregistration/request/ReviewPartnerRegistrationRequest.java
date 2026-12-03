package com.ban.vehicle_management.entrypoint.dto.iam.partnerregistration.request;

public record ReviewPartnerRegistrationRequest(
        String note,
        Long expectedReviewRevision
) {
    public ReviewPartnerRegistrationRequest(
            String note
    ) {
        this(note, null);
    }

}
