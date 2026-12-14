package com.ban.vehicle_management.application.catalog.revision.mapper;
import com.ban.vehicle_management.application.catalog.revision.model.command.*;
import com.ban.vehicle_management.application.catalog.revision.model.result.*;
import com.ban.vehicle_management.entrypoint.dto.catalog.revision.request.*;
import com.ban.vehicle_management.entrypoint.dto.catalog.revision.response.*;
import org.mapstruct.Mapper;
import java.util.List;
@Mapper(componentModel = "spring")
public interface CatalogRevisionApiMapper {
    UpdateCatalogRevisionCommand command(UpdateCatalogRevisionRequest request);
    ReviewCatalogRevisionCommand command(ReviewCatalogRevisionRequest request);
    CatalogRevisionResponse response(CatalogRevisionResult result);
    List<CatalogRevisionResponse> responses(List<CatalogRevisionResult> results);
    CatalogRevisionSourceResponse source(CatalogRevisionSource result);
    List<CatalogRevisionSourceResponse> sources(List<CatalogRevisionSource> results);
}
