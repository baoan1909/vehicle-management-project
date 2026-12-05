package com.ban.vehicle_management.application.ai.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.accesscontrol.subscription.port.in.SubscriptionPortIn;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.supportticket.port.in.SupportTicketPortIn;
import com.ban.vehicle_management.domain.ai.policy.AiToolRegistry;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class AiToolExecutionServiceTest {

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;
    @Mock
    private SupportTicketPortIn supportTicketPortIn;
    @Mock
    private SubscriptionPortIn subscriptionPortIn;
    @Mock
    private com.ban.vehicle_management.application.people.customervehicle.port.in.CustomerVehiclePortIn customerVehiclePortIn;
    @Mock
    private com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingSessionPortIn parkingSessionPortIn;
    @Mock
    private KnowledgeRetrievalService retrievalService;
    @Mock
    private KnowledgeAccessContextResolver accessContextResolver;

    private AiToolExecutionService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new AiToolExecutionService(
                new AiToolRegistry(), currentAccountPortIn, supportTicketPortIn, subscriptionPortIn,
                customerVehiclePortIn, parkingSessionPortIn,
                retrievalService, accessContextResolver, objectMapper);
    }

    @Test
    void typedKnowledgeLookupChecksPermissionBeforeRetrieval() throws Exception {
        doThrow(new AccessDeniedException("revoked")).when(currentAccountPortIn).requirePermission("SUPPORT_WIDGET_ACCESS_OWN");
        var arguments = objectMapper.readTree("{\"query\":\"quy trình xe vào\"}");
        assertThrows(AccessDeniedException.class, () -> service.searchKnowledgeForAssistant(arguments,
                com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalContext.global()));
        verifyNoInteractions(retrievalService, accessContextResolver);
    }

    @Test
    void modelArgumentsCannotSupplyTheirOwnKnowledgeScope() throws Exception {
        var arguments = objectMapper.readTree("{\"query\":\"quy trình xe vào\",\"scope\":\"ADMIN\"}");
        assertThrows(BadRequestException.class, () -> service.searchKnowledgeForAssistant(arguments,
                com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalContext.global()));
        verifyNoInteractions(retrievalService, accessContextResolver);
    }

    @Test
    void typedKnowledgeLookupPreservesContextAndServerResolvedScopes() throws Exception {
        var context = new com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalContext(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null);
        var expected = com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalResult.empty("NO_MATCH");
        when(accessContextResolver.resolveScopes()).thenReturn(List.of("PUBLIC"));
        when(retrievalService.search(context, "quy trình xe vào", List.of("PUBLIC"), 5)).thenReturn(expected);
        org.junit.jupiter.api.Assertions.assertSame(expected, service.searchKnowledgeForAssistant(
                objectMapper.readTree("{\"query\":\"quy trình xe vào\"}"), context));
        verify(currentAccountPortIn).requirePermission("SUPPORT_WIDGET_ACCESS_OWN");
        verify(retrievalService).search(context, "quy trình xe vào", List.of("PUBLIC"), 5);
    }

    @Test
    void assistantWorkerShouldExecuteAuthorizedPersonalReadTool() throws Exception {
        when(supportTicketPortIn.getMyTickets(null, null, 20)).thenReturn(List.of());

        AiToolExecutionService.ToolExecutionResult result = service.executeFromAssistantWorker(
                "list_my_support_tickets", objectMapper.readTree("{}"));

        assertTrue(result.responseJson().contains("Bạn chưa có phiếu hỗ trợ phù hợp"));
        assertTrue(result.sensitive());
        verify(currentAccountPortIn).requirePermission("SUPPORT_TICKET_READ_OWN");
        verify(supportTicketPortIn).getMyTickets(null, null, 20);
    }

    @Test
    void assistantWorkerShouldNeverExecuteWriteToolWithoutConfirmationFlow() throws Exception {
        String arguments = """
                {"categoryId":"%s","title":"Cần hỗ trợ","content":"Nội dung cần hỗ trợ"}
                """.formatted(UUID.randomUUID());

        assertThrows(BadRequestException.class, () -> service.executeFromAssistantWorker(
                "create_support_ticket", objectMapper.readTree(arguments)));

        verify(currentAccountPortIn).requirePermission("SUPPORT_TICKET_CREATE_OWN");
    }

    @Test
    void revokedBusinessPermissionFailsClosedAtWorkerExecutionTime() throws Exception {
        doThrow(new AccessDeniedException("revoked"))
                .when(currentAccountPortIn).requirePermission("SUBSCRIPTION_READ_OWN");

        assertThrows(AccessDeniedException.class, () -> service.executeFromAssistantWorker(
                "get_my_subscription_status", objectMapper.readTree("{}")));

        verifyNoInteractions(subscriptionPortIn);
    }
}
