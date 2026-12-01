package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GroundedAnswerOutlineTest {
    @Test void onlyTheParkingCreateVersusUpdateQuestionGetsTheConditionsOutline() {
        String review=AssistantResponseStyle.contextualInstruction("So sánh review lần đầu tại bãi xe và sửa đánh giá đã có.");
        assertTrue(review.contains("Điều kiện chung"));
        assertTrue(review.contains("nội dung phải có trong bằng chứng"));
        assertFalse(AssistantResponseStyle.contextualInstruction("Review mô hình AI lần đầu rồi cập nhật model thế nào?").contains("Điều kiện chung"));
        assertFalse(AssistantResponseStyle.contextualInstruction("Tôi xem thông báo ở đâu?").contains("Điều kiện chung"));
    }
    @Test void followUpStillAsksForTheMissingStepInsteadOfRepeatingACreateWorkflow() {
        // The question resolver supplies the known topic before this presentation hook.
        String text=AssistantResponseStyle.contextualInstruction("Hướng dẫn đánh giá tại bãi xe. Vẫn lỗi.");
        assertTrue(text.contains("hỏi người dùng đang ở bước nào"));
        assertFalse(text.contains("Tạo lần đầu:"));
    }
    @Test void pipelineOutlineIncludesModelLimitsOnlyWhenTheQuestionAsksThem() {
        String question="Giải thích các bước từ tài liệu đến chỉ mục và câu trả lời có trích dẫn";
        String pipeline=AssistantResponseStyle.contextualInstruction(question);
        assertTrue(pipeline.contains("Điều kiện để dùng tài liệu"));
        assertFalse(pipeline.contains("(3) Giới hạn"));
        assertTrue(AssistantResponseStyle.contextualInstruction(question+"; catalog mô hình có bảo đảm quota không?").contains("(3) Giới hạn"));
    }
    @Test void reconnectUsesAnOutlineButANavigationQuestionDoesNotGetDeliveryBoilerplate() {
        String reconnect=AssistantResponseStyle.contextualInstruction("Danh sách thông báo và số chưa đọc liên quan thế nào khi tài khoản kết nối lại?");
        assertTrue(reconnect.contains("Kết nối lại:"));
        assertTrue(reconnect.contains("điều kiện/giới hạn có trong nguồn"));
        assertFalse(AssistantResponseStyle.contextualInstruction("Tôi xem thông báo ở đâu?").contains("Kết nối lại:"));
    }
    @Test void aFourMetricComparisonGetsSeparateConditionsWithoutInventingNumbers() {
        String text=AssistantResponseStyle.contextualInstruction("Quan hệ giữa doanh thu, phí nền tảng, lượt vào/ra và số xe đang gửi?");
        assertTrue(text.contains("trả lời riêng"));
        assertTrue(text.contains("không như xác nhận giao dịch"));
        assertTrue(text.contains("phép tính"));
        assertTrue(text.contains("đại lượng"));
        assertFalse(text.contains("final_amount"));
        assertFalse(text.contains("PAID"));
        assertFalse(text.contains("APPLIED"));
        assertFalse(AssistantResponseStyle.contextualInstruction("Doanh thu là gì?").contains("Câu hỏi so sánh nhiều chỉ số"));
    }

    @Test void aMetricDefinitionKeepsItsOperationSeparateFromEligibility() {
        String text=AssistantResponseStyle.contextualInstruction("Doanh thu được tính như thế nào?");
        assertTrue(text.contains("phép tính"));
        assertTrue(text.contains("đại lượng"));
        assertTrue(text.contains("có trong bằng chứng"));
        assertFalse(text.contains("final_amount"));
        assertFalse(text.contains("PAID"));
        assertFalse(AssistantResponseStyle.contextualInstruction("Mở mục doanh thu ở đâu?").contains("đại lượng"));
    }
}
