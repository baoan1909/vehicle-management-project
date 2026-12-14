package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.infrastructure.persistence.database.repository.reference.DataExportReferenceRepository.ReferenceValue;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.reference.DataExportReferenceRepository.EffectiveFeeValue;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DataExportReferenceMapper {
    record Lookup(UUID id, String name) {}
    record EffectiveFee(UUID id, BigDecimal feeRate, String effectiveFrom) {}
    Lookup reference(ReferenceValue value);
    List<Lookup> references(List<ReferenceValue> values);
    @Mapping(target = "effectiveFrom", expression = "java(com.ban.vehicle_management.shared.utils.DateTimeUtils.formatInstant(value.getEffectiveFrom()))")
    EffectiveFee effectiveFee(EffectiveFeeValue value);
    List<EffectiveFee> effectiveFees(List<EffectiveFeeValue> values);
}
