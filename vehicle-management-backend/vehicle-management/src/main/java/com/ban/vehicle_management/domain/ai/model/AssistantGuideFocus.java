package com.ban.vehicle_management.domain.ai.model;

/** Bounded workflow facets for choosing evidence. No user data or executable action is retained. */
final class AssistantGuideFocus {
    private static final String BARE_SUBJECT = "(?:ai|bot|tro ly|tai lieu|tai lieu ai|ai tai lieu|bot hoac tai lieu|"
            + "danh gia|nhan xet|bao cao|dashboard|thong bao|hop tin|hop thu|doi tac|to chuc|don vi|"
            + "nhan vien(?: va quyen)?|nhan su|quyen|so do|cau truc bai|(?:cac )?danh muc(?: van hanh)?|"
            + "qr|ma qr|camera|ma qr hoac camera|ca|ca lam|lich ca|van hanh va ca lam|phi|"
            + "vi(?:[, ]+nap tien)?|nap tien)";
    enum Direction { UNSPECIFIED, ENTRY, EXIT }
    enum Stage { UNSPECIFIED, CREATE, COMPLETE }
    enum Module {
        UNSPECIFIED("", ""),
        REPORTS("báo cáo và dashboard", "dashboard và báo cáo"),
        NOTIFICATIONS("thông báo", "thông báo và hộp tin"),
        REVIEWS("đánh giá và phản hồi bãi xe", "đánh giá bãi xe"),
        AI_ADMIN("tri thức và cấu hình AI", "tài liệu AI và kho tri thức");

        private final String subject;
        private final String topic;

        Module(String subject, String topic) {
            this.subject = subject;
            this.topic = topic;
        }
    }
    private final Direction direction;
    private final Stage stage;
    private final boolean openSessionConflict;
    private final boolean loginError;
    private final boolean incognitoLogin;
    private final Module module;

    private AssistantGuideFocus(Direction direction, Stage stage, boolean conflict, boolean loginError,
            boolean incognitoLogin, Module module) {
        this.direction = direction;
        this.stage = stage;
        this.openSessionConflict = conflict;
        this.loginError = loginError;
        this.incognitoLogin = incognitoLogin;
        this.module = module;
    }

    static AssistantGuideFocus from(String question) {
        String q = VietnameseQueryNormalizer.fold(question);
        boolean entry = has(q, "(?:xe vao|vao bai|lan vao)");
        boolean exit = has(q, "(?:xe ra|ra bai|lan ra)");
        Direction direction = entry == exit ? Direction.UNSPECIFIED : entry ? Direction.ENTRY : Direction.EXIT;
        Stage stage = Stage.UNSPECIFIED;
        if (has(q, "mat the") && has(q, "phieu")) {
            boolean create = has(q, "(?:tao|lap)(?: phieu)?");
            boolean complete = has(q, "hoan tat");
            boolean creationConditions = has(q, "(?:truoc khi|dieu kien) (?:tao|lap)");
            boolean alreadyCreated = has(q, "da (?:tao|lap)");
            boolean comparison = create && complete && has(q, "(?:khac nhau|so sanh|va hoan tat|voi hoan tat)");
            if (comparison) stage = Stage.UNSPECIFIED;
            else if (creationConditions || create && !alreadyCreated && !complete) stage = Stage.CREATE;
            else if (complete && (!create || alreadyCreated)) stage = Stage.COMPLETE;
        }
        boolean conflict = !has(q, "dat cho") && (has(q, "(?:the|luot gui).{0,45}(?:chua ket thuc|chua dong)")
                || has(q, "the.{0,35}(?:(?:da co|dang co|con) xe(?: dang)?|xe (?:dang|con)).{0,10}trong bai"));
        String authQuestion = q.isBlank() || q.length() > VietnameseQueryNormalizer.MAX_QUERY_LENGTH
                ? q : AssistantIntentRouter.matching(q);
        boolean incognitoLogin = has(authQuestion, "(?:dang nhap|google)") && has(authQuestion, "(?:an danh|cua so thuong)")
                && !has(authQuestion, "(?:tim bai|ban do)");
        boolean loginError = !has(authQuestion, "(?:quyen|phan quyen)") && (incognitoLogin
                || has(authQuestion, "(?:loi dang nhap|dang nhap.{0,25}loi|khong dang nhap duoc|dang nhap khong duoc)"));
        return new AssistantGuideFocus(direction, stage, conflict, loginError, incognitoLogin,
                moduleFor(authQuestion));
    }

    /** Public workflow vocabulary only; never derives a tenant, permission or entity identifier. */
    private static Module moduleFor(String q) {
        if (has(q, "(?:dashboard|bang tong quan|bang dieu khien|bao cao|doanh thu|ty le lap day|phan tram lap day|cong suat bai|tong quan bai|xe dang do)")
                || has(q, "(?:bieu do|so lieu).{0,50}(?:bai|xe|doanh thu|phi gui|luot gui)")
                || has(q, "(?:bai|doanh thu|phi gui|luot gui).{0,50}(?:bieu do|so lieu)")) {
            return Module.REPORTS;
        }
        if (has(q, "(?:thong bao|broadcast|announcement|bieu tuong chuong|mo chuong|o chuong|hop thu|hop tin)")
                && !has(q, "thong bao loi")
                || has(q, "(?:chua doc|da doc)") && !has(q, "(?:qr|ocr|dau doc)")
                || has(q, "chuong.{0,35}(?:so|tin|da doc|thong bao)")
                || has(q, "(?:gui|nhan|gui lai|kenh|moi tin).{0,35}(?:sms|email|push|tin nhan)")
                || has(q, "(?:trang thai da gui|tin cu|tin moi).{0,45}(?:ket noi|nhan|hien thi|xu ly|chung minh)")
                || has(q, "(?:cong bo|phat hanh|thu hoi).{0,30}(?:ban|nhom|doi tuong|lich)")
                || has(q, "ban.{0,20}(?:da |chua )?cong bo")
                || has(q, "(?:nhan|gui).{0,20}tin (?:do|nay)")) {
            return Module.NOTIFICATIONS;
        }
        boolean feeAssessment = has(q, "(?:danh gia phi|phi nen tang|doi soat|settlement|payout)");
        boolean explicitAiSubject = has(q, "(?:mo hinh|model|catalog|embedding|rollout|tai lieu ai)");
        if (!feeAssessment && !explicitAiSubject && (has(q, "(?:danh gia|review|rating|nhan xet|binh luan|cham sao|so sao|diem trung binh)")
                || has(q, "(?:loc|cham|doi|sua|them|xoa|an|go|may|[1-5]).{0,20}(?:[1-5] sao|sao|sao trung binh)"))) {
            return Module.REVIEWS;
        }
        if (q.matches("^(?:ai|bot|tai lieu|tai lieu ai|ai tai lieu)[?.! ]*$")
                || has(q, "(?:kho tri thuc|nguon tri thuc|tai lieu ai|knowledge|embedding|chi muc|index|catalog|danh muc mo hinh|rollout|mo hinh|model|retrieval|thu tim nguon|bat tim kiem|bat su dung)")
                || has(q, "(?:tai lieu|tep|pdf|docx|markdown).{0,65}(?:tai len|tai lai|upload|trich xuat|quet|mat khau|dinh dang|dung luong|xu ly|duyet|luu tru|cung nguon|trung|hieu luc|quy dinh hien hanh|chinh sach hien tai|chatbot|bot|rieng|noi bo|trang thai|tien trinh)")
                || has(q, "(?:doc|xem|kiem tra).{0,35}(?:trang thai|tien trinh).{0,30}tai lieu")
                || has(q, "(?:tai len|tai lai|upload|duyet|phe duyet|tu choi|luu tru|xu ly lai|xu ly|chay lai|retry).{0,40}(?:tai lieu|tep|pdf|docx|nguon)")
                || has(q, "(?:nguon|job|cong viec|tien trinh).{0,65}(?:tai lieu|xu ly|chay lai|duyet|ngung hoat dong|tai moi|tai len)")
                || has(q, "(?:nguon|tim nguon).{0,55}(?:quyen xem|nguoi duoc xem|cong khai|noi bo|cau tra loi)")
                || has(q, "(?:khoa|key).{0,40}(?:du an|han muc|quota)")
                || has(q, "(?:chay lai|retry).{0,25}(?:cong viec|job|xu ly)")
                || has(q, "(?:duyet|tu choi).{0,55}(?:phien ban|xu ly lai)")
                || has(q, "(?:xu ly lai|quyen).{0,60}bat dau chuan bi")
                || has(q, "(?:dinh dang|dung luong|tai trung).{0,50}(?:tai|tep|trung)")
                || has(q, "(?:ai|bot).{0,20}tai lieu|tai lieu.{0,20}(?:ai|bot)")) {
            return Module.AI_ADMIN;
        }
        return Module.UNSPECIFIED;
    }

    Module module() { return module; }

    String operationalSubject() { return module == Module.UNSPECIFIED ? null : module.subject; }

    boolean asksCurrentReview(String q) {
        return module == Module.REVIEWS
                && (has(q, "(?:toi|minh|em).{0,25}\\b(?:da|co)\\b.{0,20}(?:danh gia|cham sao|viet nhan xet)")
                    || has(q, "(?:kiem tra|xem).{0,20}(?:toi|minh|em).{0,25}(?:danh gia|cham sao).{0,30}(?:chua|may sao)"))
                && !has(q, "(?:co the|co phai|co can|muon (?:sua|doi|cap nhat)|dieu kien|cach|truoc khi|sau khi|khi nao|o dau|the nao|ra sao|gioi han|ky tu|max)");
    }

    boolean needsClarification(String question) {
        if (question == null || question.isBlank() || question.strip().length() > VietnameseQueryNormalizer.MAX_QUERY_LENGTH) return false;
        String q = AssistantIntentRouter.matching(question);
        if (has(q, "(?:khoan(?: tien)?|giao dich|tien) (?:do|nay)")
                && !has(q, "(?:nap|rut|hoan|thanh toan|vnpay|sepay)")) return true;
        if (module == Module.REVIEWS && has(q, "(?:phan|muc) danh gia.{0,40}(?:khong|chua) lam tiep")
                && !has(q, "(?:viet|sua|loc|cham sao)")) return true;
        if (module == Module.NOTIFICATIONS && has(q, "(?:khong|chua).{0,20}(?:nhan|thay).{0,15}tin (?:do|nay)")) return true;
        if (module == Module.REPORTS && has(q, "(?:hien|so) 0.{0,70}(?:loi|that bai)")
                && !has(q, "(?:gia su|gia dinh|mo phong)")) return true;
        if (q.matches("^(?:(?:toi|minh|em) (?:can|muon) (?:hoi|giup|tro giup|ho tro)(?: (?:ve|viec))? |ve )?"
                + BARE_SUBJECT + "(?: (?:van loi|khong duoc))?(?: a)?[?.! ]*$")
                || q.matches(".*\\bvoi viec " + BARE_SUBJECT + "(?: (?:van loi|khong duoc))?[, ]+(?:toi |minh |em )?phai lam sao[?.! ]*$")
                || q.matches("^(?:toi|minh|em) can phan hoi[?.! ]*$")) {
            return true;
        }
        if (module == Module.AI_ADMIN && has(q, "bat dau chuan bi.{0,35}(?:van )?bi chan")) return true;
        return module != Module.UNSPECIFIED && diagnosticFragment(q)
                && !has(q, "(?:can kiem tra|lam sao|phai lam|cach|vi sao|tai sao|o dau|khi nao)");
    }

    static boolean diagnosticFragment(String q) {
        return has(q, "(?:van (?:bi )?loi|loi van (?:vay|the)|van (?:khong|chua|sai|lech|con|thay doi)|roi.{0,25}(?:khong|chua) thay|chua biet.{0,25}(?:buoc|hong|loi)|khong biet.{0,25}(?:buoc|hong|loi)|da duyet.{0,35}(?:chua co|chua thay))")
                || q.matches("^(?:(?:toi|minh|em) )?(?:khong thay|chua thay|khong nhan|chua nhan|chua co|sao chua co|van loi|loi van vay|khong duoc|chua duoc)[?.! ]*$");
    }

    private static boolean has(String text, String expression) {
        // A hyphenated identifier such as RA-12345 is never a direction.
        return text.matches("(?s).*(?<![\\p{L}\\p{N}_-])(?:" + expression + ")(?=$|[\\s.,?!:;]).*");
    }

    boolean active() { return direction != Direction.UNSPECIFIED || stage != Stage.UNSPECIFIED || openSessionConflict || loginError; }
    boolean loginError() { return loginError; }

    boolean incompatibleQuestion(String sourceQuestion) {
        AssistantGuideFocus other = from(sourceQuestion);
        return loginError && has(VietnameseQueryNormalizer.fold(sourceQuestion), "(?:quyen|phan quyen)")
                || openSessionConflict && has(VietnameseQueryNormalizer.fold(sourceQuestion), "dat cho")
                || direction != Direction.UNSPECIFIED && other.direction != Direction.UNSPECIFIED && direction != other.direction
                || stage != Stage.UNSPECIFIED && other.stage != Stage.UNSPECIFIED && stage != other.stage;
    }

    double affinity(String sourceQuestion) {
        AssistantGuideFocus other = from(sourceQuestion);
        return (direction != Direction.UNSPECIFIED && direction == other.direction ? 8 : 0)
                + (stage != Stage.UNSPECIFIED && stage == other.stage ? 12 : 0)
                + (openSessionConflict && other.openSessionConflict ? 8 : 0)
                + (loginError && other.loginError ? 8 : 0)
                + (incognitoLogin && other.incognitoLogin ? 12 : 0);
    }

    String publicTopic() {
        if (stage == Stage.CREATE) return "điều kiện lập phiếu báo mất thẻ";
        if (stage == Stage.COMPLETE) return "hoàn tất phiếu báo mất thẻ";
        if (openSessionConflict) return "thẻ còn lượt gửi xe chưa kết thúc";
        if (incognitoLogin) return "đăng nhập Google ở cửa sổ thường và ẩn danh";
        if (loginError) return "lỗi đăng nhập";
        return module.topic;
    }

    String instruction() {
        StringBuilder result = new StringBuilder();
        if (direction == Direction.EXIT) result.append("\nCâu hỏi đang hỏi xe ra: chọn bằng chứng về làn ra, thẻ hoặc QR phù hợp và lượt gửi đang mở. "
                + "Nêu điều kiện thanh toán nếu lượt gửi có phí trước khi nhân viên hoàn tất. Không trả lời bằng điều kiện xe vào.");
        if (direction == Direction.ENTRY) result.append("\nCâu hỏi đang hỏi xe vào: giữ đúng loại khách và phương tiện trong bằng chứng; "
                + "không mặc định khách vãng lai phải đặt chỗ hoặc có vé đăng ký.");
        if (stage == Stage.CREATE) result.append("\nĐang hỏi lập phiếu báo mất thẻ: phân biệt điều kiện lập phiếu và hoàn tất phiếu. "
                + "Giữ điều kiện đúng bãi, đúng thẻ/lượt gửi, xác minh và KHÔNG có phiếu đang mở trùng. "
                + "Không biến thanh toán hoặc thẻ thay thế của bước hoàn tất thành điều kiện chung trước khi lập phiếu.");
        if (stage == Stage.COMPLETE) result.append("\nĐang hỏi hoàn tất phiếu báo mất thẻ: theo bằng chứng, nhân viên kiểm tra thanh toán đã được ghi nhận; "
                + "nếu cần thẻ thay thế, thẻ phải sẵn sàng, cùng bãi và đúng loại. Không chỉ trả lời lại điều kiện lập phiếu; không khẳng định đã hoàn tất.");
        if (openSessionConflict) result.append("\nVới thẻ còn lượt gửi chưa kết thúc, hướng dẫn nhờ nhân viên tại bãi kiểm tra lượt cũ; chat không tự đóng lượt gửi.");
        if (loginError) result.append("\nĐang hỏi lỗi đăng nhập: kiểm tra phương thức, thông báo và bước gặp lỗi. "
                + "Chưa có thông báo thiếu quyền thì không trộn hướng dẫn bãi được phân công hoặc xin quyền từ người quản lý. Không tự cho rằng quên mật khẩu.");
        if (incognitoLogin) result.append("\nĐang so sánh cửa sổ thường và ẩn danh: cần nêu bước xử lý an toàn từ bằng chứng "
                + "như so sánh thông báo, kiểm tra tiện ích hoặc dữ liệu trang khi phù hợp. Không chỉ trả lời rằng chưa chứng minh hệ thống hỏng. "
                + "Nếu đề xuất xóa dữ liệu trang, nhắc việc này có thể làm người dùng đăng xuất.");
        return result.toString();
    }
}
