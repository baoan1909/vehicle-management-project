package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class KnowledgeQueryFacetsTest {
    @Test void knowledgeWorkflowAliasesStaySearchOnlyAndDoNotCreateBusinessArguments() {
        String upload="Upload tl loại gì, max bn, trùng thì sao?";
        var uploadQueries=KnowledgeQueryFacets.plan(upload);
        assertTrue(uploadQueries.getFirst().contains("dinh dang"));
        assertTrue(uploadQueries.stream().anyMatch(q->q.contains("tai lieu")));
        assertTrue(uploadQueries.size()<=KnowledgeQueryFacets.MAX_FACETS);
        assertTrue(KnowledgeQueryFacets.plan("Công việc đang chạy hoặc chờ duyệt có được chạy lại liên tục không?")
                .stream().anyMatch(q->q.contains("cong viec chay lai")));
        assertEquals(upload,VietnameseQueryNormalizer.normalize(upload).original());
        assertTrue(KnowledgeQueryFacets.plan("Đổi màu và ghép PDF").isEmpty());
        assertTrue(KnowledgeQueryFacets.plan("Chạy lại thanh toán giúp tôi").isEmpty());
        var mixed=KnowledgeQueryFacets.plan("Giải thích các bước upload tài liệu, chuẩn bị chỉ mục và catalog có bảo đảm quota không?");
        assertTrue(mixed.stream().anyMatch(q->q.contains("chi muc")));
        assertTrue(mixed.stream().anyMatch(q->q.contains("catalog")));
    }
    private HybridSearchRow row(UUID document,String title,String content,int rank) {
        return new HybridSearchRow(document,UUID.randomUUID(),title,content,null,null,"FAQ",rank,rank,BigDecimal.valueOf(.8),BigDecimal.ONE,BigDecimal.valueOf(.02),rank);
    }
    @Test void separatesQuestionAspectsWithoutChangingTheQuestionOrCreatingEntityArguments() {
        String question="Giải thích quan hệ giữa lượt gửi xe đã kết thúc, đánh giá lần đầu và cập nhật đánh giá đã có; vì sao chat không sửa review?";
        var facets=KnowledgeQueryFacets.plan(question);
        assertEquals(3,facets.size());assertTrue(facets.contains("danh gia lan dau"));assertTrue(facets.contains("cap nhat danh gia da"));
        assertTrue(question.contains("lượt gửi xe"));
        assertTrue(KnowledgeQueryFacets.plan("Tài liệu DOC_EXPIRED còn hiệu lực không?").stream().noneMatch(s->s.contains("doc_expired")));
        assertTrue(KnowledgeQueryFacets.plan("Tôi xem thông báo ở đâu?").isEmpty());
    }
    @Test void aLowerRankedEligibilityChunkCanComplementModerationAndHistory() {
        UUID reviewDoc=UUID.randomUUID(),historyDoc=UUID.randomUUID();
        var moderation=row(reviewDoc,"Đánh giá bãi xe","Chat không có công cụ sửa xóa review người khác.",1);
        var history=row(historyDoc,"Lịch sử gửi xe","Lượt gửi xe đã kết thúc khác lượt đang mở.",2);
        var eligibility=row(reviewDoc,"Đánh giá bãi xe","Đánh giá lần đầu cần lượt đủ điều kiện hoặc thanh toán hợp lệ. Cập nhật đánh giá đã có giữ một đánh giá cho mỗi khách và bãi, cần quyền sửa.",8);
        var selected=HybridEvidenceSelector.select("",List.of("danh gia lan dau","cap nhat danh gia"),List.of(moderation,history,eligibility),3,2);
        assertEquals(eligibility.chunkId(),selected.getFirst().chunkId());
        assertEquals(3,selected.size());assertEquals(List.of(1,2,3),selected.stream().map(HybridSearchRow::finalRank).toList());
        assertEquals(eligibility.fusedScore(),selected.getFirst().fusedScore());
    }
    @Test void selectorCannotAddRowsOrExceedItsDocumentAndChunkBudgets() {
        UUID document=UUID.randomUUID();var rows=List.of(row(document,"Guide","Tải tài liệu và duyệt nội dung.",1),row(document,"Guide","Tạo chỉ mục sau duyệt tài liệu.",2));
        var selected=HybridEvidenceSelector.select("",List.of("tai tai lieu","chi muc"),rows,5,1);
        assertEquals(1,selected.size());assertTrue(rows.stream().anyMatch(r->r.chunkId().equals(selected.getFirst().chunkId())));
    }
    @Test void duplicateChunkUsesAnObservedStrongerFacetRowInsteadOfLosingItsLexicalBranch() {
        var initial=row(UUID.randomUUID(),"Tri thức","Tài liệu còn hiệu lực.",8);
        var vectorOnly=new HybridSearchRow(initial.documentId(),initial.chunkId(),initial.title(),initial.content(),null,null,"FAQ",8,null,BigDecimal.valueOf(.8),null,BigDecimal.valueOf(.01),8);
        var facet=new HybridSearchRow(initial.documentId(),initial.chunkId(),initial.title(),initial.content(),null,null,"FAQ",8,1,BigDecimal.valueOf(.8),BigDecimal.valueOf(.7),BigDecimal.valueOf(.02),1);
        var selected=HybridEvidenceSelector.select("",List.of("tai lieu hieu luc"),List.of(vectorOnly,facet),5,3);
        assertEquals(1,selected.size());assertEquals(1,selected.getFirst().lexicalRank());
        assertEquals(facet.lexicalScore(),selected.getFirst().lexicalScore());assertEquals(facet.fusedScore(),selected.getFirst().fusedScore());
    }
    @Test void accentFoldingDoesNotEraseApprovalAndPublicationConcepts() {
        var facets=KnowledgeQueryFacets.plan("Giải thích các bước chờ duyệt, xuất bản và chuẩn bị chỉ mục tài liệu.");
        assertTrue(facets.contains("cho duyet"));
        assertTrue(facets.contains("xuat ban"));
        var approval=row(UUID.randomUUID(),"Tri thức","Tài liệu chờ duyệt phải được kiểm tra trước khi xuất bản.",2);
        var selected=HybridEvidenceSelector.select("",facets,List.of(approval),5,3);
        assertEquals(List.of(approval.chunkId()),selected.stream().map(HybridSearchRow::chunkId).toList());
    }
    @Test void zeroSelectionBudgetsRemainEmpty() {
        var candidate=row(UUID.randomUUID(),"Tri thức","Tài liệu chờ duyệt.",1);
        assertTrue(HybridEvidenceSelector.select("",List.of("cho duyet"),List.of(candidate),0,3).isEmpty());
        assertTrue(HybridEvidenceSelector.select("",List.of("cho duyet"),List.of(candidate),5,0).isEmpty());
    }
    @Test void originalQuestionSubjectDisambiguatesIdenticalLifecycleFacetMatches() {
        UUID document=UUID.randomUUID();
        var actions=row(document,"Quản lý tri thức","Tài liệu lưu trữ cần quyền thao tác. Chat không có công cụ kiểm tra trạng thái tài liệu.",1);
        var policy=row(document,"Quản lý tri thức","Tài liệu lưu trữ không là nguồn chính sách hiện hành. Không sửa ngày hoặc tự duyệt để né điều kiện.",6);
        var selected=HybridEvidenceSelector.select("Tài liệu đã lưu trữ có còn là nguồn chính sách hiện tại không?",List.of("tai lieu luu tru"),List.of(actions,policy),1,3);
        assertEquals(policy.chunkId(),selected.getFirst().chunkId());
    }
}
