package com.ban.vehicle_management.application.catalog.revision.usecase;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.ban.vehicle_management.application.catalog.revision.port.out.CatalogRevisionPortOut;
import com.ban.vehicle_management.application.catalog.revision.service.*;
import com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionTransferMapper;
import com.ban.vehicle_management.application.catalog.revision.model.command.*;
import com.ban.vehicle_management.application.catalog.revision.model.result.*;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.domain.catalog.revision.policy.CatalogRevisionPolicy;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapstruct.factory.Mappers;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class CatalogRevisionUseCaseImplTest {
    @Mock CatalogRevisionPortOut port;
    @Mock CatalogRevisionCatalogService catalog;
    @Mock CurrentAccountPortIn account;
    CatalogRevisionCodec codec = new CatalogRevisionCodec(new ObjectMapper());
    CatalogRevisionUseCaseImpl useCase;
    UUID sourceId = UUID.randomUUID();
    UUID revisionId = UUID.randomUUID();
    ApprovalRequest request;
    CatalogRevisionSource source;

    @BeforeEach void setup() {
        useCase = new CatalogRevisionUseCaseImpl(port, catalog, codec, Mappers.getMapper(CatalogRevisionTransferMapper.class), account);
        request = new ApprovalRequest();
        request.setApprovalRequestId(revisionId); request.setRequestType(CatalogRevisionPolicy.REQUEST_TYPE);
        request.setTargetSchema("catalog"); request.setTargetId(sourceId); request.setStatus(ApprovalRequestStatus.PENDING);
        request.setRequestData(new HashMap<>(Map.of("revision", "2", "phase", "PENDING", "fingerprint", "current", "fields", "{\"name\":\"Changed\"}", "originalFields", "{\"name\":\"Original\"}")));
    }
    void locked(CatalogRevisionKind kind) {
        request.setTargetTable(kind.targetTable());
        source = new CatalogRevisionSource(kind, sourceId, UUID.randomUUID(), null, "Original", "current", null, true);
        when(port.findTargetId(revisionId, kind.targetTable())).thenReturn(Optional.of(sourceId));
        when(catalog.load(kind, sourceId, null, true)).thenReturn(source);
        when(port.findByIdForUpdate(revisionId, kind.targetTable())).thenReturn(Optional.of(request));
    }
    @ParameterizedTest @EnumSource(CatalogRevisionKind.class)
    void rejectsStaleReviewForEveryKind(CatalogRevisionKind kind) {
        locked(kind);
        assertThrows(ConflictException.class, () -> useCase.transition(kind, revisionId, null, "publish", new ReviewCatalogRevisionCommand(1L, null)));
        verify(catalog, never()).publish(any(), any(), any()); verify(port, never()).save(any());
    }
    @ParameterizedTest @EnumSource(CatalogRevisionKind.class)
    void successfulReviewPublishesOnlyTheValidatedProposal(CatalogRevisionKind kind) {
        locked(kind);
        UUID publishedId = UUID.randomUUID();
        when(catalog.publish(eq(source), isNull(), eq(request))).thenReturn(publishedId);
        when(port.save(request)).thenAnswer(call -> call.getArgument(0));
        var result = useCase.transition(kind, revisionId, null, "publish", new ReviewCatalogRevisionCommand(2L, null));
        assertEquals("PUBLISHED", result.state()); assertEquals(3, result.revision()); assertEquals(publishedId, result.publishedId());
        verify(catalog).requirePublisher(kind, sourceId, null);
        var order = inOrder(catalog, port);
        order.verify(catalog).load(kind, sourceId, null, true); order.verify(port).findByIdForUpdate(revisionId, kind.targetTable());
        order.verify(catalog).publish(source, null, request); order.verify(port).save(request);
    }
    @Test void pendingEditInvalidatesReviewAndKeepsPending() {
        locked(CatalogRevisionKind.TICKET_TYPE);
        when(catalog.validate(eq(CatalogRevisionKind.TICKET_TYPE), anyMap())).thenAnswer(call -> codec.values(call.getArgument(1)));
        when(port.save(request)).thenAnswer(call -> call.getArgument(0));
        var result = useCase.save(CatalogRevisionKind.TICKET_TYPE, revisionId, null, new UpdateCatalogRevisionCommand(2L, Map.of("name", "Newest")));
        assertEquals("PENDING", result.state()); assertEquals(3, result.revision());
        verify(catalog, never()).publish(any(), any(), any());
        assertThrows(ConflictException.class, () -> useCase.transition(CatalogRevisionKind.TICKET_TYPE, revisionId, null, "publish", new ReviewCatalogRevisionCommand(2L, null)));
    }
    @Test void sourceChangedSinceCloneCannotPublish() {
        locked(CatalogRevisionKind.PRICE_RULE);
        request.getRequestData().put("fingerprint", "previous");
        assertThrows(ConflictException.class, () -> useCase.transition(CatalogRevisionKind.PRICE_RULE, revisionId, null, "publish", new ReviewCatalogRevisionCommand(2L, null)));
        verify(catalog, never()).publish(any(), any(), any());
    }
    @Test void updateCannotForgeLifecycleOrScope() {
        locked(CatalogRevisionKind.VEHICLE_TYPE);
        assertThrows(BadRequestException.class, () -> useCase.save(CatalogRevisionKind.VEHICLE_TYPE, revisionId, null, new UpdateCatalogRevisionCommand(2L, Map.of("organizationId", UUID.randomUUID().toString(), "isActive", "false"))));
        verify(port, never()).save(any());
    }
    @Test void submissionDoesNotPublishSource() {
        locked(CatalogRevisionKind.CARD_TYPE); request.getRequestData().put("phase", "DRAFT");
        when(port.save(request)).thenAnswer(call -> call.getArgument(0));
        assertEquals("PENDING", useCase.transition(CatalogRevisionKind.CARD_TYPE, revisionId, null, "submit", new ReviewCatalogRevisionCommand(2L, null)).state());
        verify(catalog, never()).publish(any(), any(), any());
    }
    @Test void senderWithoutPublicationPermissionCannotReview() {
        locked(CatalogRevisionKind.VOUCHER);
        doThrow(new AccessDeniedException("No publish permission")).when(catalog).requirePublisher(CatalogRevisionKind.VOUCHER, sourceId, null);
        assertThrows(AccessDeniedException.class, () -> useCase.transition(CatalogRevisionKind.VOUCHER, revisionId, null, "publish", new ReviewCatalogRevisionCommand(2L, null)));
        verify(catalog, never()).publish(any(), any(), any());
    }
    @Test void readPermissionCheckedBeforeListOrSourceLookup() {
        doThrow(new AccessDeniedException("No read permission")).when(account).requirePermission("CARD_TYPE_READ_ALL");
        assertThrows(AccessDeniedException.class, () -> useCase.list(CatalogRevisionKind.CARD_TYPE));
        verifyNoInteractions(port, catalog);
    }
}
