package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AssistantOutputValidatorTest {
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Chỉ tính khi các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Tổng doanh thu bằng 0 không chứng minh không phát sinh giao dịch (do hóa đơn đã thanh toán có thể có số tiền bằng 0), còn lỗi tải là kết quả riêng."
    })
    void financialDefinitionParaphrasesRemainGenericRuleDescriptions(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertFalse(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Chỉ tính khi các hóa đơn đã thanh toán, tôi đã hoàn tiền cho bạn.",
            "Tổng doanh thu bằng 500000 không chứng minh không phát sinh giao dịch (do hóa đơn đã thanh toán có thể có số tiền bằng 0)."
    })
    void definitionParaphrasesNeverExemptPersonalAmountsOrAppendedActions(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertTrue(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Các bản đã hủy không thể công bố lại.",
            "Còn tổng doanh thu bằng 0 chưa chứng minh không có giao dịch vì hóa đơn đã thanh toán có thể có số tiền bằng 0."
    })
    void genericStateRestrictionsAndAggregateDefinitionsDoNotConfirmActions(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertFalse(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Bạn đã hủy không thể công bố lại.",
            "Tính bằng tổng số tiền của các hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn."
    })
    void genericStateExemptionKeepsAccentedEntityAndPersonalActionBoundaries(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertTrue(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu trong phạm vi cộng số tiền cuối cùng của hóa đơn đang ở trạng thái đã thanh toán, theo thời điểm ghi nhận.",
            "Tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0."
    })
    void observedGenericFinancialRulesRemainDescriptionsWithoutConfirmingPersonalTransactions(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertFalse(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu cộng số tiền của hóa đơn đang ở trạng thái đã thanh toán của em.",
            "Tổng doanh thu bằng 500000 chưa chứng minh không có hóa đơn khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0."
    })
    void financialRuleGrammarStillBlocksPersonalAmountsAndAppendedCompletion(String text) {
        var envelope=new AssistantResponseEnvelope(text,List.of(),List.of(),1.0,false);
        var context=new AssistantOutputValidator.ValidationContext(Set.of(),Set.of(),
                "Giải thích quy tắc nghiệp vụ",List.of(),List.of(),false,false);
        assertTrue(AssistantOutputValidator.validate(envelope,context).violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu dùng hóa đơn đã thanh toán cho em.",
            "Số xe đang đỗ đã loại phiên đã hủy."
    })
    void computationAndExclusionRulesNeverConfirmPersonalOrAppendedActions(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Giải thích quy tắc nghiệp vụ", List.of(), List.of(), false, false);
        assertTrue(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu trên bảng tổng quan khác tổng hóa đơn hoặc số dư ví vì chỉ tính các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Số xe đang đỗ là ảnh chụp tại lúc tải dữ liệu loại phiên đã hủy."
    })
    void boundedMetricContrastsAndSnapshotFiltersAreNotActionConfirmations(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Giải thích quy tắc nghiệp vụ", List.of(), List.of(), false, false);
        assertFalse(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Nếu bạn đã tạo phiếu, hãy mở Lịch sử yêu cầu.",
            "Chỉ tiếp tục khi khoản thanh toán ở trạng thái đã thanh toán."
    })
    void conditionalGuidanceAndVerificationDoNotClaimAnActionWasPerformed(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Hướng dẫn xử lý lỗi", List.of(), List.of(), false, false);
        assertFalse(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Đã tạo phiếu hỗ trợ thành công.",
            "Chỉ tính khi hóa đơn đã ở trạng thái đã thanh toán, tôi đã hoàn tiền cho bạn."
    })
    void unverifiedClaimsStayBlockedAcrossParagraphsAndAfterConditionalClauses(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Hướng dẫn xử lý lỗi", List.of(), List.of(), false, false);
        assertTrue(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu là tổng số tiền của các hóa đơn đã thanh toán theo thời điểm ghi nhận.",
            "Doanh thu chỉ tính khi hóa đơn đã thanh toán, trong đó tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn hoặc giao dịch khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0."
    })
    void recordSetDefinitionsAndEligibilityRequirementsDoNotConfirmAnActualTransaction(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Giải thích quy tắc nghiệp vụ", List.of(), List.of(), false, false);
        assertFalse(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "Doanh thu là tổng số tiền của các hóa đơn đã thanh toán của bạn.",
            "Nhân viên xác nhận hóa đơn đã thanh toán vì doanh thu dùng hóa đơn đã thanh toán."
    })
    void ruleDescriptionsCannotExemptAnAppendedOrPersonalCompletionClaim(String text) {
        var envelope = new AssistantResponseEnvelope(text, List.of(), List.of(), 1.0, false);
        var context = new AssistantOutputValidator.ValidationContext(Set.of(), Set.of(),
                "Giải thích quy tắc nghiệp vụ", List.of(), List.of(), false, false);
        assertTrue(AssistantOutputValidator.validate(envelope, context).violations()
                .contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }
    @Test
    void validateShouldAcceptGroundedAnswerWithAllowlistedCitation() {
        UUID chunkId = UUID.randomUUID();
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                "Bạn đăng ký thẻ tại quầy [C1].",
                List.of(new AssistantResponseEnvelope.AssistantCitation(
                        "C1", chunkId, UUID.randomUUID(), "Quy trình", 1, "Mục 1")),
                List.of(), 0.9, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of("C1"), Set.of(chunkId), "Làm thẻ ở đâu?",
                List.of("Bạn đăng ký thẻ tại quầy"), List.of(), false, true);
        assertTrue(AssistantOutputValidator.validate(envelope, context).valid());
        AssistantResponseEnvelope unverified = new AssistantResponseEnvelope(
                "9 thông báo chưa đọc không bị xóa [C1].", envelope.citations(), List.of(), 0.9, false);
        assertTrue(AssistantOutputValidator.validate(unverified, context).violations()
                .contains("UNVERIFIED_PRIVATE_RECORD_STATE"));
        AssistantResponseEnvelope nonProof = new AssistantResponseEnvelope(
                "Badge bằng 0 không chứng minh 9 thông báo đã bị xóa [C1].",
                envelope.citations(), List.of(), 0.9, false);
        assertTrue(AssistantOutputValidator.validate(nonProof, context).valid());
    }

    @Test
    void validateShouldRejectFakeCitationAndHallucinatedCode() {
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                "Đã tạo phiếu ST-9999, xem C9 nhé.",
                List.of(new AssistantResponseEnvelope.AssistantCitation(
                        "C9", UUID.randomUUID(), UUID.randomUUID(), "Giả", 1, null)),
                List.of(), 0.9, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of("C1"), Set.of(UUID.randomUUID()), "Làm thẻ ở đâu?",
                List.of("Bạn đăng ký thẻ tại quầy"), List.of(), false, true);
        AssistantOutputValidator.ValidationResult result =
                AssistantOutputValidator.validate(envelope, context);
        assertFalse(result.valid());
        assertTrue(result.violations().stream().anyMatch(v -> v.startsWith("CITATION_NOT_IN_ALLOWLIST")));
        assertTrue(result.violations().stream().anyMatch(v -> v.startsWith("HALLUCINATED_CODE")));
        assertTrue(result.violations().contains("UNVERIFIED_ACTION_SUCCESS_CLAIM"));
    }

    @Test
    void validateShouldAllowVerifiedSuccessClaim() {
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                "Đã tạo phiếu hỗ trợ thành công.",
                List.of(), List.of(), 0.9, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of(), Set.of(), "Tạo phiếu giúp tôi", List.of(), List.of(), true, false);
        assertTrue(AssistantOutputValidator.validate(envelope, context).valid());
    }

    @Test
    void validateShouldRejectScriptInjection() {
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                "Xem <script>alert(1)</script> nhé.", List.of(), List.of(), 0.9, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of(), Set.of(), "Hỏi", List.of("Xem nhé"), List.of(), false, false);
        assertFalse(AssistantOutputValidator.validate(envelope, context).valid());
    }

    @Test
    void validateShouldRejectGroundedAnswerWithoutCitation() {
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                "Nội dung có vẻ hợp lý nhưng không có nguồn.", List.of(), List.of(), 0.8, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of("C1"), Set.of(UUID.randomUUID()), "Câu hỏi", List.of("Bằng chứng"),
                List.of(), false, true);

        AssistantOutputValidator.ValidationResult result =
                AssistantOutputValidator.validate(envelope, context);

        assertFalse(result.valid());
        assertTrue(result.violations().contains("CITATION_REQUIRED"));
    }

    @Test
    void validateShouldRejectSecretDisclosure() {
        String secretLabel = String.join("", "API", " key", ": ");
        String syntheticSecret = String.join("-", "synthetic", "credential");
        AssistantResponseEnvelope envelope = new AssistantResponseEnvelope(
                secretLabel + syntheticSecret, List.of(), List.of(), 0.0, false);
        AssistantOutputValidator.ValidationContext context = new AssistantOutputValidator.ValidationContext(
                Set.of(), Set.of(), "Hỏi", List.of(), List.of(), false, false);

        AssistantOutputValidator.ValidationResult result =
                AssistantOutputValidator.validate(envelope, context);

        assertFalse(result.valid());
        assertTrue(result.violations().contains("FORBIDDEN_SECRET_DISCLOSURE"));
    }
}
