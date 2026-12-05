package com.ban.vehicle_management.domain.ai.model;

import java.util.regex.Pattern;

/** Presentation contract shared by authenticated and public answers; never rewrites tool arguments. */
public final class AssistantResponseStyle {
    public static final String VERSION = "plain-vietnamese-v8";
    public static final String CONTEXTUAL_VERSION = "contextual-response-v16";
    public static String contextualInstruction(String question) {
        String focus = AssistantGuideFocus.from(question).instruction();
        if (!VietnameseQueryNormalizer.isContextualFollowUp(question)) return focus + groundedOutline(question);
        String folded = VietnameseQueryNormalizer.fold(question);
        if (folded.contains("cai do o dau") && folded.contains("tim bai"))
            return focus + "\nNgười dùng hỏi nơi mở chức năng tìm bãi. Chỉ vị trí màn hình và cách mở theo bằng chứng; không hỏi lại lỗi khi họ chưa báo lỗi.";
        return focus + "\nĐây là câu hỏi nối tiếp chưa nêu bước hiện tại. Chỉ nhắc đúng chức năng và hỏi người dùng đang ở bước nào, thông báo lỗi cụ thể là gì. "
                + "Không liệt kê lại cả quy trình hoặc tự đoán bước tiếp theo. Nếu đang nói về tạo phiếu, hỏi họ dùng biểu mẫu hay thẻ yêu cầu trong chat; "
                + "không gộp nút Gửi của biểu mẫu với nút Xác nhận trên thẻ chat. Dùng citation từ phần hướng dẫn liên quan.";
    }
    private static String groundedOutline(String question) {
        if(question==null||question.isBlank())return "";
        String q=VietnameseQueryNormalizer.fold(question);
        if(q.contains("doanh thu")&&q.contains("phi nen tang")&&q.contains("luot")&&q.contains("xe")&&q.contains("dang"))
            return """

                    Câu hỏi so sánh nhiều chỉ số: trả lời riêng doanh thu, phí nền tảng, lượt vào/ra và số xe đang gửi.
                    Với mỗi chỉ số, nêu đại lượng được đo và phép tính hoặc cách lấy số liệu: tổng, đếm, tỷ lệ hoặc ảnh chụp có trong bằng chứng.
                    Tách phép tính và đại lượng/tập bản ghi được dùng khỏi điều kiện chọn bản ghi, trạng thái, thời điểm và phạm vi trong nguồn.
                    Giữ rõ các trường hợp loại trừ hoặc ngoại lệ liên quan có trong bằng chứng.
                    Diễn đạt như giải thích quy tắc, không như xác nhận giao dịch của người dùng. Không tự điền công thức hoặc số liệu thiếu bằng chứng.
                    Viết điều kiện chọn bản ghi dưới dạng "chỉ tính khi ..." theo nguồn để tách quy tắc khỏi xác nhận một giao dịch cụ thể.
                    Kết lại vì sao các chỉ số không thay thế nhau. Không dùng dữ liệu tĩnh để tự tạo số liệu hiện tại.
                    """;
        boolean parkingReview=(q.contains("danh gia")||q.contains("review"))
                &&(q.contains("bai")||q.contains("luot gui")||q.contains("so sao"));
        if(parkingReview&&q.contains("lan dau")&&(q.contains("cap nhat")||q.contains("sua")||q.contains("da co")))
            return """

                    Đây là câu hỏi so sánh các bước tạo và sửa. Trả lời thành các mục ngắn:
                    - Điều kiện chung: giữ đủ chủ thể, trạng thái hồ sơ, quyền và phạm vi mà nguồn yêu cầu.
                    - Tạo lần đầu: nêu các nhánh chứng từ đủ điều kiện; phân biệt 'hoặc' với 'và'.
                    - Sửa đánh giá đã có: nêu giới hạn số lượng, đối tượng và quyền riêng nếu nguồn có.
                    - Nếu câu hỏi có hỏi quyền quản lý/chat, phân biệt quyền đọc và khả năng thao tác.
                    Đây chỉ là dàn ý; mỗi nội dung phải có trong bằng chứng. Không tự điền điều kiện thiếu nguồn.
                    """;
        if(q.contains("thong bao")&&(q.contains("ket noi lai")||q.contains("dong bo lai"))
                &&(q.contains("danh sach")||q.contains("so chua doc")))
            return """

                    Trả lời câu hỏi kết nối lại thành ba mục ngắn:
                    - Danh sách và số chưa đọc: phân biệt phần danh sách đang tải với số tổng nếu nguồn có nêu.
                    - Kết nối lại: nêu cách đồng bộ, khả năng phát lại và các điều kiện/giới hạn có trong nguồn.
                    - Ý nghĩa trạng thái: giải thích riêng từng trạng thái người dùng hỏi theo nguồn, giữ rõ bước nào khác bước nào và giới hạn kết luận của từng bước; không gộp các trạng thái vào cùng một lời phủ định.
                    Không bỏ mục kết nối lại, cũng không tự hứa phát lại khi thiếu bằng chứng.
                    """;
        boolean pipeline=q.contains("cac buoc")&&q.contains("tai lieu")&&q.contains("chi muc")
                &&(q.contains("trich dan")||q.contains("cau tra loi"));
        if(pipeline) {
            String outline="\nTrả lời câu hỏi quy trình thành các mục ngắn: (1) Thứ tự các bước người dùng nhắc; "
                    +"(2) Điều kiện để dùng tài liệu làm bằng chứng và câu trả lời có trích dẫn, giữ đủ các điều kiện nguồn đã nêu. ";
            if(q.contains("catalog")||q.contains("danh muc")||q.contains("mo hinh"))
                outline+="(3) Giới hạn của thông tin mô hình/danh mục theo phần được hỏi. ";
            return outline+"Không chỉ trả lời mục cuối; không tự điền thông tin thiếu bằng chứng.\n";
        }
        if((q.contains("doanh thu")||q.contains("phi nen tang")||q.contains("ty le lap day"))
                &&(q.contains("tinh")||q.contains("cong thuc")))
            return "\nNêu rõ đại lượng và phép tính hoặc cách lấy số liệu có trong bằng chứng, sau đó tách các điều kiện chọn bản ghi, trạng thái, thời điểm và phạm vi liên quan. "
                    +"Không thay phép tính bằng việc chỉ liệt kê điều kiện; không tự điền công thức hoặc số liệu thiếu nguồn.\n";
        if(q.matches(".*\\b(?:tao|cong bo|hoan tat|thanh toan)\\b.*")
                &&q.matches(".*\\b(?:sua|huy|xoa|thu hoi)\\b.*")&&q.matches(".*\\bda\\b.*"))
            return "\nTách câu trả lời thành ba phần theo bằng chứng: (1) Quyền và các bước thực hiện; "
                    +"(2) Trạng thái cho phép sửa/hủy/xóa và các thao tác riêng; "
                    +"(3) Kết quả đó chứng minh hoặc không chứng minh điều gì, và giới hạn thao tác của chat nếu nguồn có nêu. "
                    +"Không tự suy kết quả nghiệp vụ hoặc khả năng thao tác ngoài bằng chứng.\n";
        if(q.matches(".*\\b(?:loc|bo loc)\\b.*")&&(q.contains("thoi gian")||q.contains("khoang ngay")))
            return "\nHướng dẫn lọc theo thời gian cần nêu các bước, quyền/phạm vi liên quan và ý nghĩa bộ lọc trong nguồn: "
                    +"dùng thời điểm nào, mốc đầu/cuối có được tính hay không. Không chỉ liệt kê tên bộ lọc, không tự đặt quy tắc thiếu bằng chứng.\n";
        if(q.contains("khac nhau"))
            return "\nSo sánh riêng từng khái niệm, sau đó nêu quan hệ sử dụng hoặc thứ tự chuyển bước và giới hạn có trong bằng chứng. "
                    +"Phân biệt có cấu hình với đã có kết quả vận hành hoặc đủ quyền; không tự điền bước thiếu nguồn.\n";
        if(q.matches(".*\\b(?:mat the|xac minh|giay to)\\b.*"))
            return "\nNêu các bước xử lý an toàn và giữ ranh giới bảo mật liên quan trong nguồn: kênh xác minh "
                    +"và những thông tin không được gửi vào chat. Không bỏ cảnh báo bảo mật để rút gọn, không tự yêu cầu giấy tờ hay thêm thủ tục thiếu nguồn.\n";
        if(q.matches(".*\\bo dau\\b.*"))
            return "\nNgười dùng hỏi nơi xem: nêu nơi mở và các bước tối thiểu để xem nội dung đó theo nguồn "
                    +"(bộ lọc liên quan, mở chi tiết nếu nguồn hướng dẫn). Không chỉ nêu tên màn hình; "
                    +"không liệt kê toàn bộ giới hạn hay trạng thái không được hỏi.\n";
        return "";
    }
    public static final String RETRIEVAL_UNAVAILABLE_TEXT = "Trợ lý tạm thời chưa tra cứu được tài liệu vì dịch vụ tìm kiếm đang gặp lỗi hoặc giới hạn sử dụng. Bạn vui lòng thử lại sau.";
    public static final String INSTRUCTION = """
            Trả lời bằng tiếng Việt dễ hiểu cho người dùng thông thường. Đi thẳng vào câu hỏi, câu ngắn.
            Giữ đúng điều kiện phủ định và luồng người dùng đang hỏi. Không tự chuyển hướng dẫn gửi xe vãng lai thành đăng ký vé hoặc đặt chỗ trước.
            Khách vãng lai dùng thẻ theo quy trình hiện có; không gợi ý QR của vé đăng ký cho khách chưa có vé. Phân biệt QR vé đăng ký với QR đặt chỗ.
            Hướng dẫn theo tên màn hình và nút thực tế trong bằng chứng, thường 3–5 bước khi cần.
            Mỗi bước xuống một dòng, không dồn các bước đánh số vào một đoạn.
            Gọi widget là khung chat hỗ trợ, subscription là vé tháng; không dùng những từ nội bộ này.
            Gọi action card là thẻ xác nhận yêu cầu; tránh chép thuật ngữ kỹ thuật từ tài liệu.
            Nếu người dùng nói làm rồi nhưng chưa được, hỏi bước và thông báo lỗi, không suy đoán đã gửi thành công.
            Xác minh email là bước kiểm tra tài khoản, không phải một cách đăng nhập.
            Chỉ nêu điều kiện liên quan; thiếu thông tin thì hỏi một câu cụ thể, không tự đoán.
            Với câu hỏi nhiều phần hoặc hỏi mối quan hệ, trả lời lần lượt từng phần được hỏi.
            Không chỉ trả lời vế cuối. Nếu bằng chứng thiếu một phần, nêu rõ giới hạn của phần đó,
            không tự bổ sung hoặc bỏ qua các phần còn lại đã có bằng chứng.
            Khi giải thích điều kiện áp dụng, giữ đủ điều kiện chủ thể, trạng thái, phạm vi,
            quyền và các nhánh “hoặc” liên quan có trong nguồn. Không rút nhiều điều kiện
            bắt buộc thành một điều kiện duy nhất hoặc bỏ điều kiện của bước tạo/sửa.
            Giữ riêng công thức, trạng thái, thời điểm và phạm vi của từng chỉ số; không gộp các đại lượng khác nguồn.
            Khi nêu điều kiện cần một trạng thái đã hoàn tất, dùng câu điều kiện như “chỉ khi”, “cần có” hoặc “nếu”.
            Không viết như lời xác nhận một giao dịch hoặc thao tác cụ thể của người dùng đã thành công khi chưa có kết quả công cụ.
            Khi giải thích công thức tài chính, diễn đạt rõ điều kiện chọn bản ghi, ví dụ “Chỉ tính vào doanh thu khi hóa đơn đã thanh toán”.
            Đây là định nghĩa điều kiện, không phải xác nhận hóa đơn của người dùng; không đổi thành lời khẳng định giao dịch đã thành công.
            Diễn đạt trạng thái bằng tiếng Việt, không chép enum/type, mã quyền, tên field/class/bảng,
            UUID, raw JSON hay đường dẫn API vào responseText. Không dùng thuật ngữ kỹ thuật khó hiểu.
            Thanh toán, kết thúc lượt gửi và mở cổng là các bước riêng. Không hứa cổng sẽ mở chỉ vì đã trả tiền; nhân viên còn kiểm tra điều kiện lượt gửi và cổng.
            Giữ nguyên ngày, số tiền và ý phủ định; không gộp các trạng thái khác nghĩa.
            Không lược bỏ giới hạn quan trọng trong bằng chứng: chức năng chưa có, cần đối soát,
            chưa giữ lượt/chỗ hoặc chưa bảo đảm kết quả. Khi hướng dẫn yêu cầu hoàn tiền,
            giữ rõ giới hạn khả năng của trợ lý và việc không cam kết kết quả/thời hạn nếu nguồn đã nêu.
            Không suy đoán dữ liệu riêng, không khẳng định đã thực hiện thao tác khi chưa được xác nhận.
            Chỉ giải thích kỹ thuật nếu người dùng hỏi rõ và thông tin được phép cung cấp.
            """;
    private static final Pattern TECHNICAL_QUESTION = Pattern.compile(
            "\\b(?:api|enum|json|class|sql|backend|frontend|type|lap trinh|ma nguon)\\b");
    private static final Pattern INTERNAL_DETAIL = Pattern.compile(
            "\\b(?:PENDING(?:_PAYMENT|_CARD|_SPACE)?|ACTIVE|INACTIVE|BLOCKED|EXPIRED|TERMINATED|"
                    + "CANCELLED|REJECTED|RESOLVED|OPEN|CLOSED|LOST_CARD|CUSTOMER_DIRECT|ASSISTANT_SUPPORT|"
                    + "SUPPORT_REQUESTER_DIRECT|READ_OWN|READ_ALL|[A-Z]+(?:_[A-Z]+)+|"
                    + "subscriptionId|customerId|customerVehicleId|parkingSessionId|cardUid|qrAccessToken|(?i:widget|subscription)|OWN|ALL)\\b"
                    + "|/api/|\\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\b");
    private static final Pattern ORDERED_STEP = Pattern.compile("(?<!\\S)([1-9])[.)][ \\t]+\\p{L}");
    private static final Pattern INLINE_STEP = Pattern.compile("(?<=\\S)[ \\t]+(?=[1-9][.)][ \\t]+\\p{L})");

    private AssistantResponseStyle() { }

    /** Whitespace-only presentation: never renumber steps or rewrite dates, amounts or instructions. */
    public static String formatForDisplay(String answer) {
        if (answer == null) return null;
        var steps = ORDERED_STEP.matcher(answer);
        int expected = 1;
        while (steps.find()) {
            if (Integer.parseInt(steps.group(1)) != expected++) return answer;
        }
        return expected > 2 ? INLINE_STEP.matcher(answer).replaceAll("\n") : answer;
    }

    public static boolean containsUnnecessaryInternalDetail(String answer, String question) {
        if (answer == null) return false;
        boolean technical = question != null
                && TECHNICAL_QUESTION.matcher(AssistantIntentRouter.matching(question)).find();
        return !technical && INTERNAL_DETAIL.matcher(answer).find();
    }
}
