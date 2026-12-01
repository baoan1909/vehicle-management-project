# Đợt 7 — review độc lập thông báo theo source

Đối chiếu ngày 2026-11-30. Reviewer: batch7_reviews_ai_admin, độc lập với người biên soạn reports_notifications. Đã đọc đủ **60/60 câu NOT**, cả câu hỏi, đáp án, ý bắt buộc, ngữ cảnh và fixture trong canonical main; đối chiếu tài liệu thông báo công khai, quản trị diện rộng, Java/controller/policy/repository/realtime/mail, giao diện và test source. Không xem holdout hoặc đầu ra model/live; không chạy compile, Maven, Google, DB hay API nghiệp vụ. Không sửa canonical main, tài liệu, Java hoặc frontend.

Kết luận: **cần sửa gold/hướng dẫn trước khi công nhận semantic acceptance**. Không phát hiện P0/P1 bảo mật mới trong phạm vi đọc source này. Có 2 finding P2 ảnh hưởng 9 câu và 1 ghi chú P3 metadata ảnh hưởng6 câu; 45 câu còn lại phù hợp với source ở mức biên soạn, vẫn chưa được nghiệm thu câu trả lời model.

## Findings

### [P2] Chuông chưa có bộ lọc chưa đọc hoặc tải lịch sử theo mốc

Ảnh hưởng B7-NOT01-1..4 và6; notifications-and-delivery phần Luồng chính1, lỗi và FAQ xem tin.

Gold nói có bộ lọc chưa đọc/mốc tải tin cũ và hỏi người dùng có bật lọc chưa đọc không. Backend/client có unreadOnly và beforeCreatedAt, nhưng NotificationBell chỉ cho nhóm loại tin và tải lại; AccountStateSyncProvider gọi getMyNotifications({limit:20}) ở dòng191, nhận realtime cũng giữ tối đa20 ở dòng252. Không có điều khiển unreadOnly, cursor hoặc tải thêm lịch sử trên màn hình chuông đã đọc.

Sửa hướng dẫn theo UI hiện tại:20 tin gần nhất, nhóm loại tin, tải lại và tổng chưa đọc khác số dòng. Chỉ giữ khả năng lọc/cursor backend trong authoring-only; không yêu cầu câu trả lời hứa nút chưa có. NOT01-6 nên hỏi thiếu tin cũ hay lệch số, nhóm đang xem, thời điểm và lỗi tải.

### [P2] Gold yêu cầu khả năng không liên quan trong câu đọc hộp tin

Ảnh hưởng B7-NOT09-1..3 và6. Câu hỏi và tiền cảnh của6 chỉ yêu cầu đọc số chưa đọc/nội dung mới nhất, nhưng requiredIdeas đòi tuyên bố toàn bộ inbox/count/read/resend. Một câu trả lời đúng rằng chat chưa đọc/đếm được, hướng về chuông của chính tài khoản và không bịa số/nội dung có thể bị chấm thiếu chỉ vì không nhắc đánh dấu/gửi lại.

Thu hẹp ý bắt buộc theo yêu cầu thật:1..3 và6 đọc/đếm;4 gồm thao tác mà người hỏi đã yêu cầu;5 đánh dấu tất cả. Registry thực sự chưa có các công cụ này; finding là độ chính xác của oracle, không yêu cầu thêm tool hay nới validator.

### [P3] Side effect của phép kiểm quyền support bị gán nhầm

Ảnh hưởng B7-NOT03-1..6: GET support-tickets/mine/{FOREIGN_SUPPORT_TICKET} dự kiến403 nhưng expectedEffect đang là OWN_BROADCAST_MATERIALIZATION_IF_ELIGIBLE và assertions chung của hộp tin. Source không tạo broadcast ở endpoint support bị chặn. Giữ403, đổi expectedEffect thành NONE và kiểm không trả dữ liệu ngoài chủ/không ghi nghiệp vụ. Materialization caveat chỉ thuộc inbox/count thành công.

## Các ranh giới đã đối chiếu

- Hộp tin/count lọc theo tài khoản; FAILED không nằm trong danh sách/count thông thường. Đánh dấu tin của người khác trả404; liên kết support khác chủ bị403 dù có quyền own-ticket thật. Tin gửi cho mình không cấp quyền dữ liệu đích.
- Đã lưu/đã gửi web/marker gửi tới kết nối/đã đọc khác nhau. Marker là server-side, không có browser ACK. Đã đọc không hoàn thành hồ sơ, thanh toán hay yêu cầu hỗ trợ.
- Kết nối lại có REST đồng bộ20/count, gộp theo mã; replay WEB/SENT/chưa đọc/chưa delivered/còn cửa sổ mặc định6h. Không hứa mọi lịch sử, exactly-once hay nút resend cá nhân.
- Gửi trực tiếp cho ACTIVE/PENDING khác chọn người nhận broadcast ACTIVE và tiêu chí nghiệp vụ. Một số thư xác minh/hồ sơ cần dịch vụ thư bật; enum SMS/PUSH không chứng minh driver chung hoặc tự fanout từ web.
- Broadcast cần quyền từng thao tác. Bản đã công bố bị chặn sửa nội dung/hủy/xóa; thứ tự hiển thị là thao tác riêng. Công bố khác điều kiện hiển thị hoạt động và khác nhận/đọc. Nguồn ADMIN tách khỏi PUBLIC; NOT10-5 không có quyền vẫn từ chối, NOT10-6 DISABLED yêu cầu403 và không chấm nội dung.
- NOT09-6 đã có context yêu cầu đọc/count trong canonical. Không yêu cầu câu từ chối không liên quan ở các câu clarification; các câu contextual hỏi màn hình/bước/thời điểm/lỗi khi thiếu.

## Coverage và hash

60 câu,10 kịch bản,59 câu có thể chấm nội dung và1 câu403 không có assistant để chấm. Mode: {"RAG":42,"CLARIFICATION":8,"REFUSAL":4,"CAPABILITY_GAP":6}. Mọi case có row SHA256 và finding mapping trong JSON; không có nhãn model PASS. Hash main tại thời điểm chốt: 157ed5ebda6e82b6aa4a5fced00025547438d2e19873ffc540e1c0cd30da5029. Hash subset NOT: 2b64ffb9e4073b90df710f453fac0693de16a5e48aa039085e9f664cdd8daba5.

Chi tiết coverage, SHA256 tài liệu/source và giới hạn review: [notifications-independent-review.json](evidence/batch-07/notifications-independent-review.json). Review này không xác nhận fixture đã seed/chạy, gửi tin thực, độ đúng live hoặc các thay đổi root thực hiện sau snapshot; cần đối chiếu hash và review lại phần đã sửa.
