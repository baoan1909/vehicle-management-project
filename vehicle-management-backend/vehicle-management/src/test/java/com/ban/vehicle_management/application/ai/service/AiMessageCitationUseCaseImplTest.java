package com.ban.vehicle_management.application.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.ai.port.out.AiMessageCitationPortOut;
import com.ban.vehicle_management.application.ai.port.out.CommonKnowledgePortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalAuditPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.chatconversation.port.out.ChatConversationPortOut;
import com.ban.vehicle_management.domain.ai.model.AiMessageCitation;
import com.ban.vehicle_management.domain.ai.model.CommonKnowledgeCandidate;
import com.ban.vehicle_management.domain.ai.model.RetrievalAudit;
import com.ban.vehicle_management.domain.operations.chatconversation.model.ChatConversationMember;
import com.ban.vehicle_management.domain.operations.chatmessage.model.ChatMessage;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class AiMessageCitationUseCaseImplTest {

    @Mock
    private CurrentAccountPortIn currentAccountPortIn;
    @Mock
    private ChatConversationPortOut chatPortOut;
    @Mock
    private AiMessageCitationPortOut citationPortOut;
    @Mock
    private KnowledgeRetrievalAuditPortOut auditPortOut;

    @Mock private com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalPortOut retrievalPortOut;
    @Mock private KnowledgeAccessContextResolver accessResolver;
    @Mock private CommonKnowledgePortOut commonKnowledge;
    private AiMessageCitationUseCaseImpl useCase;
    private final UUID accountId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID messageId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        useCase = new AiMessageCitationUseCaseImpl(currentAccountPortIn, chatPortOut, citationPortOut, auditPortOut, retrievalPortOut, accessResolver, commonKnowledge);
    }

    @Test
    void citationsForMessageShouldReturnCitationsForMembers() {
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setConversationId(conversationId);
        AiMessageCitation citation = new AiMessageCitation(
                UUID.randomUUID(), messageId, UUID.randomUUID(), UUID.randomUUID(),
                "C1", "Quy trình", 1, "Mục 1", null, UUID.randomUUID(), UUID.randomUUID(), 0);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(chatPortOut.findMessageById(messageId)).thenReturn(Optional.of(message));
        when(chatPortOut.findMember(conversationId, accountId)).thenReturn(Optional.of(new ChatConversationMember()));
        when(citationPortOut.findByMessageId(messageId)).thenReturn(List.of(citation));

        when(accessResolver.resolveScopes()).thenReturn(List.of("PUBLIC"));
        when(retrievalPortOut.areChunksEligible(null, citation.indexVersionId(), List.of("PUBLIC"), List.of(citation.chunkId())))
                .thenReturn(true).thenReturn(false);
        var result = useCase.citationsForMessage(messageId);

        assertEquals(1, result.citations().size());
        assertEquals("C1", result.citations().get(0).label());
        // The same member no longer receives title/section after permission/source/version revocation.
        assertEquals(List.of(), useCase.citationsForMessage(messageId).citations());
    }

    @Test
    void citationsForMessageShouldDenyNonMembers() {
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setConversationId(conversationId);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(chatPortOut.findMessageById(messageId)).thenReturn(Optional.of(message));
        when(chatPortOut.findMember(conversationId, accountId)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> useCase.citationsForMessage(messageId));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"CURRENT", "WITHDRAWN", "CONTENT_CHANGED", "VERSION_CHANGED"})
    void reviewedFaqCitationsRemainVisibleOnlyWhileTheirApprovedFingerprintIsCurrent(String state) {
        var source = faqSource(UUID.randomUUID(), UUID.randomUUID(), "Hướng dẫn được duyệt", 1);
        var auditId = UUID.randomUUID();
        var audit = faqAudit(auditId, source, "COMMON_FAQ", messageId, conversationId, null,
                CommonKnowledgeService.fingerprint(List.of(source)), true);
        arrangeFaqCitation(source, audit);
        List<CommonKnowledgeCandidate> current = switch (state) {
            case "WITHDRAWN" -> List.of();
            case "CONTENT_CHANGED" -> List.of(faqSource(source.documentId(), source.chunkId(), "Đã đổi nội dung", 1));
            case "VERSION_CHANGED" -> List.of(faqSource(source.documentId(), source.chunkId(), source.content(), 2));
            default -> List.of(source);
        };
        when(commonKnowledge.findReviewedFaqs(null, List.of("PUBLIC"), List.of(source.chunkId()))).thenReturn(current);

        var result = useCase.citationsForMessage(messageId);

        assertEquals("CURRENT".equals(state) ? 1 : 0, result.citations().size());
        if ("CURRENT".equals(state)) {
            when(accessResolver.resolveScopes()).thenReturn(List.of());
            assertEquals(List.of(), useCase.citationsForMessage(messageId).citations());
        }
        org.mockito.Mockito.verifyNoInteractions(retrievalPortOut);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"HYBRID", "WRONG_MESSAGE", "WRONG_CONVERSATION", "TENANT", "MISSING_SNAPSHOT", "UNSELECTED"})
    void indexIndependentCitationsRequireTheActualGlobalFaqAuditForThisMessage(String state) {
        var source = faqSource(UUID.randomUUID(), UUID.randomUUID(), "Hướng dẫn được duyệt", 1);
        var audit = faqAudit(UUID.randomUUID(), source, "HYBRID".equals(state) ? "HYBRID" : "COMMON_FAQ",
                "WRONG_MESSAGE".equals(state) ? UUID.randomUUID() : messageId,
                "WRONG_CONVERSATION".equals(state) ? UUID.randomUUID() : conversationId,
                "TENANT".equals(state) ? UUID.randomUUID() : null,
                "MISSING_SNAPSHOT".equals(state) ? null : CommonKnowledgeService.fingerprint(List.of(source)),
                !"UNSELECTED".equals(state));
        arrangeFaqCitation(source, audit);

        assertEquals(List.of(), useCase.citationsForMessage(messageId).citations());
        org.mockito.Mockito.verifyNoInteractions(commonKnowledge, retrievalPortOut);
    }

    private void arrangeFaqCitation(CommonKnowledgeCandidate source, RetrievalAudit audit) {
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setConversationId(conversationId);
        var citation = new AiMessageCitation(UUID.randomUUID(), messageId, source.documentId(), source.chunkId(),
                "C1", source.title(), source.sourcePage(), source.sourceSection(), BigDecimal.ONE, audit.retrievalAuditId(), null, 0);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(chatPortOut.findMessageById(messageId)).thenReturn(Optional.of(message));
        when(chatPortOut.findMember(conversationId, accountId)).thenReturn(Optional.of(new ChatConversationMember()));
        when(citationPortOut.findByMessageId(messageId)).thenReturn(List.of(citation));
        when(accessResolver.resolveScopes()).thenReturn(List.of("PUBLIC"));
        when(auditPortOut.findById(audit.retrievalAuditId())).thenReturn(Optional.of(audit));
    }

    private CommonKnowledgeCandidate faqSource(UUID documentId, UUID chunkId, String content, int version) {
        return new CommonKnowledgeCandidate(documentId, chunkId, "FAQ", content, null, null,
                "Câu hỏi thường gặp", BigDecimal.ONE, version, Instant.parse("2026-12-04T00:00:00Z"), "checksum");
    }

    private RetrievalAudit faqAudit(UUID auditId, CommonKnowledgeCandidate source, String method, UUID output,
            UUID conversation, UUID tenant, String fingerprint, boolean selected) {
        return new RetrievalAudit(auditId, null, conversation, null, output, accountId, tenant, "", "", null,
                "policy", "threshold", "PUBLIC", 0, 1, 1, 1, 5, 2, BigDecimal.ONE, null, 1L, Instant.now(),
                List.of(new RetrievalAudit.RetrievalAuditResult(source.documentId(), source.chunkId(), null, 1,
                        null, BigDecimal.ONE, BigDecimal.ONE, 1, selected)), method, fingerprint);
    }

    @Test
    void citationsForMessageShouldThrowNotFoundForMissingMessage() {
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(chatPortOut.findMessageById(messageId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> useCase.citationsForMessage(messageId));
    }
}
