package com.ban.vehicle_management.application.iam.account.model.command;

import java.util.UUID;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import java.time.LocalDate;

public record UpdateAccountProfileCommand(
        String fullName,
        String phoneNumber,
        LocalDate dateOfBirth,
        String gender,
        String identifyCard,
        String avatarUrl,
        VietnamAddress structuredAddress,
        String organizationCode,
        String organizationName,
        VietnamAddress organizationAddress,
        UUID approvalRequestId,
        Long expectedReviewRevision
) {
    public UpdateAccountProfileCommand(
            String fullName,
            String phoneNumber,
            LocalDate dateOfBirth,
            String gender,
            String identifyCard,
            String avatarUrl,
            VietnamAddress structuredAddress,
            String organizationCode,
            String organizationName,
            VietnamAddress organizationAddress
    ) {
        this(fullName, phoneNumber, dateOfBirth, gender, identifyCard, avatarUrl, structuredAddress, organizationCode, organizationName, organizationAddress, null, null);
    }

    public UpdateAccountProfileCommand(
            String fullName,
            String phoneNumber,
            LocalDate dateOfBirth,
            String gender,
            String identifyCard,
            String avatarUrl
    ) {
        this(fullName, phoneNumber, dateOfBirth, gender, identifyCard, avatarUrl, null, null, null, null);
    }
}
