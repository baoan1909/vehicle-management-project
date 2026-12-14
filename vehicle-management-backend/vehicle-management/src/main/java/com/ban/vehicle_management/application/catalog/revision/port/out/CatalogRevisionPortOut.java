package com.ban.vehicle_management.application.catalog.revision.port.out;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import java.util.*;
public interface CatalogRevisionPortOut {
    Optional<UUID> findTargetId(UUID revisionId, String targetTable);
    Optional<ApprovalRequest> findById(UUID revisionId, String targetTable);
    Optional<ApprovalRequest> findByIdForUpdate(UUID revisionId, String targetTable);
    List<ApprovalRequest> findAll(String targetTable);
    Optional<ApprovalRequest> findPending(UUID sourceId, String targetTable);
    ApprovalRequest save(ApprovalRequest request);
}
