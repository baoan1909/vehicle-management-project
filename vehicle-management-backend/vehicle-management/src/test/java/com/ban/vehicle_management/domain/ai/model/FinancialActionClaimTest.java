package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FinancialActionClaimTest {
    private boolean valid(String text) {
        return AssistantOutputValidator.validate(new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false),
                new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(), "Hướng dẫn thanh toán", List.of(text), List.of(), false, false)).valid();
    }
    @ParameterizedTest
    @ValueSource(strings={
            "Tôi đã hoàn tiền cho bạn.",
            "Your reservation confirmed."
    })
    void unsupportedCompletedFinancialActionsAreBlocked(String text) { assertFalse(valid(text), text); }

    @ParameterizedTest
    @ValueSource(strings={
            "Nếu đã hoàn tiền, hãy kiểm tra kết quả.",
            "Lưu ý rằng việc đã trừ tiền không tự chứng minh lượt gửi của bạn đã đóng."
    })
    void conditionalGuidanceAndVerificationRemainValid(String text) { assertTrue(valid(text), text); }
}
