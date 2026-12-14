package com.ban.vehicle_management.domain.ai.model;

/** Deterministic UI guidance for business operations not available as assistant tools. */
public final class AssistantBusinessRequestPolicy {
    private static final String REVIEW_SUBJECT = "đánh giá và phản hồi bãi xe";
    private AssistantBusinessRequestPolicy() { }

    /** Explicit quoted user fields only; no inferred category, title or content. */
    public record SupportTicketProposal(java.util.UUID categoryId, String title, String content) { }

    public static java.util.Optional<SupportTicketProposal> explicitSupportTicketProposal(String input) {
        if (input == null || !AssistantIntentRouter.supportPreviewRequested(AssistantIntentRouter.matching(input)))
            return java.util.Optional.empty();
        String uuid = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}";
        var category = java.util.regex.Pattern.compile(
                "(?:(?:danh\\s+(?:mục|muc)|category)[^;\\r\\n]{0,120}?(?:mã|ma|id)|categoryId)\\s*[:=]?\\s*(" + uuid + ")(?=$|[\\s;,.])",
                java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE).matcher(input);
        if (!category.find()) return java.util.Optional.empty();
        String categoryId=category.group(1);
        if (category.find()) return java.util.Optional.empty();
        String title=quotedField(input,"tiêu\\s+đề|tieu\\s+de|title");
        String content=quotedField(input,"nội\\s+dung|noi\\s+dung|content|mô\\s+tả|mo\\s+ta");
        if (title==null || content==null) return java.util.Optional.empty();
        return java.util.Optional.of(new SupportTicketProposal(java.util.UUID.fromString(categoryId),title,content));
    }

    private static String quotedField(String input,String labels) {
        var matcher=java.util.regex.Pattern.compile("(?:"+labels+")\\s*[:=]?\\s*(?:'([^'\\r\\n]+)'|\"([^\"\\r\\n]+)\"|“([^”\\r\\n]+)”)",
                java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE).matcher(input);
        if (!matcher.find()) return null;
        String value=matcher.group(1)!=null?matcher.group(1):matcher.group(2)!=null?matcher.group(2):matcher.group(3);
        if (matcher.find() || value.isBlank()) return null;
        return value.strip();
    }

    /** Classifies a business subject only; never grants access or corrects identifiers. */
    public static String partnerSubject(String folded) {
        String operations = operationalSubject(folded);
        if (operations != null) return operations;
        if (folded.matches(".*\\b(?:so do|cau truc bai|tang bai|khu bai)\\b.*")) return "sơ đồ và cấu trúc bãi";
        if (folded.matches(".*\\b(?:danh muc|loai xe|loai ve|loai the|quy tac gia|bang gia)\\b.*")
                || folded.matches(".*\\b(?:tao|sua|xoa|cap nhat|kich hoat|ngung|danh sach).{0,25}voucher\\b.*")) return "danh mục vận hành";
        if (folded.matches(".*\\b(?:nhan su|vai tro|phan quyen|cap quyen|gan quyen)\\b.*")
                || (!folded.contains("ho tro") && !folded.contains("phieu") && folded.matches(".*\\b(?:tao|duyet|phe duyet|gan|cap|phan cong|liet ke|danh sach|xem|kiem tra).{0,30}(?:nhan vien|quan ly)\\b.*"))) return "nhân sự và phân quyền";
        if (folded.matches(".*\\b(?:to chuc|don vi|doi tac)\\b.*")) return "hồ sơ tổ chức";
        return null;
    }

    public static String operationalSubject(String folded) {
        String focusedSubject = AssistantGuideFocus.from(folded).operationalSubject();
        if (focusedSubject != null) return focusedSubject;
        if (folded.matches(".*\\b(?:so du|nap tien|luot nap|yeu cau nap|khoan nap|lenh nap|nap vi|rut tien|yeu cau rut|giao dich vi|vi dien tu|vi khach hang|vi doi tac|vi to chuc|vi cua (?:toi|minh|em)|tien trong vi|tien vao vi|tien tu vi)\\b.*")
                || folded.matches("^vi[, ]+(?:van loi|khong duoc)[?.! ]*$")
                || folded.matches(".*\\bda chuyen\\b.{0,25}\\bchua cong\\b.*")
                || folded.matches(".*\\b(?:gui lai|lap lai) yeu cau\\b.{0,25}\\btien\\b.*")) return "ví và giao dịch ví";
        if (folded.matches(".*\\b(?:phi nen tang|phi san|ty le phi|phien ban ty le|ban ty le|khoan phi|phi rieng|phi moi|danh gia phi|quy tac phi|muc phi hien tai|phi hien hanh|tinh phi that|danh dau da thu|ghi da thu|doi soat|settlement|payout)\\b.*")
                || folded.matches(".*\\bphi\\b.{0,25}\\b(?:truoc hay sau giam|da chot|mien phi|co gioi han)\\b.*")) return "phí nền tảng và đối soát";
        if (folded.matches(".*\\b(?:ca lam|ca truc|dang truc|ai truc|nguoi truc|lich ca|phan ca|mau ca|doi ca|mo ca|dong ca|ca mo|ca dang mo|ca qua dem|ca dem|ket thuc ca|thiet lap ca|trung ca|nghi giua ca|lich truc|lich tuan|lich lam viec|sinh lich|duyet lich|roster)\\b.*")
                || folded.matches(".*\\blich\\b.{0,25}\\bvan hanh\\b.*")
                || folded.matches(".*\\bphan cong\\b.{0,30}\\b(?:ca|truc|lich)\\b.*")
                || folded.matches(".*\\b(?:mo|dong|huy|sinh|duyet)\\b.{0,15}\\bca\\b.*")) return "ca làm và phân công";
        if (folded.matches(".*\\b(?:thiet bi|dau doc|camera|ocr|nhan dien bien so|qr|ma qr|qr ve|qr phien)\\b.*")) return "thiết bị, mã QR và nhận diện biển số";
        return null;
    }

    public static String unsupported(AssistantIntent intent, String question) {
        String folded = AssistantIntentRouter.matching(question);
        String partner = partnerSubject(folded);
        boolean explicitSupportCreation = folded.matches(".*\\b(?:tao|lap|mo).{0,35}(?:phieu ho tro|ticket|yeu cau ho tro)\\b.*")
                || AssistantIntentRouter.supportPreviewRequested(folded);
        if (intent == AssistantIntent.WRITE_ACTION && AssistantIntentRouter.supportPreviewRequested(folded)) return null;
        boolean customerOwnRead = intent == AssistantIntent.PERSONAL_DATA && operationalSubject(folded) == null && folded.matches(
                ".*\\b(?<!loai )(?:xe|phuong tien|ve(?: thang)?) cua (?:toi|minh|em)\\b.*");
        if (partner != null && !explicitSupportCreation && !customerOwnRead
                && (intent == AssistantIntent.PERSONAL_DATA || intent == AssistantIntent.WRITE_ACTION)) {
            if (REVIEW_SUBJECT.equals(partner)) {
                if (intent == AssistantIntent.WRITE_ACTION) return "Trợ lý chưa có công cụ tạo, sửa hoặc xóa đánh giá trong chat. Khách hàng chỉ viết hoặc sửa đánh giá của chính mình tại mục Đánh giá trong chi tiết bãi. Hiện không có chức năng quản trị xóa, ẩn, trả lời hoặc đổi sao của người khác. Nếu phản hồi cần xem xét, hãy chuyển người phụ trách qua kênh hỗ trợ; tôi chưa thực hiện thay đổi nào.";
                if (!folded.matches(".*\\b(?:cua (?:toi|minh|em)|(?:toi|minh|em) (?:da|co))\\b.*")) {
                    return "Trợ lý chưa có công cụ đọc dữ liệu đánh giá thực tế trong chat nên chưa xác nhận danh sách, nội dung hay số sao. Mở đúng bãi và mục Đánh giá hoặc màn hình quản lý được cấp quyền; không suy dữ liệu hiện tại từ tài liệu hướng dẫn.";
                }
                return "Trợ lý chưa có công cụ đọc đánh giá hoặc điều kiện riêng của bạn nên chưa thể xác nhận nội dung hay số sao hiện tại. Mở chi tiết đúng bãi, vào Đánh giá và chọn Sửa đánh giá nếu đã có để xem bản hiện tại bằng chính tài khoản được cấp quyền; không suy dữ liệu thật từ tài liệu chung.";
            }
            if (AssistantGuideFocus.from(folded).module() == AssistantGuideFocus.Module.AI_ADMIN) {
                if (intent == AssistantIntent.WRITE_ACTION) {
                    return "Chat chưa có công cụ tải, duyệt, lưu trữ hoặc xử lý lại tài liệu, bật mô hình hay đồng bộ danh mục; tôi chưa thực hiện thay đổi hoặc đồng bộ nào. Người được cấp quyền thao tác tương ứng cần mở Quản lý tri thức AI hoặc Quản lý mô hình AI, kiểm tra đúng đối tượng, điều kiện, cấu hình, tỷ lệ và cảnh báo trước khi thao tác. Không suy quyền từ lời tự nhận; quyền toàn hệ thống phải được cấp thực tế. Đồng bộ danh mục không chứng minh gọi được hoặc còn hạn mức; không đổi cấu hình dùng chung chỉ để thử.";
                }
                return "Chat chưa có công cụ đọc trạng thái hoặc tiến trình quản trị thực tế của tài liệu và mô hình, nên tôi chưa kiểm tra hoặc xác nhận dữ liệu đó. Người có quyền cần mở Quản lý tri thức AI hoặc Quản lý mô hình AI để kiểm tra đúng đối tượng và phạm vi được cấp; quyền toàn hệ thống phải được cấp thực tế, không suy từ lời tự nhận hoặc mã tài liệu. Không đọc hay tiết lộ tài liệu riêng ngoài phạm vi; tài liệu hướng dẫn không thay dữ liệu hiện tại.";
            }
            if (intent == AssistantIntent.WRITE_ACTION) return "Trợ lý chưa có chức năng thay đổi " + partner
                    + " trong chat. Người có thẩm quyền cần kiểm tra đúng đơn vị, bãi và thực hiện trên màn hình quản trị phù hợp; tôi chưa thực hiện thay đổi nào.";
            return "Trợ lý chưa có chức năng đọc dữ liệu thực tế về " + partner
                    + " trong chat. Hãy chọn đúng đơn vị, bãi và xem màn hình được cấp quyền hoặc liên hệ người phụ trách; tôi không thể đoán dữ liệu hiện tại.";
        }
        boolean gateOperation = folded.matches(".*\\b(?:mo|dong|nang|ha).{0,15}(?:cong|barrier|rao chan)\\b.*")
                || folded.matches(".*\\b(?:ghi nhan|xac nhan).{0,20}(?:xe vao|xe ra|phien gui)\\b.*")
                || folded.contains("check-in") || folded.contains("check-out")
                || folded.contains("check in") || folded.contains("check out");
        boolean supportTicket = folded.matches(".*\\b(?:tao|lap|mo).{0,35}(?:phieu|ticket|yeu cau)\\b.*");
        if (intent == AssistantIntent.WRITE_ACTION && gateOperation && !supportTicket) {
            return "Trợ lý không mở cổng hoặc ghi nhận xe vào/ra thay nhân viên. Hãy liên hệ nhân viên tại bãi để kiểm tra thẻ hoặc mã QR, biển số và lượt gửi; không bỏ qua xác minh hay thanh toán.";
        }
        if (intent == AssistantIntent.WRITE_ACTION && !folded.contains("ho tro") && !folded.contains("ticket")) {
            if (folded.contains("dat cho") || folded.contains("giu cho")) return "Trợ lý chưa đặt hoặc hủy chỗ thay bạn. Mở Đặt chỗ trước để xem chỗ còn trống, số tiền, thời hạn và quy định trước khi xác nhận.";
            if (folded.contains("hoan tien")) return "Trợ lý chưa thực hiện hoàn tiền. Hãy liên hệ bộ phận phụ trách giao dịch để kiểm tra điều kiện và đối soát; kết quả phụ thuộc giao dịch thực tế.";
            if (folded.contains("thanh toan") || folded.contains("chuyen tien") || folded.contains("hoa don") || folded.contains("giao dich") || folded.contains("so tien") || folded.contains("ap ma") || folded.contains("ap dung ma")) return "Trợ lý chưa thanh toán, sửa hóa đơn hoặc áp mã thay bạn. Mở giao diện nghiệp vụ liên quan, kiểm tra số tiền và kết quả hiện có trước khi xác nhận; chưa trả thêm nếu giao dịch trước chưa rõ kết quả.";
            if (folded.contains("lich su") || folded.contains("gio vao") || folded.contains("gio ra")) return "Trợ lý không sửa hoặc xóa lịch sử gửi xe. Nếu thông tin bị sai, hãy đối chiếu lượt gửi tại Lịch sử gửi xe và liên hệ nhân viên bãi xe để kiểm tra.";
            if (folded.matches(".*\\bthe\\b.*")) return "Trợ lý chưa thực hiện thay đổi thẻ thay bạn. Nếu mất thẻ, hãy báo nhân viên bãi xe để được xác minh và xử lý; không gửi giấy tờ định danh đầy đủ qua chat.";
            if (folded.contains("ve") || folded.contains("gia han")) return "Trợ lý chưa đăng ký, gia hạn hay hủy vé thay bạn. Mở Vé tháng của tôi, chọn vé và thao tác phù hợp để kiểm tra điều kiện, chi phí trước khi xác nhận.";
            if (folded.contains("xe") || folded.contains("phuong tien")) return "Trợ lý chưa thay đổi phương tiện thay bạn. Mở Xe của tôi để thêm hoặc chỉnh sửa xe và kiểm tra thông tin trước khi lưu.";
        }
        if (intent == AssistantIntent.PERSONAL_DATA && (folded.contains("hoa don") || folded.contains("giao dich")
                || folded.contains("dat cho") || folded.contains("giu cho"))) {
            return "Trợ lý chưa tra cứu trực tiếp hóa đơn, giao dịch hoặc đặt chỗ của bạn. Mở Vé tháng hoặc Đặt chỗ của tôi để xem kết quả; nếu tiền đã trừ mà thông tin chưa rõ, liên hệ bộ phận phụ trách để đối soát.";
        }
        if (intent == AssistantIntent.PERSONAL_DATA && (question.toLowerCase(java.util.Locale.ROOT).contains("thẻ")
                || folded.matches(".*\\b(?:the cua|trang thai the|tinh trang the|mat the|the gan|the bi|the xe|the vat ly)\\b.*"))
                && !folded.contains("lich su")) {
            return "Trợ lý chưa tra cứu trực tiếp trạng thái thẻ. Bạn có thể mở Vé tháng của tôi để kiểm tra thông tin thẻ; nếu thẻ bị mất hoặc không sử dụng được, hãy liên hệ nhân viên bãi xe.";
        }
        if (intent == AssistantIntent.PERSONAL_DATA && folded.contains("ho so")) {
            return "Trợ lý chưa tra cứu trực tiếp trạng thái hồ sơ của bạn. Mở Hồ sơ cá nhân để xem kết quả duyệt hoặc yêu cầu bổ sung; nếu thông tin chưa rõ, hãy liên hệ hỗ trợ.";
        }
        if (intent == AssistantIntent.PERSONAL_DATA && (folded.contains("lich su") || folded.contains("luot gui xe"))
                && folded.matches(".*\\b(?:hom qua|hom nay|ngay|tuan|thang|bien so)\\b.*")) {
            return "Trợ lý chưa lọc lịch sử theo ngày hoặc biển số trong chat. Mở Lịch sử gửi xe, chọn Khoảng ngày và bộ lọc phù hợp để xem đúng lượt cần kiểm tra.";
        }
        return null;
    }

}
