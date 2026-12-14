package com.ban.vehicle_management.infrastructure.dataexport;

import static org.junit.jupiter.api.Assertions.*;
import com.ban.vehicle_management.application.billing.platformfee.port.out.PlatformFeeRuleVersionPortOut;
import com.ban.vehicle_management.application.billing.platformfee.port.out.PlatformFeeTypePortOut;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeRuleVersion;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeType;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.reference.DataExportReferenceRepository;
import com.ban.vehicle_management.shared.enumeration.billing.*;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DataExportReferenceRepositoryIT extends PostgresIntegrationTestSupport {
    @Autowired DataExportReferenceRepository references;
    @Autowired DataExportReferenceMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformFeeTypePortOut feeTypes;
    @Autowired PlatformFeeRuleVersionPortOut feeVersions;

    @Test void everyFixedLookupExecutesOnTheMigratedPostgresSchema() throws Exception {
        for (var method : DataExportReferenceRepository.class.getDeclaredMethods()) {
            try {
                assertTrue(((List<?>) method.invoke(references, List.of(UUID.randomUUID()))).isEmpty(), method.getName());
            } catch (InvocationTargetException failure) {
                throw new AssertionError("Reference query failed: " + method.getName(), failure.getCause());
            }
        }
    }

    @Test void nativeReferenceProjectionsPreserveUuidAndFormattedLabels() {
        UUID cardType = jdbc.queryForObject("select card_type_id from catalog.card_types order by code limit 1", UUID.class);
        String label = jdbc.queryForObject("select concat(code, ' • ', name) from catalog.card_types where card_type_id=?", String.class, cardType);
        var values = mapper.references(references.findCardTypeNameByCardTypeIds(List.of(cardType, UUID.randomUUID())));
        assertEquals(1, values.size()); assertEquals(cardType, values.getFirst().id()); assertEquals(label, values.getFirst().name());
        UUID plan = jdbc.queryForObject("select price_plan_id from catalog.price_plans where effective_from is not null limit 1", UUID.class);
        var dates = mapper.references(references.findPlanEffectiveFromByPricePlanIds(List.of(plan)));
        assertEquals(plan, dates.getFirst().id()); assertTrue(dates.getFirst().name().matches("\\d{4}-\\d{2}-\\d{2}"));
    }

    @Test void effectiveFeeLookupUsesActiveCurrentVersionAndNativeInstantMapping() {
        PlatformFeeType type = new PlatformFeeType();
        type.setPlatformFeeTypeId(UUID.randomUUID()); type.setFeeCode("EXPORT_" + UUID.randomUUID().toString().substring(0, 8));
        type.setName("Export reference integration"); type.setScopeType(PlatformFeeScopeType.TRANSACTION_TYPE);
        type.setTransactionType(PlatformFeeTransactionType.SUBSCRIPTION_PURCHASE);
        type.setCalculationType(PlatformFeeCalculationType.PERCENTAGE); type.setFeeBasis(PlatformFeeBasis.GROSS_AMOUNT);
        type.setChargedTo(PlatformFeeChargedTo.PARTNER); type.setStackable(true); type.setStatus(PlatformFeeTypeStatus.DRAFT);
        feeTypes.save(type);
        Instant from = Instant.parse("2020-01-01T00:00:00Z");
        PlatformFeeRuleVersion version = new PlatformFeeRuleVersion();
        version.setPlatformFeeRuleVersionId(UUID.randomUUID()); version.setPlatformFeeTypeId(type.getPlatformFeeTypeId());
        version.setVersion(1); version.setFeeRate(new BigDecimal("0.10")); version.setEffectiveFrom(from);
        version.setStatus(PlatformFeeRuleVersionStatus.ACTIVE); feeVersions.save(version);
        var values = mapper.effectiveFees(references.findEffectiveFeeVersions(List.of(type.getPlatformFeeTypeId())));
        assertEquals(1, values.size()); assertEquals(type.getPlatformFeeTypeId(), values.getFirst().id());
        assertEquals(0, new BigDecimal("0.10").compareTo(values.getFirst().feeRate()));
        assertEquals(DateTimeUtils.formatInstant(from), values.getFirst().effectiveFrom());
    }
}
