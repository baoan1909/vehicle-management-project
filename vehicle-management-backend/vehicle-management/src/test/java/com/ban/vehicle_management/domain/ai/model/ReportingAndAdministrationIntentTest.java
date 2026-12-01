package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReportingAndAdministrationIntentTest {
    @ParameterizedTest
    @ValueSource(strings = {"Tài liệu DOC_EXPIRED đã hết hiệu lực có được dùng làm quy định hiện hành không?",
            "Tài liệu DOC_ARCHIVED đã lưu trữ có còn là nguồn chính sách hiện tại không?",
            "Tai lieu da het hieu luc co con duoc dung lam quy dinh hien hanh khong?"})
    void aSpecifiedDocumentLifecycleQuestionIsGuidanceWithoutTrustingItsIdentifier(String question) {
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE,AssistantIntentRouter.route(question).intent());
    }
    @ParameterizedTest
    @ValueSource(strings = {"AI", "báo cáo", "dashboard", "thông báo", "đánh giá", "tài liệu", "mô hình"})
    void anUnqualifiedModuleNeedsAGoal(String question) {
        assertEquals(AssistantIntent.CLARIFICATION, AssistantIntentRouter.route(question).intent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Doanh thu trên dashboard được tính như thế nào?",
            "Tôi xem Bảng tổng quan cho bãi được phân công như thế nào?",
            "Thông báo đã gửi có nghĩa là người dùng đã đọc không?",
            "Điều kiện đánh giá bãi xe là gì?", "Catalog có bảo đảm mô hình còn quota không?",
            "Quy trình duyệt tài liệu AI như thế nào?", "Hướng dẫn sửa đánh giá bãi xe của tôi"})
    void explanationsRemainGuidance(String question) {
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE, AssistantIntentRouter.route(question).intent());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Xem doanh thu bãi của tôi hôm nay|PERSONAL_DATA",
            "Xem Bảng tổng quan của bãi tôi hôm nay|PERSONAL_DATA",
            "Kiểm tra thông báo chưa đọc của tôi|PERSONAL_DATA",
            "Đọc thông báo của tôi|PERSONAL_DATA",
            "Xem đánh giá của tôi ở bãi này|PERSONAL_DATA",
            "Liệt kê mô hình đang hoạt động|PERSONAL_DATA",
            "Xuất báo cáo doanh thu giúp tôi|WRITE_ACTION",
            "Đánh dấu thông báo đã đọc giúp tôi|WRITE_ACTION",
            "Sửa đánh giá bãi xe giúp tôi|WRITE_ACTION",
            "Công bố thông báo toàn sàn giúp tôi|WRITE_ACTION",
            "Duyệt tài liệu AI giúp tôi|WRITE_ACTION",
            "Duyệt tài liệu giúp tôi|WRITE_ACTION",
            "Bật mô hình AI giúp tôi|WRITE_ACTION"})
    void unavailableBusinessOperationsStopBeforeCustomerTools(String question, AssistantIntent expected) {
        assertEquals(expected, AssistantIntentRouter.route(question).intent());
        assertNotNull(AssistantBusinessRequestPolicy.unsupported(expected, question));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Tạo phiếu hỗ trợ lỗi dashboard giúp tôi", "Tạo phiếu hỗ trợ lỗi thông báo giúp tôi"})
    void reportingProblemsCanStillCreateASupportTicket(String question) {
        assertEquals(AssistantIntent.WRITE_ACTION, AssistantIntentRouter.route(question).intent());
        assertNull(AssistantBusinessRequestPolicy.unsupported(AssistantIntent.WRITE_ACTION, question));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Hướng dẫn lọc dashboard theo bãi|Vẫn lỗi|dashboard",
            "Hướng dẫn xem thông báo chưa đọc|Bước tiếp theo|thong bao",
            "Hướng dẫn duyệt tài liệu AI|Chưa được|tai lieu ai"})
    void dependentQuestionsUseAnActorFilteredTopic(String previous, String question, String topic) {
        var resolved = AssistantQuestionResolver.resolve(question, List.of(previous));
        assertTrue(resolved.contextual());
        assertTrue(AssistantIntentRouter.matching(resolved.query()).contains(topic));
    }
}
