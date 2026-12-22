package com.ban.vehicle_management.entrypoint.operations;

import static org.junit.jupiter.api.Assertions.*;

import com.ban.vehicle_management.application.operations.guestsupport.mapper.GuestSupportApiMapper;
import com.ban.vehicle_management.domain.operations.guestsupport.model.GuestSupportRequest;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request.UpdateGuestSupportRequestStatusRequest;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class GuestSupportManagementApiContractTest {
    private final GuestSupportApiMapper mapper = Mappers.getMapper(GuestSupportApiMapper.class);

    @Test
    void adminResponseProvidesContactsWithoutCapabilityOrRateLimitMetadata() {
        GuestSupportRequest request = new GuestSupportRequest();
        request.setRequestId(UUID.randomUUID());
        request.setPublicReferenceCode("GS-CONTRACT");
        request.setEmail("guest@example.com");
        request.setPhone("0912345678");
        request.setStatus(SupportTicketStatus.OPEN);
        request.setCapabilityTokenHash("must-not-be-returned");
        request.setContactHash("must-not-be-returned");
        request.setIpHash("must-not-be-returned");
        request.setSessionHash("must-not-be-returned");
        var response = new ObjectMapper().valueToTree(mapper.toAdminResponse(request));
        assertEquals("guest@example.com", response.get("email").asText());
        assertEquals("0912345678", response.get("phone").asText());
        assertEquals("GS-CONTRACT", response.get("referenceCode").asText());
        for (String key : List.of("capabilityToken", "capabilityTokenHash", "contactHash", "ipHash", "sessionHash", "idempotencyHash")) {
            assertFalse(response.has(key));
        }
        var page = mapper.toAdminPage(new PageImpl<>(List.of(request), PageRequest.of(1, 10), 11));
        assertEquals(1, page.page());
        assertEquals(10, page.size());
        assertEquals(11, page.totalElements());
        assertEquals(2, page.totalPages());
        assertFalse(page.first());
        assertTrue(page.last());
    }

    @Test
    void statusInputRequiresBothTheTargetAndExpectedState() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertEquals(2, factory.getValidator().validate(new UpdateGuestSupportRequestStatusRequest(null, null)).size());
        }
    }
}
