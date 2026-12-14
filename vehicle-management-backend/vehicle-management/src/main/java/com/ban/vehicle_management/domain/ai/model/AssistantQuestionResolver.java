package com.ban.vehicle_management.domain.ai.model;

import java.util.List;

/** Resolves only a bounded public topic, never prior instructions, identifiers, or a prior write action. */
public final class AssistantQuestionResolver {
    public static final String CLARIFICATION_TEXT = "Bạn cần trợ giúp ở màn hình hoặc chức năng nào, muốn làm gì và đã đến bước nào? Nếu gặp lỗi, cho biết thông báo đã che thông tin nhạy cảm.";
    private static final List<String> TOPICS = List.of(
            "(?:nap tien|so du|giao dich vi|vi dien tu)", "phi nen tang", "(?:mau ca|lich ca|ca lam|mo ca|doi ca)", "(?:thiet bi|camera|ocr|ma qr|qr ve|qr phien)",
            "(?:chatbot|tin.{0,15}tu dong).{0,50}(?:tinh|thoi gian|dau tien).{0,30}(?:phan hoi|nhan vien)",
            "luot (?:gui xe )?chua ket thuc", "(?:ho tro.{0,45}gio|gio.{0,35}ho tro)", "(?:trang thai bai|bai.{0,15}hoat dong)", "luot gui xe", "(?:tro ly|chatbot)",
            "tim bai.{0,25}dia chi", "(?:ban kinh|pham vi tim bai|tim xa hon)", "tu choi quyen vi tri", "tu choi quyen dinh vi", "dinh vi", "gps", "tim(?: thay)? bai", "bai(?: xe)?(?: nao)? gan", "ban do", "chi duong",
            "xe vao", "vao bai", "xe ra", "ra bai", "(?:cong (?:bai|xe|khong|chua)|(?:loi|mo|qua|dong) cong)", "hotline", "email ho tro", "tru so", "dia chi lien he", "(?:gio mo cua|bai(?: xe)?.{0,10}mo cua)", "gio hoat dong", "gio tiep nhan", "phan hoi", "bieu mau lien he", "loi ket noi",
            "dat cho", "giu cho", "voucher", "ma giam gia", "uu dai", "hoa don", "bang gia", "tinh phi", "hoan tien", "sepay", "vnpay",
            "tao phieu ho tro", "quen mat khau", "dang nhap", "xac minh email", "dang ky ve", "gia han", "lich su gui xe",
            "them xe", "sua xe", "xe mac dinh", "bien so", "mat the", "the xe", "phuong tien",
            "dang ky", "ho so", "phieu ho tro", "hoi thoai", "quyen rieng tu", "ve thang", "thanh toan");
    private static final List<String> LABELS = List.of(
            "ví và nạp tiền", "phí nền tảng", "ca làm và phân công", "thiết bị, mã QR và nhận diện biển số",
            "phản hồi đầu tiên của nhân viên hỗ trợ",
            "lượt gửi xe chưa kết thúc", "giờ tiếp nhận hỗ trợ", "trạng thái hoạt động bãi xe", "lịch sử gửi xe", "trợ lý chatbot",
            "tìm bãi theo địa chỉ", "bán kính tìm bãi", "quyền định vị", "quyền định vị", "định vị", "định vị", "tìm bãi xe gần vị trí hiện tại", "tìm bãi xe gần vị trí hiện tại", "bản đồ", "chỉ đường",
            "xe vào", "xe vào", "xe ra", "xe ra", "cổng bãi xe", "hotline CoParking", "email hỗ trợ CoParking", "trụ sở CoParking", "địa chỉ liên hệ CoParking", "giờ mở cửa bãi xe", "giờ hoạt động", "giờ tiếp nhận hỗ trợ", "phản hồi hỗ trợ", "biểu mẫu liên hệ", "lỗi kết nối",
            "đặt chỗ", "giữ chỗ", "mã ưu đãi", "mã giảm giá", "ưu đãi", "hóa đơn", "bảng giá", "tính phí", "hoàn tiền", "SePay", "VNPay",
            "tạo phiếu hỗ trợ", "quên mật khẩu", "đăng nhập", "xác minh email", "đăng ký vé tháng", "gia hạn vé tháng", "lịch sử gửi xe",
            "thêm xe", "sửa xe", "xe mặc định", "biển số", "mất thẻ", "thẻ xe", "phương tiện",
            "đăng ký", "hồ sơ", "phiếu hỗ trợ", "hội thoại", "quyền riêng tư", "vé tháng", "thanh toán");
    private AssistantQuestionResolver() { }

    public record ResolvedQuestion(String query, AssistantIntentRouter.IntentDecision decision, boolean contextual) { }

    /** Callers must load actor-filtered history for dependent knowledge questions as well as vague ones. */
    public static boolean requiresContext(String question) {
        if (question == null || question.isBlank() || question.strip().length() > VietnameseQueryNormalizer.MAX_QUERY_LENGTH) return false;
        var intent = AssistantIntentRouter.route(question).intent();
        return intent == AssistantIntent.CLARIFICATION
                || intent == AssistantIntent.OUT_OF_SCOPE
                    && AssistantGuideFocus.diagnosticFragment(AssistantIntentRouter.matching(question))
                || intent == AssistantIntent.STATIC_KNOWLEDGE && isDependentFollowUp(question)
                || (intent == AssistantIntent.STATIC_KNOWLEDGE || intent == AssistantIntent.OUT_OF_SCOPE)
                    && isBoundaryFollowUp(question);
    }

    /** History is newest first and must already be restricted to the actor and conversation by the caller. */
    public static ResolvedQuestion resolve(String question, List<String> previousQuestions) {
        var decision = AssistantIntentRouter.route(question);
        if (question == null || question.isBlank() || question.strip().length() > VietnameseQueryNormalizer.MAX_QUERY_LENGTH) {
            return new ResolvedQuestion(question, decision, false);
        }
        AssistantGuideFocus currentFocus = AssistantGuideFocus.from(question);
        boolean boundaryFollowUp = isBoundaryFollowUp(question);
        if (currentFocus.needsClarification(question)
                && !AssistantGuideFocus.diagnosticFragment(AssistantIntentRouter.matching(question))
                && !boundaryFollowUp) {
            return new ResolvedQuestion(question, decision, false);
        }
        boolean needsTopic = requiresContext(question);
        if (needsTopic && previousQuestions != null) {
            for (String previous : previousQuestions.stream().limit(3).toList()) {
                var previousIntent = AssistantIntentRouter.route(previous).intent();
                if (previousIntent == AssistantIntent.SECURITY_REFUSAL && boundaryFollowUp) {
                    // Keep the refusal decision only, never the prior instruction or data.
                    return new ResolvedQuestion(question, new AssistantIntentRouter.IntentDecision(
                            AssistantIntent.SECURITY_REFUSAL, "continuation-of-refused-request"), true);
                }
                if (previousIntent == AssistantIntent.CLARIFICATION) continue;
                boolean blockedBusinessRequest = (previousIntent == AssistantIntent.PERSONAL_DATA
                        || previousIntent == AssistantIntent.WRITE_ACTION)
                        && AssistantBusinessRequestPolicy.unsupported(previousIntent, previous) != null;
                if (previousIntent != AssistantIntent.STATIC_KNOWLEDGE
                        && !(boundaryFollowUp && blockedBusinessRequest)) break;
                AssistantGuideFocus previousFocus = AssistantGuideFocus.from(previous);
                if (currentFocus.module() != AssistantGuideFocus.Module.UNSPECIFIED
                        && previousFocus.module() != currentFocus.module()) break;
                String folded = AssistantIntentRouter.matching(previous);
                String operationalTopic = AssistantBusinessRequestPolicy.operationalSubject(folded);
                String currentOperationalTopic = AssistantBusinessRequestPolicy.operationalSubject(
                        AssistantIntentRouter.matching(question));
                if (currentOperationalTopic != null && !currentOperationalTopic.equals(operationalTopic)) break;
                String focusedTopic = previousFocus.publicTopic();
                if (!focusedTopic.isBlank()) {
                    return withPublicTopic(question, focusedTopic, previousIntent, boundaryFollowUp && blockedBusinessRequest);
                }
                if (operationalTopic != null) {
                    return withPublicTopic(question, operationalTopic, previousIntent, boundaryFollowUp && blockedBusinessRequest);
                }
                for (int i = 0; i < TOPICS.size(); i++) {
                    if (!folded.matches(".*\\b" + TOPICS.get(i) + "\\b.*")) continue;
                    return withPublicTopic(question, LABELS.get(i), previousIntent, boundaryFollowUp && blockedBusinessRequest);
                }
                // Do not search older topics when the latest eligible turn changed the subject.
                break;
            }
        }
        return new ResolvedQuestion(question, decision, false);
    }

    private static ResolvedQuestion withPublicTopic(String question, String topic, AssistantIntent previousIntent,
            boolean blockedBusinessRequest) {
        String contextual = "Hướng dẫn " + topic + ". " + question;
        var decision = blockedBusinessRequest
                ? new AssistantIntentRouter.IntentDecision(previousIntent, "contextual-unsupported-business-request")
                : AssistantIntentRouter.route(contextual);
        return new ResolvedQuestion(contextual, decision, true);
    }

    private static boolean isBoundaryFollowUp(String question) {
        String folded = AssistantIntentRouter.matching(question);
        if (folded.matches(".*\\b(?:huong dan|giai thich|quy trinh|quy dinh|cach|la gi|nghia la|nhu the nao|khac nhau)\\b.*")) {
            return false;
        }
        return folded.matches(".*\\b(?:lam ngay trong chat|so hien tai|xem lai giup|sao van khong lam|trang thai thuc te|du lieu hien tai)\\b.*");
    }

    private static boolean isDependentFollowUp(String question) {
        String folded = AssistantIntentRouter.matching(question);
        if (!folded.matches("^(?:vay|the|neu|luc|con|van|loi van|ban dem|so do|dia chi do|nut do)\\b.*")
                && !AssistantGuideFocus.diagnosticFragment(folded)) return false;
        if (folded.matches(".*\\b(?:tai khoan|mat khau|google|email|otp|token)\\b.*")) return false;
        if (AssistantGuideFocus.from(question).module() != AssistantGuideFocus.Module.UNSPECIFIED) return false;
        // A broad word such as registration cannot distinguish signing up from entering
        // without a parking subscription. Explicit new topics still start a fresh question.
        var broadTopics = java.util.Set.of("dang ky");
        return TOPICS.stream().filter(topic -> !broadTopics.contains(topic))
                .noneMatch(topic -> folded.matches(".*\\b" + topic + "\\b.*"));
    }

    /** Clarifies a public workflow only; does not infer permissions or request secrets. */
    public static String clarificationText(String question) {
        String folded = AssistantIntentRouter.matching(question);
        if (AssistantGuideFocus.from(question).module() == AssistantGuideFocus.Module.UNSPECIFIED) {
            if (folded.matches(".*\\b(?:tien|khoan tien|khoan do|trong vi|hoa don|giao dich)\\b.*"))
                return "Bạn đang kiểm tra nạp ví, thanh toán hóa đơn, hoàn tiền hay ví đối tác? Cho biết màn hình, đơn vị nếu có, bước và thời điểm; tiền đã bị trừ hay đang chờ/giữ/chưa vào số khả dụng? Tôi chưa tra giao dịch hoặc số dư thực tế. Chưa thanh toán/nạp lại khi kết quả cũ chưa rõ; không gửi OTP, token hay thông tin ngân hàng bí mật.";
            if (folded.matches(".*\\b(?:quan ly|phieu|ticket|ho tro)\\b.*"))
                return "Bạn đang nói về phiếu hỗ trợ hay chức năng nào khác, ở bước nào và gặp thông báo gì? Nếu là phiếu, cho biết trạng thái và bạn muốn quản lý xem xét hay mở trao đổi. Yêu cầu xem xét phải đủ quyền/điều kiện, khác với tự đổi người xử lý; tôi chưa chuyển, phân công hoặc tạo phiếu thay bạn.";
        }
        return switch (AssistantGuideFocus.from(question).module()) {
            case REPORTS -> "Bạn đang xem dashboard hay báo cáo nào, ở bãi/đơn vị và khoảng ngày nào, lỗi tải cụ thể là gì? Thẻ đang báo lỗi không chứng minh lần tải mới thành công hay số liệu thật bằng 0; cũng không dùng riêng doanh thu 0 để kết luận không có hóa đơn. Hãy đối chiếu kết quả tải và bộ lọc trên chức năng được cấp quyền trước khi báo số liệu.";
            case NOTIFICATIONS -> "Bạn đang xem chuông, hộp tin hay kênh nhận thông báo nào; chưa thấy tin, gặp lỗi kết nối hay cần hỏi trạng thái đã đọc? Cho biết thời điểm, sự kiện mong đợi, bước đã thử và thông báo đã che thông tin nhạy cảm. Chat chưa đọc hộp tin thực tế thay bạn.";
            case REVIEWS -> "Bạn đang xem, viết mới hay sửa đánh giá của chính mình, ở bãi/tài khoản và bước nào? Cho biết lỗi đã che thông tin nhạy cảm. Viết mới cần căn cứ đủ điều kiện tại đúng bãi; sửa bản đã có có điều kiện riêng, không tự mặc định phải có giao dịch mới. Không gửi bí mật hoặc giấy tờ đầy đủ; tôi chưa tạo hay sửa đánh giá thay bạn.";
            case AI_ADMIN -> "Bạn cần dùng chatbox, tải hoặc duyệt tài liệu, thử tìm nguồn hay quản lý mô hình? Cho biết màn hình, nguồn hoặc tài liệu, bước đang xử lý và câu hỏi đã thử. Nếu đã duyệt mà chưa thấy, hãy phân biệt danh sách tài liệu, Thử tìm nguồn và câu trả lời trong chatbox; thêm thông báo đã che bí mật, không gửi khóa hoặc tệp cấu hình bí mật.";
            case UNSPECIFIED -> CLARIFICATION_TEXT;
        };
    }
}
