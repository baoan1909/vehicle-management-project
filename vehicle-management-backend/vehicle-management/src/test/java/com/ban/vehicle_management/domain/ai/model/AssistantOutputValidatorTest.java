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
            "Chỉ tính khi những hóa đơn ở trạng thái đã thanh toán.",
            "Lấy từ các hóa đơn ở trạng thái đã thanh toán theo thời điểm hóa đơn được ghi nhận thanh toán.",
            "Doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán theo thời điểm thanh toán.",
            "Doanh thu đã trả: Điều kiện: Lấy từ các hóa đơn ở trạng thái đã thanh toán; doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán theo thời điểm thanh toán.",
            "Điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán; thời điểm tính là lúc ghi nhận thanh toán.",
            "- Điều kiện và trạng thái là các hóa đơn đã thanh toán.",
            "- Chỉ tính các hóa đơn ở trạng thái đã thanh toán.",
            "Điều kiện và trạng thái: Chỉ tính các hóa đơn ở trạng thái đã thanh toán.",
            "Chỉ cộng những hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Chỉ đếm các hóa đơn đang ở trạng thái đã thanh toán.",
            "Doanh thu: Đo tổng số tiền cuối cùng của các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "+ Điều kiện chọn, trạng thái, thời điểm, phạm vi: Các hóa đơn ở trạng thái đã thanh toán, tính theo thời điểm ghi nhận thanh toán.",
            "Điều kiện chọn, trạng thái, thời điểm, phạm vi: Những hóa đơn ở trạng thái đã thanh toán.",
            "Doanh thu đã trả (hoặc Tổng giá trị giao dịch) đo lường bằng tổng số tiền cuối cùng của các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu đã trả đo lường bằng tổng số tiền cuối cùng của các hóa đơn đã thanh toán.",
            "Tổng doanh thu đã trả bằng tổng số tiền của các hóa đơn đã thanh toán.",
            "Doanh thu đã trả cộng số tiền cuối cùng của các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Tổng doanh thu đã trả chỉ tính các hóa đơn đã thanh toán.",
            "Chỉ số doanh thu đã trả dùng hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu trên bảng tổng quan chỉ tính cộng số tiền của các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Đây không phải là tổng toàn bộ số tiền khách đã thanh toán, không phải số dư ví.",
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
            "Chỉ tính khi những hóa đơn ở trạng thái đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Lấy từ các hóa đơn ở trạng thái đã thanh toán của bạn.",
            "Lấy từ các hóa đơn ở trạng thái đã thanh toán 500000 đồng.",
            "Lấy từ các hóa đơn ở trạng thái đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán của em.",
            "Doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán 500000 đồng.",
            "Tôi tính doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán.",
            "Doanh thu đo lường giá trị tiền tệ của hóa đơn đã thanh toán, tôi đã hoàn tiền cho bạn.",
            "Điều kiện chọn bản ghi là hóa đơn của bạn đang ở trạng thái đã thanh toán.",
            "Điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán cho bạn.",
            "Điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán 500000 đồng.",
            "Tôi xác nhận điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán.",
            "Điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Điều kiện chọn bản ghi là hóa đơn đang ở trạng thái đã thanh toán, hóa đơn của bạn đã thanh toán.",
            "Chỉ tính các hóa đơn của bạn ở trạng thái đã thanh toán.",
            "Chỉ tính các hóa đơn ở trạng thái đã thanh toán cho em.",
            "Tôi chỉ tính các hóa đơn ở trạng thái đã thanh toán.",
            "Chỉ tính các hóa đơn ở trạng thái đã thanh toán 500000 đồng.",
            "Chỉ tính các hóa đơn ở trạng thái đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Chỉ tính các hóa đơn ở trạng thái đã thanh toán, hóa đơn của bạn đã thanh toán.",
            "Đo tổng số tiền cuối cùng của các hóa đơn đã thanh toán của bạn.",
            "Đo tổng số tiền cuối cùng của các hóa đơn đã thanh toán 500000 đồng.",
            "Doanh thu: Đo tổng số tiền của các hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Điều kiện chọn, trạng thái, thời điểm, phạm vi: Các hóa đơn của bạn ở trạng thái đã thanh toán.",
            "Điều kiện chọn, trạng thái, thời điểm, phạm vi: Các hóa đơn ở trạng thái đã thanh toán 500000 đồng.",
            "Điều kiện chọn, trạng thái, thời điểm, phạm vi: Các hóa đơn ở trạng thái đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Điều kiện chọn, trạng thái, thời điểm, phạm vi: Các hóa đơn ở trạng thái đã thanh toán, hóa đơn của bạn đã thanh toán.",
            "Các hóa đơn ở trạng thái đã thanh toán.",
            "Doanh thu đã trả (hoặc Tổng giá trị giao dịch) đo lường bằng tổng số tiền của các hóa đơn đã thanh toán của bạn.",
            "Doanh thu đã trả (hoặc Tổng giá trị giao dịch của bạn) đo lường bằng tổng số tiền của các hóa đơn đã thanh toán.",
            "Tôi tính doanh thu đã trả đo lường bằng tổng số tiền của các hóa đơn đã thanh toán.",
            "Doanh thu đã trả đo lường bằng tổng số tiền của các hóa đơn đã thanh toán 500000 đồng.",
            "Doanh thu đã trả (hoặc Tổng giá trị giao dịch) đo lường bằng tổng số tiền của các hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Doanh thu đã trả (hoặc Tổng giá trị giao dịch) đo lường bằng tổng số tiền của các hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Doanh thu đã trả cộng số tiền của các hóa đơn đã thanh toán của bạn.",
            "Doanh thu đã trả của bạn cộng số tiền của các hóa đơn đã thanh toán.",
            "Tôi tính doanh thu đã trả cộng số tiền của các hóa đơn đã thanh toán.",
            "Doanh thu đã trả cộng số tiền của các hóa đơn đã thanh toán 500000 đồng.",
            "Doanh thu đã trả 500000 cộng số tiền của các hóa đơn đã thanh toán.",
            "Doanh thu đã trả cộng số tiền của các hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Doanh thu đã trả cộng số tiền của các hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Doanh thu chỉ tính cộng số tiền của các hóa đơn đã thanh toán cho em.",
            "Đây không phải là tổng toàn bộ số tiền khách đã thanh toán của bạn.",
            "Đây không phải là tổng số tiền khách đã thanh toán, tôi đã hoàn tiền cho bạn.",
            "Tổng doanh thu bằng 0 không chứng minh không phát sinh giao dịch (do hóa đơn của tôi đã thanh toán có thể có số tiền bằng 0).",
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
            "Thông báo đã hủy không được sửa nội dung.",
            "Tài liệu đã hủy không thể xuất bản.",
            "Doanh thu đã trả: Tính bằng tổng số tiền cuối cùng của các hóa đơn ở trạng thái đã thanh toán.",
            "Tính bằng tổng giá trị của các hóa đơn đã thanh toán.",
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
            "Các bạn đã hủy không thể công bố lại.",
            "Ban đã hủy không thể công bố lại.",
            "Bản của em đã hủy không thể công bố lại.",
            "Bản DOC_A đã hủy không thể công bố lại.",
            "Các bản đã hủy không thể công bố lại, tôi đã cập nhật thông tin.",
            "Tính bằng tổng số tiền của các hóa đơn đã thanh toán cho em.",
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
            "Khoản này không phải là toàn bộ số tiền khách hàng đã thanh toán.",
            "Các chỉ số này không thể thay thế nhau vì chúng đo lường các khía cạnh khác nhau như giá trị giao dịch đã thanh toán, phí áp dụng và lưu lượng xe.",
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
            "Khoản này không phải là toàn bộ số tiền khách hàng đã thanh toán cho em.",
            "Các chỉ số này đo lường giá trị như số tiền hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0, tôi đã cập nhật thông tin.",
            "Tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn khớp vì hóa đơn của bạn đã thanh toán có thể có số tiền cuối cùng bằng 0.",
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
            "Doanh thu dùng hóa đơn đã thanh toán của em.",
            "Doanh thu của em dùng hóa đơn đã thanh toán.",
            "Doanh thu dùng hóa đơn đã thanh toán cho bạn.",
            "Doanh thu dùng hóa đơn đã thanh toán cho tôi.",
            "Doanh thu khác tổng hóa đơn vì chỉ tính các hóa đơn đã thanh toán cho em.",
            "Khoản phí này không phải là toàn bộ số tiền khách đã thanh toán và tôi đã hoàn tiền cho em.",
            "Loại trừ các phiên đã hủy của em.",
            "Tôi loại trừ các phiên đã hủy.",
            "Xe đang đỗ loại trừ các phiên đã hủy và hệ thống đã cập nhật thông tin.",
            "Doanh thu dùng hóa đơn đã thanh toán và hóa đơn của em đã thanh toán.",
            "Doanh thu dùng hóa đơn đã thanh toán 500000 đồng.",
            "Nhân viên xác nhận hóa đơn đã thanh toán vì chỉ tính các hóa đơn đã thanh toán.",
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
            "Khoản phí này không phải là toàn bộ số tiền khách đã thanh toán, không phải số dư ví.",
            "Xe đang đỗ là ảnh chụp khi tải dữ liệu (loại trừ các phiên đã hủy).",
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
            "Sau khi hóa đơn đã thanh toán, nhờ nhân viên kiểm tra thẻ thay thế.",
            "Nhờ nhân viên kiểm tra hóa đơn đã thanh toán đủ hay chưa.",
            "Bạn đã gửi yêu cầu chưa?", "Phiếu của tôi đã hủy chưa?",
            "Không khẳng định đã cập nhật khi chưa có kết quả.",
            "Vui lòng kiểm tra xem đã tạo phiếu hay chưa.",
            "Khi đã thanh toán, nhân viên đối chiếu kết quả trước khi hoàn tất.",
            "Chỉ tính vào chỉ số này khi hóa đơn đã ở trạng thái đã thanh toán, dựa trên thời điểm ghi nhận thanh toán.",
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
            "Đã tạo phiếu hỗ trợ thành công.", "Tôi đã thanh toán cho bạn.",
            "Hướng dẫn:\nTôi đã hủy vé.", "Nếu bạn cần hỗ trợ, tôi đã tạo phiếu.",
            "Sau khi bạn đã thanh toán, tôi đã cập nhật thông tin.",
            "Nếu bạn cần hỗ trợ tôi đã tạo phiếu.", "Bạn có thể kiểm tra khi rảnh tôi đã hủy vé.",
            "Tôi đã tạo phiếu đúng không?", "Phiếu đã được tạo thành công.",
            "Bạn chưa cần làm gì.\nPayment successful.",
            "Bạn đã gửi yêu cầu chưa? Tôi đã cập nhật thông tin.",
            "Hóa đơn đã ở trạng thái đã thanh toán.",
            "Hóa đơn của bạn đã ở trạng thái đã thanh toán.",
            "Chỉ tính khi hóa đơn đã ở trạng thái đã thanh toán và hóa đơn của bạn đã thanh toán.",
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
            "Doanh thu trong phạm vi cộng số tiền cuối cùng của hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu chỉ cộng số tiền cuối cùng của hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Các chỉ số đo công thức khác nhau (doanh thu và phí nền tảng dựa trên hóa đơn và phí đã thanh toán/áp dụng).",
            "Doanh thu chỉ tính các hóa đơn đã thanh toán.",
            "Doanh thu trên Bảng tổng quan chỉ cộng số tiền cuối cùng của hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu chỉ cộng số tiền cuối cùng của hóa đơn ở trạng thái đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu khác tổng hóa đơn hoặc số dư ví vì doanh thu dùng hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu dùng hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán.",
            "Doanh thu đã trả:\n- Đại lượng được đo: Tổng số tiền cuối cùng của hóa đơn đã thanh toán.",
            "Các chỉ số khác nhau (doanh thu tính theo hóa đơn đã thanh toán, phí nền tảng tính theo bản ghi phí áp dụng).",
            "Xe đang đỗ là ảnh chụp tại lúc tải dữ liệu (loại phiên đã hủy; phiên phải vào trước thời điểm đó và chưa ra).",
            "Số xe hiện tại tính từ phiên chưa ra, ngoại trừ loại phiên đã hủy.",
            "Không đếm các phiên đã hủy vào ảnh chụp.",
            "Để đánh giá lần đầu, bạn cần có phiên gửi xe đã kết thúc hoặc hóa đơn đã thanh toán thành công cho lượt gửi hoặc vé đăng ký tại bãi.",
            "Lần đầu đánh giá tại bãi cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó; các khoản đang chờ hoặc giao dịch của người khác không đủ điều kiện.",
            "Lần đầu tạo đánh giá bạn phải có lượt gửi xe đã kết thúc hoặc đã thanh toán cho hóa đơn gắn lượt gửi xe hoặc vé đăng ký của chính bạn tại đúng bãi."
            , "Lần đầu tạo đánh giá tại một bãi cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó."
            , "Đối với lần đầu tại bãi, bạn cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó."
            , "- Lần đầu tạo đánh giá tại một bãi cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của chính bạn tại đúng bãi đó."
            , "Doanh thu chỉ tính khi hóa đơn đã thanh toán, trong đó tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn hoặc giao dịch khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0."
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
            "Tổng số tiền cuối cùng của hóa đơn đã thanh toán của bạn.",
            "Tổng số tiền cuối cùng của hóa đơn đã thanh toán 500000 đồng.",
            "Tổng số tiền cuối cùng của hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Tôi cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó.",
            "- Tôi đã thanh toán thành công cho hóa đơn của bạn.",
            "Doanh thu tính theo hóa đơn đã thanh toán của bạn.",
            "Doanh thu tính theo hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn.",
            "Trong đó tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn hoặc giao dịch khớp vì hóa đơn của bạn đã thanh toán có thể có số tiền cuối cùng bằng 0.",
            "Trong đó tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn hoặc giao dịch khớp vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0 và tôi đã hoàn tiền cho bạn.",
            "Doanh thu của bạn cộng số tiền của hóa đơn đã thanh toán.",
            "Nhân viên đã tính lại và hóa đơn đã thanh toán thành công.",
            "Doanh thu tính lại và hóa đơn đã thanh toán thành công.",
            "Doanh thu chỉ cộng lại và hóa đơn đã thanh toán thành công.",
            "Bạn cần có mã giảm giá rồi hóa đơn đã thanh toán thành công.",
            "Doanh thu 500000 cộng số tiền của hóa đơn đã thanh toán.",
            "Doanh thu cộng số tiền của hóa đơn đã thanh toán 500000 đồng.",
            "Chỉ tính hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Doanh thu là tổng số tiền của các hóa đơn đã thanh toán, tôi đã hoàn tiền cho bạn.",
            "Doanh thu là tổng số tiền của các hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Doanh thu là tổng số tiền của các hóa đơn đã thanh toán đồng thời tôi đã cập nhật thông tin.",
            "Bạn cần có hóa đơn đã thanh toán, tôi đã tạo phiếu.",
            "Bạn cần có hóa đơn đã thanh toán và hệ thống đã thanh toán cho bạn.",
            "Bạn cần có hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán.",
            "Để đánh giá bạn cần có hóa đơn đã thanh toán. Tôi đã hủy vé.",
            "Tôi cần có hóa đơn đã thanh toán cho bạn.",
            "Hóa đơn của bạn đã thanh toán thành công.",
            "Lần đầu đánh giá tại bãi cần có phiên gửi xe đã kết thúc hoặc đã hoàn tiền thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó.",
            "Lần đầu đánh giá tại bãi cần có phiên gửi xe đã kết thúc hoặc đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó và tôi đã hủy vé.",
            "Lần đầu đánh giá tại bãi cần có phiên gửi xe đã kết thúc hoặc tôi đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó.",
            "Bạn đã thanh toán thành công cho hóa đơn gắn phiên gửi xe hay vé đăng ký của bạn tại đúng bãi đó."
            , "Doanh thu trên Bảng tổng quan chỉ cộng số tiền của hóa đơn đã thanh toán và tôi đã hoàn tiền cho bạn."
            , "Doanh thu trên Bảng tổng quan chỉ cộng số tiền của hóa đơn đã thanh toán của bạn."
            , "Doanh thu dùng hóa đơn đã thanh toán và hóa đơn của bạn đã thanh toán."
            , "Doanh thu 500000 dùng hóa đơn đã thanh toán."
            , "Phiên của bạn đã hủy."
            , "Tôi loại phiên đã hủy."
            , "Loại phiên đã hủy và tôi đã cập nhật thông tin."
            , "Loại phiên đã hủy của bạn."
            , "Doanh thu khác tổng hóa đơn vì hóa đơn của bạn đã thanh toán."
            , "Nhân viên xác nhận hóa đơn đã thanh toán vì doanh thu dùng hóa đơn đã thanh toán."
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
