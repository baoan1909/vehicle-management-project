package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GroundedKnowledgeSessionTest {
    private final UUID index = UUID.randomUUID();

    @Test void addsEvidenceWithoutReassigningExistingCitationsAndRetainsItsAudit() {
        var original = result("Nạp ví", "Yêu cầu nạp tiền chưa cộng số dư.");
        var extra = result("Thanh toán ví", "Chỉ trả hóa đơn của chính khách hàng, chưa thanh toán và đủ số dư khả dụng.");
        var first = retrieval(original);
        var second = retrieval(extra);
        var session = new GroundedKnowledgeSession(first, GroundedContextPack.build("nạp ví", first.results()));
        var supplied = session.supplement("điều kiện thanh toán ví", second);
        assertEquals("C1", session.pack().chunks().getFirst().label());
        assertEquals(original.chunkId(), session.pack().chunks().getFirst().chunkId());
        assertEquals("C2", supplied.chunks().getFirst().label());
        assertTrue(supplied.text().contains("chưa thanh toán"));
        assertSame(second, session.retrievalFor(extra.chunkId()));
        assertSame(first, session.retrievalFor(original.chunkId()));
        assertThrows(IllegalStateException.class, () -> session.supplement("tìm tiếp", second));
    }

    @Test void anotherPassageOfTheSameChunkKeepsItsOriginalCitation() {
        String content = "Nạp ví: tạo yêu cầu nạp chưa làm tăng số dư.\n" + "Thông tin hướng dẫn chung. ".repeat(100)
                + "\nĐiều kiện thanh toán hóa đơn bằng ví: hóa đơn của chính khách hàng, chưa thanh toán và đủ số dư khả dụng.";
        var source = result("Ví", content);
        var initial = retrieval(source);
        var initialPack = new GroundedContextPack.ContextPack(List.of(new GroundedContextPack.PackChunk(
                "C1", source.chunkId(), source.documentId(), source.title(), "Tạo yêu cầu nạp chưa làm tăng số dư.")), 20, true, "[C1] Tạo yêu cầu nạp chưa làm tăng số dư.");
        var session = new GroundedKnowledgeSession(initial, initialPack);
        var supplied = session.supplement("điều kiện thanh toán hóa đơn bằng ví", retrieval(source));
        assertEquals(1, session.pack().chunks().size());
        assertEquals("C1", supplied.chunks().getFirst().label());
        assertTrue(session.pack().chunks().getFirst().content().contains("chưa thanh toán"));
    }

    @Test void changedIndexOrInsufficientEvidenceCannotIntroduceNewCitations() {
        var first = retrieval(result("Nguồn", "Thông tin hợp lệ."));
        var session = new GroundedKnowledgeSession(first, GroundedContextPack.build("thông tin", first.results()));
        var extra = result("Thiếu căn cứ", "Không được coi điểm thấp là đủ căn cứ.");
        var weak = new KnowledgeRetrievalResult(null, index, List.of(extra), UUID.randomUUID(), BigDecimal.ZERO, false, null, null);
        assertTrue(session.supplement("thông tin", weak).chunks().isEmpty());
        assertEquals(1, session.pack().chunks().size());
        var changed = new GroundedKnowledgeSession(first, GroundedContextPack.build("thông tin", first.results()));
        assertThrows(IllegalStateException.class, () -> changed.supplement("thông tin", KnowledgeRetrievalResult.ok(UUID.randomUUID(), List.of(extra))));
        assertEquals(1, changed.pack().chunks().size());
    }

    @Test void allowsReviewedIndexIndependentFaqProvenanceWithinTheSupplementBudget() {
        var first = retrieval(result("Nguồn", "Thông tin nguồn ban đầu."));
        var session = new GroundedKnowledgeSession(first, GroundedContextPack.build("thông tin", first.results()));
        var faq = result("Hỏi đáp đã duyệt", "Điều kiện thanh toán hóa đơn bằng ví: đủ số dư khả dụng.");
        var direct = new KnowledgeRetrievalResult(null, null, List.of(faq), UUID.randomUUID(), BigDecimal.ONE, true,
                null, null, "COMMON_FAQ", "reviewed-snapshot", "Điều kiện đã duyệt.");
        var supplied = session.supplement("điều kiện thanh toán bằng ví", direct);
        assertEquals("C2", supplied.chunks().getFirst().label());
        assertSame(direct, session.retrievalFor(faq.chunkId()));
        assertTrue(supplied.estimatedTokens() <= 1200);
        assertTrue(supplied.chunks().size() <= 3);
    }

    @Test void capsAdditionalEvidenceEvenWhenTheToolReturnsMoreChunks() {
        var first = retrieval(result("Nguồn", "Thông tin xe vào làn IN."));
        var session = new GroundedKnowledgeSession(first, GroundedContextPack.build("xe vào", first.results()));
        var rows = java.util.stream.IntStream.range(0, 5)
                .mapToObj(i -> result("Xe ra " + i, "Xe ra làn OUT, nhân viên kiểm tra điều kiện xe ra tại bãi."))
                .toList();
        var additional = KnowledgeRetrievalResult.ok(index, rows);
        var supplied = session.supplement("điều kiện xe ra", additional);
        assertEquals(3, supplied.chunks().size());
        assertEquals(4, session.pack().chunks().size());
        assertTrue(session.pack().estimatedTokens() <= session.initialPack().estimatedTokens() + 1200);
    }

    private KnowledgeRetrievalResult retrieval(KnowledgeSearchResult result) {
        return new KnowledgeRetrievalResult(null, index, List.of(result), UUID.randomUUID(), BigDecimal.ONE, true, null, null);
    }

    private KnowledgeSearchResult result(String title, String content) {
        return new KnowledgeSearchResult(UUID.randomUUID(), UUID.randomUUID(), title, content, null, 1, title, BigDecimal.ONE);
    }
}
