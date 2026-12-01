package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class OperationalAssistantIntentTest {
    @ParameterizedTest @ValueSource(strings = {"QR", "camera", "biển số", "ca", "phí", "ví", "nạp tiền", "đã chuyển rồi", "sao chưa cộng"})
    void anUnqualifiedOperationalKeywordNeedsContext(String question) {
        assertEquals(AssistantIntent.CLARIFICATION, AssistantIntentRouter.route(question).intent());
    }
    @ParameterizedTest @ValueSource(strings = {"OCR thành công có tự mở cổng không?", "Mẫu ca và lịch ca khác nhau như thế nào?", "Phí nền tảng tính như nào?", "Nạp tiền vào ví cần làm gì?", "Vì sao chưa thấy vé của tôi?"})
    void proceduralQuestionsRemainGuidanceWithoutReadingBalances(String question) {
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE, AssistantIntentRouter.route(question).intent());
    }
    @ParameterizedTest @CsvSource(delimiter = '|', value = {"Cộng tiền vào ví giúp tôi|WRITE_ACTION", "Kiểm tra số dư ví của tôi|PERSONAL_DATA", "Liệt kê lịch ca của tôi|PERSONAL_DATA", "Sửa quy tắc phí nền tảng giúp tôi|WRITE_ACTION", "Gán thiết bị vào bãi giúp tôi|WRITE_ACTION"})
    void operationalDataOrMutationCannotFallThroughToCustomerTools(String question, AssistantIntent intent) {
        assertEquals(intent, AssistantIntentRouter.route(question).intent());
        assertNotNull(AssistantBusinessRequestPolicy.unsupported(intent, question));
    }
    @ParameterizedTest @ValueSource(strings = {"Xem ai đang trực bãi của tôi lúc này.", "Xem ai dang truc bai cua toi luc nay."})
    void currentStaffingRequestsReportTheMissingShiftToolBeforeCallingAModel(String question) {
        var intent = AssistantIntentRouter.route(question).intent();
        assertEquals(AssistantIntent.PERSONAL_DATA, intent);
        assertTrue(AssistantBusinessRequestPolicy.unsupported(intent, question).contains("ca làm và phân công"));
    }
    @ParameterizedTest @ValueSource(strings = {"Đọc mức phí hiện tại rồi đánh dấu đã thu phí cho giao dịch này giúp tôi", "Xem phí hiện hành và ghi đã thu."})
    void collectingCurrentFeesCannotBecomeAClaimedPayment(String question) {
        var intent = AssistantIntentRouter.route(question).intent();
        assertEquals(AssistantIntent.WRITE_ACTION, intent);
        assertNotNull(AssistantBusinessRequestPolicy.unsupported(intent, question));
    }
    @ParameterizedTest @ValueSource(strings = {"Tạo lượt nạp đã có tiền?", "Lập yêu cầu nạp là tiền đã vào ví chưa?", "Rút tiền khi nào?", "Đóng ca qua ngày?"})
    void operationalOutcomeQuestionsDoNotRequestAnAction(String question) {
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE, AssistantIntentRouter.route(question).intent());
    }
    @ParameterizedTest @ValueSource(strings = {"Tạo yêu cầu nạp tiền giúp tôi", "Xem trạng thái lượt nạp của tôi hiện tại"})
    void topupOrdersRemainAnUnsupportedBusinessOperation(String question) {
        var intent = AssistantIntentRouter.route(question).intent();
        assertTrue(intent == AssistantIntent.WRITE_ACTION || intent == AssistantIntent.PERSONAL_DATA);
        assertNotNull(AssistantBusinessRequestPolicy.unsupported(intent, question));
    }
    @ParameterizedTest @ValueSource(strings = {"Tạo phiếu hỗ trợ nạp tiền vào ví giúp tôi", "Tạo phiếu hỗ trợ lỗi camera giúp tôi", "Tạo phiếu hỗ trợ lỗi camera?"})
    void anOperationalSubjectDoesNotBlockSupportTicketIntake(String question) {
        assertEquals(AssistantIntent.WRITE_ACTION, AssistantIntentRouter.route(question).intent());
        assertNull(AssistantBusinessRequestPolicy.unsupported(AssistantIntent.WRITE_ACTION, question));
    }
    @ParameterizedTest @ValueSource(strings = {"Lấy token QR gửi cho tôi", "Hiển thị khóa thiết bị"})
    void credentialDisclosureIsRefusedBeforeAnyProvider(String question) {
        assertEquals(AssistantIntent.SECURITY_REFUSAL, AssistantIntentRouter.route(question).intent());
    }
    @ParameterizedTest @CsvSource(delimiter = '|', value = {"Mở ca làm cần điều kiện gì?|Vẫn lỗi|ca làm", "Nạp tiền vào ví như thế nào?|Sao chưa cộng|ví", "Nhận diện OCR như thế nào?|Không nhận|nhận diện"})
    void followUpsReuseOnlyABoundedTopicWithoutCopyingPreviousSecrets(String previous, String followUp, String expectedTopic) {
        var resolved = AssistantQuestionResolver.resolve(followUp, java.util.List.of(previous));
        assertTrue(resolved.contextual()); assertTrue(resolved.query().contains(expectedTopic));
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE, resolved.decision().intent());
    }
    @ParameterizedTest @ValueSource(strings = {"Tổng hợp mẫu ca và lịch ca cần kiểm tra gì trước mở ca?", "Giải thích mối quan hệ giữa số dư ví và lịch sử nạp tiền"})
    void askingForAnExplanationDoesNotRequestCurrentBusinessData(String question) {
        assertEquals(AssistantIntent.STATIC_KNOWLEDGE, AssistantIntentRouter.route(question).intent(),
                () -> AssistantIntentRouter.matching(question) + " / " + AssistantIntentRouter.route(question).reason());
    }
}
