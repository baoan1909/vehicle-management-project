package com.ban.vehicle_management.application.catalog.revision.port.in;
import com.ban.vehicle_management.application.catalog.revision.model.command.*;
import com.ban.vehicle_management.application.catalog.revision.model.result.*;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import java.util.List;
import java.util.UUID;
public interface CatalogRevisionPortIn {
    List<CatalogRevisionSource> sources(CatalogRevisionKind kind, UUID parkingLotId);
    List<CatalogRevisionResult> list(CatalogRevisionKind kind);
    CatalogRevisionResult get(CatalogRevisionKind kind, UUID id);
    CatalogRevisionResult create(CatalogRevisionKind kind, UUID sourceId, UUID parkingLotId);
    CatalogRevisionResult save(CatalogRevisionKind kind, UUID id, UUID parkingLotId, UpdateCatalogRevisionCommand command);
    CatalogRevisionResult transition(CatalogRevisionKind kind, UUID id, UUID parkingLotId, String action, ReviewCatalogRevisionCommand command);
}
