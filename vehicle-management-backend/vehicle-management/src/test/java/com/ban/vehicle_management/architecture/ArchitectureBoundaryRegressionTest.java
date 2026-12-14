package com.ban.vehicle_management.architecture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.application.billing.payment.mapper.PaymentResultMapper;
import com.ban.vehicle_management.application.billing.payment.model.result.SepayPaymentInstruction;
import com.ban.vehicle_management.application.accesscontrol.lostcardreport.mapper.LostCardResultMapper;
import com.ban.vehicle_management.infrastructure.mapper.parking.ParkingReadModelMapper;
import com.ban.vehicle_management.infrastructure.mapper.reference.ReferenceReadModelMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.parking.NearbyParkingLotProjection;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.reference.ProvinceEntity;
import com.ban.vehicle_management.shared.enumeration.parking.ParkingLotStatus;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class ArchitectureBoundaryRegressionTest {
    @Test void productionDataCopiesUseMapStructAndQueriesStayInJpaRepositories() throws Exception {
        List<String> violations = ArchitectureSourceRules.inspectProduction(Path.of("src/main/java"));
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }
    @Test void getterConstructorCopiesAreRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("Example.java", "package test; import com.ban.vehicle_management.domain.people.model.User; import com.ban.vehicle_management.entrypoint.dto.UserResponse; class Example { Object map(User user) { return new UserResponse(user.getId(), user.getName()); } }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("MANUAL_CONSTRUCTOR_MAPPING")));
    }
    @Test void recordAccessorConstructorCopiesAreRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("Example.java", "package test; import com.ban.vehicle_management.application.people.model.UserCommand; import com.ban.vehicle_management.domain.people.model.User; class Example { Object map(UserCommand command) { return new User(command.id(), command.name()); } }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("MANUAL_CONSTRUCTOR_MAPPING")));
    }
    @Test void setterCopiesAcrossLayersAreRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("Example.java", "package test; import com.ban.vehicle_management.domain.people.model.User; import com.ban.vehicle_management.entrypoint.dto.UserResponse; class Example { void map(User user) { UserResponse response = new UserResponse(); response.setName(user.getName()); } }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("MANUAL_SETTER_MAPPING")));
    }
    @Test void adapterSqlAndJdbcAreRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("ExampleAdapter.java", "class ExampleAdapter { JdbcTemplate jdbc; String sql = \"select id from iam.accounts\"; }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("DIRECT_DATABASE_API")));
        assertTrue(v.stream().anyMatch(s -> s.startsWith("SQL_OUTSIDE_JPA_REPOSITORY")));
    }
    @Test void queryAnnotationWithoutJpaRepositoryIsRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("FakeRepository.java", "interface FakeRepository { @Query(\"select x from Entity x\") Object find(); }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("QUERY_OUTSIDE_JPA_REPOSITORY")));
    }
    @Test void staticControllerPolicyHelpersAreRejected() throws Exception {
        var v = ArchitectureSourceRules.inspect("ExampleController.java", "class ExampleController { static boolean canApprove() { return true; } }");
        assertTrue(v.stream().anyMatch(s -> s.startsWith("CONTROLLER_HELPER")));
    }
    @Test void generatedMapperDelegationIsAllowed() throws Exception {
        assertTrue(ArchitectureSourceRules.inspect("Example.java", "class Example { Object map(Object input) { return mapper.toResponse(input); } }").isEmpty());
    }
    @Test void domainStateTransitionsAreAllowed() throws Exception {
        assertTrue(ArchitectureSourceRules.inspect("Policy.java", "package com.ban.vehicle_management.domain.card; class Policy { void approve(Card card) { card.setStatus(Status.ACTIVE); } }").isEmpty());
    }
    @Test void jpaRepositoryQueriesAndComputedResultsAreAllowed() throws Exception {
        assertTrue(ArchitectureSourceRules.inspect("ExampleRepository.java", "interface ExampleRepository extends JpaRepository<Entity, java.util.UUID> { @Query(\"select x from Entity x\") Object find(); }").isEmpty());
        assertTrue(ArchitectureSourceRules.inspect("Calculator.java", "class Calculator { Object total(int amount, int fee) { return new Result(amount + fee); } }").isEmpty());
    }
    @Test void paymentMappingPreservesExactAmountReferencesAndExpiry() {
        Payment payment = new Payment();
        UUID paymentId = UUID.randomUUID(), invoiceId = UUID.randomUUID();
        payment.setPaymentId(paymentId); payment.setInvoiceId(invoiceId);
        payment.setAmount(new BigDecimal("123456789.00")); payment.setTransactionRef("REFERENCE-42");
        var instruction = mock(SepayPaymentInstruction.class);
        Instant expiry = Instant.parse("2026-12-06T01:10:00Z");
        payment.setExpiresAt(expiry);
        when(instruction.qrCodeUrl()).thenReturn("https://example.invalid/qr");
        var result = Mappers.getMapper(PaymentResultMapper.class).toSepayPaymentResult(payment, instruction);
        assertEquals(paymentId, result.paymentId()); assertEquals(invoiceId, result.invoiceId());
        var paymentResponse = Mappers.getMapper(LostCardResultMapper.class).toPaymentResponse(payment);
        assertEquals(new BigDecimal("123456789.00"), paymentResponse.amount()); assertEquals("REFERENCE-42", result.transactionRef());
        assertEquals(expiry, result.expiresAt());
    }
    @Test void nearbyMappingPreservesCoordinateOrderDistanceAndStatus() {
        var projection = mock(NearbyParkingLotProjection.class);
        when(projection.getLatitude()).thenReturn(new BigDecimal("10.75"));
        when(projection.getLongitude()).thenReturn(new BigDecimal("106.65"));
        when(projection.getDistanceMeters()).thenReturn(123.5);
        when(projection.getStatus()).thenReturn(ParkingLotStatus.MAINTENANCE);
        var result = Mappers.getMapper(ParkingReadModelMapper.class).toNearbyParkingLotResult(projection);
        assertEquals(new BigDecimal("10.75"), result.latitude()); assertEquals(new BigDecimal("106.65"), result.longitude());
        assertEquals(123.5, result.distanceMeters()); assertEquals(ParkingLotStatus.MAINTENANCE, result.status());
    }
    @Test void administrativeMappingKeepsLeadingZeroCodesAndNullNames() {
        ProvinceEntity province = mock(ProvinceEntity.class);
        when(province.getCode()).thenReturn("01"); when(province.getName()).thenReturn("Hà Nội");
        var result = Mappers.getMapper(ReferenceReadModelMapper.class).toAdministrativeDivision(province);
        assertEquals("01", result.getCode()); assertEquals("Hà Nội", result.getName()); assertNull(result.getFullName());
    }
}
