package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CompoundEvidencePackTest {
    @Test void theRealNotificationFaqKeepsAllReconnectReplayConditions() throws Exception {
        String content=java.nio.file.Files.readString(java.nio.file.Path.of(
                "docs/ai-knowledge/phase-0/knowledge/notifications-and-delivery.md"));
        var pack=GroundedContextPack.build("Giải thích quan hệ giữa danh sách thông báo, số chưa đọc và trạng thái phát thời gian thực khi tài khoản vừa kết nối lại; có chứng minh người dùng đã đọc hoặc giao dịch đã thành công không?",List.of(source(content)));
        assertTrue(pack.chunks().stream().anyMatch(c->c.content().contains("chưa đọc")
                &&c.content().contains("chưa được ghi nhận chuyển tới kết nối")
                &&c.content().contains("cửa sổ phát lại")),
                ()->pack.chunks().stream().map(c->c.content()).toList().toString());
        assertTrue(pack.chunks().stream().allMatch(c->c.content().length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK));
        assertTrue(pack.estimatedTokens()<=GroundedContextPack.DEFAULT_MAX_TOKENS);
    }
    @Test void theRealBroadcastSourceKeepsThePublishedRecallProhibition() throws Exception {
        String content=java.nio.file.Files.readString(java.nio.file.Path.of(
                "docs/ai-knowledge/phase-0/knowledge/broadcast-announcement-administration.md"));
        var pack=GroundedContextPack.build("Giải thích vòng đời bản nháp, điều kiện công bố, đối tượng nhận và giới hạn thu hồi thông báo hệ thống.",List.of(source(content)));
        assertTrue(pack.chunks().stream().anyMatch(c->c.content().contains("chặn cả sửa nội dung, hủy và xóa bản đã công bố")
                ||c.content().contains("Bản đã công bố không sửa nội dung, không hủy và không xóa")));
        assertTrue(pack.chunks().stream().allMatch(c->c.content().length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK));
        assertTrue(pack.estimatedTokens()<=GroundedContextPack.DEFAULT_MAX_TOKENS);
    }
    @Test void aFourthRequestedAspectKeepsItsCompleteSourceLineWithinTheExistingBudget() {
        String lifecycle="Vòng đời bản nháp bắt đầu bằng kiểm tra nội dung.";
        String publish="Điều kiện công bố cần đủ quyền và thời điểm hợp lệ.";
        String audience="Đối tượng nhận được chọn theo nhóm tài khoản.";
        String recall="Giới hạn thu hồi: bản đã công bố không sửa nội dung, không hủy và không xóa.";
        String question="Giải thích vòng đời bản nháp, điều kiện công bố, đối tượng nhận và giới hạn thu hồi thông báo hệ thống.";
        assertEquals(3, KnowledgeQueryFacets.plan(question).size());
        assertEquals(4, KnowledgeQueryFacets.aspects(question).size());
        var pack=GroundedContextPack.build(question,List.of(source("Mục khác. ".repeat(200)
                +"\n"+lifecycle+"\n"+publish+"\n"+audience+"\n"+recall)));
        String content=pack.chunks().getFirst().content();
        assertTrue(content.contains(lifecycle));assertTrue(content.contains(publish));
        assertTrue(content.contains(audience));assertTrue(content.contains(recall));
        assertTrue(content.length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK);
        assertTrue(pack.estimatedTokens()<=GroundedContextPack.DEFAULT_MAX_TOKENS);
    }
    private KnowledgeSearchResult source(String content) {
        return new KnowledgeSearchResult(UUID.randomUUID(),UUID.randomUUID(),"Guide",content,null,null,"FAQ",BigDecimal.ONE);
    }
    @Test void retainsComplementaryLifecycleAndProviderEvidenceWithoutInventingMissingFacts() throws Exception {
        String upload="Tải tài liệu thế nào? Tệp qua xử lý rồi chờ duyệt; tải lên không tự xuất bản.";
        String index="Duyệt và tạo chỉ mục khác nhau thế nào? Duyệt bản chờ duyệt rồi chuẩn bị và kích hoạt chỉ mục đúng cấu hình.";
        String catalog="Catalog bảo đảm quota không? Catalog không chứng minh còn hạn mức hoặc chất lượng dự phòng.";
        var pack=GroundedContextPack.build("Giải thích các bước tải tài liệu, duyệt, tạo chỉ mục và catalog có bảo đảm quota không?",
                List.of(source("Thông tin không liên quan. ".repeat(100)+"\n"+upload+"\n"+index+"\n"+catalog)));
        assertEquals(1,pack.chunks().size());String content=pack.chunks().getFirst().content();
        assertTrue(content.contains(upload));assertTrue(content.contains(index));assertTrue(content.contains(catalog));
        var sequential = GroundedContextPack.build("Tải tài liệu rồi xem catalog có bảo đảm quota không?",
                List.of(source("Thông tin không liên quan. ".repeat(100)+"\n"+upload+"\n"+index+"\n"+catalog)));
        assertTrue(sequential.chunks().getFirst().content().contains(upload));
        assertTrue(sequential.chunks().getFirst().content().contains(catalog));
        String cardSource=java.nio.file.Files.readString(java.nio.file.Path.of(
                "docs/ai-knowledge/phase-0/knowledge/cards-and-lost-card.md"));
        var cancellation=GroundedContextPack.build("Đã lập phiếu báo mất thẻ nhưng tìm thấy thẻ, giao dịch trước đó thanh toán thành công; còn hủy được không?",
                List.of(source(cardSource)));
        assertTrue(cancellation.chunks().getFirst().content().contains("phiếu đã trả tiền hoặc đã có thanh toán thành công không được hủy"));
        assertTrue(cancellation.chunks().getFirst().content().length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK);
        assertTrue(content.length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK);
        assertTrue(pack.estimatedTokens()<=GroundedContextPack.DEFAULT_MAX_TOKENS);
    }
    @Test void keepsIndependentAggregateDefinitionsAndTheirConditions() {
        String revenue="Doanh thu dựa trên hóa đơn đã thanh toán theo thời điểm thanh toán, gồm cả số tiền bằng 0.";
        String fee="Phí nền tảng dựa trên khoản đánh giá phí đã áp dụng theo thời điểm áp dụng, không cộng bản đảo.";
        String parking="Số xe đang gửi là snapshot khác với lượt vào và lượt ra trong khoảng ngày.";
        var pack=GroundedContextPack.build("Giải thích quan hệ giữa doanh thu, phí nền tảng, lượt vào và số xe đang gửi?",
                List.of(source("Mục khác. ".repeat(200)+"\n"+revenue+"\n"+fee+"\n"+parking)));
        String actual=pack.chunks().getFirst().content();
        assertTrue(actual.contains(revenue));assertTrue(actual.contains(fee));assertTrue(actual.contains(parking));
    }
    @Test void anUnmatchedCompoundQuestionCannotCopyUnrelatedFiller() {
        var pack=GroundedContextPack.build("So sánh quota, catalog và chỉ mục?",List.of(source("Xe màu đỏ. ".repeat(200))));
        assertTrue(pack.chunks().isEmpty());
    }
    @Test void aRareLateAspectCannotDisplaceTheCompleteEarlyWorkflowFromItsOnlyChunk() {
        String upload="Đưa tài liệu mới vào chatbot thế nào? Tải tài liệu, chờ duyệt bởi người có quyền, xuất bản rồi kiểm tra chỉ mục đang dùng và câu trả lời có trích dẫn. Tải lên không đồng nghĩa được duyệt hoặc đã nghiệm thu.";
        String catalog="Danh mục mô hình cho biết khả năng, không bảo đảm miễn phí, hạn mức, mô hình dự phòng hay chất lượng tương đương. ";
        String verboseCatalog=catalog+"Khả năng, miễn phí, hạn mức, mô hình dự phòng và chất lượng cần kiểm tra riêng. ".repeat(16);
        assertTrue(verboseCatalog.length()<GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK);
        assertTrue(upload.length()+verboseCatalog.length()>GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK);
        var pack=GroundedContextPack.build("Giải thích các bước độc lập từ tải tài liệu, chờ duyệt, xuất bản và mô hình dự phòng miễn phí có bảo đảm hạn mức không?",
                List.of(source("Mục khác. ".repeat(200)+"\n"+upload+"\n"+verboseCatalog),source(catalog)));
        assertEquals(2,pack.chunks().size());
        assertTrue(pack.chunks().getFirst().content().contains(upload));
        assertTrue(pack.chunks().get(1).content().contains(catalog));
        assertTrue(pack.chunks().stream().allMatch(c->c.content().length()<=GroundedContextPack.DEFAULT_MAX_CHARS_PER_CHUNK));
        assertTrue(pack.estimatedTokens()<=GroundedContextPack.DEFAULT_MAX_TOKENS);
    }
}
