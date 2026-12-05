package com.ban.vehicle_management.application.ai.service;

import com.ban.vehicle_management.application.ai.port.in.AiMessageCitationPortIn;
import com.ban.vehicle_management.application.ai.port.out.AiMessageCitationPortOut;
import com.ban.vehicle_management.application.ai.port.out.CommonKnowledgePortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalAuditPortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalPortOut;
import com.ban.vehicle_management.application.ai.query.MessageCitationsResult;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.chatconversation.port.out.ChatConversationPortOut;
import com.ban.vehicle_management.domain.ai.model.AiMessageCitation;
import com.ban.vehicle_management.domain.ai.model.RetrievalAudit;
import com.ban.vehicle_management.domain.operations.chatmessage.model.ChatMessage;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serves persisted citations with conversation-membership authorization: a
 * caller sees citations only for messages in conversations they belong to.
 */
@Service
public class AiMessageCitationUseCaseImpl implements AiMessageCitationPortIn {

    private final CurrentAccountPortIn currentAccountPortIn;
    private final ChatConversationPortOut chatPortOut;
    private final AiMessageCitationPortOut citationPortOut;
    private final KnowledgeRetrievalAuditPortOut auditPortOut;
    private final KnowledgeRetrievalPortOut retrievalPortOut;
    private final KnowledgeAccessContextResolver accessResolver;
    private final CommonKnowledgePortOut commonKnowledge;

    public AiMessageCitationUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            ChatConversationPortOut chatPortOut,
            AiMessageCitationPortOut citationPortOut,
            KnowledgeRetrievalAuditPortOut auditPortOut, KnowledgeRetrievalPortOut retrievalPortOut,
            KnowledgeAccessContextResolver accessResolver, CommonKnowledgePortOut commonKnowledge) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.chatPortOut = chatPortOut;
        this.citationPortOut = citationPortOut;
        this.auditPortOut = auditPortOut;
        this.retrievalPortOut = retrievalPortOut;
        this.accessResolver = accessResolver;
        this.commonKnowledge = commonKnowledge;
    }

    @Override
    @Transactional(readOnly = true)
    public MessageCitationsResult citationsForMessage(UUID messageId) {
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        ChatMessage message = chatPortOut.findMessageById(messageId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tin nhắn"));
        boolean member = chatPortOut.findMember(message.getConversationId(), accountId).isPresent();
        if (!member) {
            throw new AccessDeniedException("Access is denied");
        }
        // Membership does not preserve a knowledge permission after it is revoked.
        // This endpoint has no current trusted tenant binding, so it only serves global evidence.
        List<String> currentScopes = accessResolver.resolveScopes();
        List<AiMessageCitation> citations = citationPortOut.findByMessageId(messageId).stream()
                .filter(citation -> citation.chunkId() != null && (citation.indexVersionId() != null
                        ? retrievalPortOut.areChunksEligible(null, citation.indexVersionId(), currentScopes,
                                List.of(citation.chunkId()))
                        : isEligibleCommonCitation(citation, message, currentScopes)))
                .toList();
        RetrievalAudit audit = citations.stream()
                .map(AiMessageCitation::retrievalAuditId)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .flatMap(auditPortOut::findById)
                .orElse(null);
        BigDecimal groundedConfidence = audit == null ? null : audit.groundedConfidence();
        String diagnosticCode = audit == null ? null : audit.diagnosticCode();
        boolean handoffRecommended = groundedConfidence != null
                && (groundedConfidence.compareTo(new BigDecimal("0.55")) < 0
                || "INSUFFICIENT_EVIDENCE".equals(diagnosticCode));
        return new MessageCitationsResult(
                messageId,
                citations,
                groundedConfidence,
                handoffRecommended,
                diagnosticCode
        );
    }

    private boolean isEligibleCommonCitation(AiMessageCitation citation, ChatMessage message, List<String> scopes) {
        if (scopes.isEmpty() || citation.retrievalAuditId() == null) return false;
        RetrievalAudit audit = auditPortOut.findById(citation.retrievalAuditId()).orElse(null);
        if (audit == null || !"COMMON_FAQ".equals(audit.retrievalMethod()) || audit.tenantId() != null
                || audit.activeIndexVersionId() != null || audit.sourceSnapshot() == null
                || !message.getMessageId().equals(audit.outputMessageId())
                || !message.getConversationId().equals(audit.conversationId())
                || audit.results() == null || audit.results().stream().noneMatch(result -> result.selectedForContext()
                    && citation.chunkId().equals(result.chunkId()) && citation.documentId().equals(result.documentId()))) {
            return false;
        }
        List<UUID> ids = audit.results().stream().map(RetrievalAudit.RetrievalAuditResult::chunkId).distinct().toList();
        var current = commonKnowledge.findReviewedFaqs(null, scopes, ids);
        return current.size() == ids.size() && audit.sourceSnapshot().equals(CommonKnowledgeService.fingerprint(current));
    }
}
