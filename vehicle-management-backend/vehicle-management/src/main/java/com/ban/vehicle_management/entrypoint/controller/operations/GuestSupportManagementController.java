package com.ban.vehicle_management.entrypoint.controller.operations;

import com.ban.vehicle_management.application.operations.guestsupport.mapper.GuestSupportApiMapper;
import com.ban.vehicle_management.application.operations.guestsupport.port.in.GuestSupportManagementPortIn;
import com.ban.vehicle_management.entrypoint.converter.PaginationRequestConverter;
import com.ban.vehicle_management.entrypoint.dto.common.PageResponse;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request.GuestSupportRequestFilterRequest;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.request.UpdateGuestSupportRequestStatusRequest;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.response.GuestSupportRequestAdminResponse;
import com.ban.vehicle_management.entrypoint.dto.operations.guestsupport.response.GuestSupportUnreadCountResponse;
import com.ban.vehicle_management.shared.utils.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/operations/guest-support-requests")
public class GuestSupportManagementController {
    private final GuestSupportManagementPortIn managementPortIn;
    private final GuestSupportApiMapper mapper;
    private final PaginationRequestConverter pagination;

    public GuestSupportManagementController(GuestSupportManagementPortIn managementPortIn,
                                            GuestSupportApiMapper mapper, PaginationRequestConverter pagination) {
        this.managementPortIn = managementPortIn;
        this.mapper = mapper;
        this.pagination = pagination;
    }

    @GetMapping
    @PreAuthorize("@permissionAuthorizer.hasPermission('SUPPORT_TICKET_READ_ALL')")
    public ResponseEntity<ApiResponse<PageResponse<GuestSupportRequestAdminResponse>>> getRequests(
            @Valid @ModelAttribute GuestSupportRequestFilterRequest filter) {
        var page = pagination.resolve(filter.page(), filter.size());
        return ResponseEntity.ok(ApiResponse.ok("Fetched guest support requests successfully",
                mapper.toAdminPage(managementPortIn.getRequests(filter.status(), filter.keyword(), page.page(), page.size()))));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("@permissionAuthorizer.hasPermission('SUPPORT_TICKET_READ_ALL')")
    public ResponseEntity<ApiResponse<GuestSupportUnreadCountResponse>> getUnreadCount() {
        return ResponseEntity.ok(ApiResponse.ok("Fetched unread guest support request count successfully",
                mapper.toUnreadCountResponse(managementPortIn.getUnreadCount())));
    }
    @PutMapping("/{requestId}/read")
    @PreAuthorize("@permissionAuthorizer.hasPermission('SUPPORT_TICKET_READ_ALL')")
    public ResponseEntity<ApiResponse<GuestSupportUnreadCountResponse>> markRead(@PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.ok("Guest support request marked as read successfully",
                mapper.toUnreadCountResponse(managementPortIn.markRead(requestId))));
    }
    @GetMapping("/{requestId}")
    @PreAuthorize("@permissionAuthorizer.hasPermission('SUPPORT_TICKET_READ_ALL')")
    public ResponseEntity<ApiResponse<GuestSupportRequestAdminResponse>> getRequest(@PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.ok("Fetched guest support request successfully",
                mapper.toAdminResponse(managementPortIn.getRequest(requestId))));
    }

    @PatchMapping("/{requestId}/status")
    @PreAuthorize("@permissionAuthorizer.hasPermission('SUPPORT_TICKET_READ_ALL') and @permissionAuthorizer.hasPermission('SUPPORT_TICKET_PROCESS_ALL')")
    public ResponseEntity<ApiResponse<GuestSupportRequestAdminResponse>> updateStatus(
            @PathVariable UUID requestId, @Valid @RequestBody UpdateGuestSupportRequestStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Guest support request status updated successfully",
                mapper.toAdminResponse(managementPortIn.updateStatus(requestId, request.status(), request.expectedStatus()))));
    }
}
