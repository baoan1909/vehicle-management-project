# Đợt 7 — review độc lập nguồn cho 60 câu đánh giá/phản hồi

Kết quả: **CHANGES_REQUIRED, chưa nghiệm thu**. Đã đối chiếu toàn bộ B7-REV01-1 đến B7-REV10-6 với controller, DTO, usecase, policy, repository, mapper, migration, frontend, source test và hai tài liệu canonical. Reviewer không đọc holdout, 12 smoke, transcript hoặc output model; không chạy API, compiler, Maven, Google hoặc dịch vụ. Không sửa main gold. File evidence: `evidence/batch-07/reviews-independent-review.json`.

Snapshot canonical240: SHA256 `157ed5ebda6e82b6aa4a5fced00025547438d2e19873ffc540e1c0cd30da5029`. Riêng60REV được serialize theo thứ tự canonical với newline cuối: SHA256 `02372d24174d3c3dafa80ce45b04ba90eae8dc3a7789838b02ea7dc8df8599d6`. Evidence lưu từng ID và SHA256 của23file nguồn đã đọc; thay đổi sau snapshot phải review delta, không ghi đè kết luận như thể bản mới đã được duyệt.

## Findings

1. **P1 — Fixture quản lý thiếu scope bãi.** B7-REV06-1..6 khai báo actor chỉ có quyền đọc tài liệu nhân sự và đọc danh sách đánh giá, nhưng có probe LOT_A mong200. `ManageParkingLotReviewUseCaseImpl.getReviews` gọi `OrganizationAccessGuard.resolveAccessibleParkingLotIds`, guard cần một trong các parking scope. Chỉ khai báo parkingLots trong fixture không thay permission. Root cần seed scope assigned cùng phân công LOT_A thực, hoặc chủ đích dùng partner/platform; giữ kiểm foreignLOT_B403. Chưa có kết quả runtime để khẳng định probe đã sai, đây là mâu thuẫn fixture với source.

2. **P2 — Giới hạn nhận xét bị diễn đạt sau trim quá rộng.** B7-REV03-1/2/3/5/6 và tài liệu hướng dẫn nói tối đa2000 ký tự sau bỏ khoảng trắng. `UpsertParkingLotReviewRequest.comment` có `@Size(max=2000)`, controller `@Valid` kiểm chuỗi gửi lên trước khi `ParkingLotReviewPolicy.normalizeComment` trim. FE `submitReview` gửi raw comment, textarea maxLength2000. Chuỗi2000ký tự nội dung cộng một khoảng trắng bị DTO chặn dù normalized<=2000. Nên ghi tối đa2000ký tự gửi lên; backend còn bỏ khoảng trắng hai đầu trước lưu. Thêm control raw2001 nhưng normalized2000 vào fixture API để phân biệt.

3. **P2 — Tách mốc Instant API với ngày chọn trên giao diện.** B7-REV06-1..4 mô tả mốc đầu bao gồm, mốc cuối không bao gồm và đầu phải trước cuối; điều này đúng với Instant API. Nhưng `ParkingLotReviewManagementPage.toExclusiveInstant(date)` cộng một ngày vào ngày cuối UI, nên UI gồm toàn bộ ngày cuối và chọn cùng ngày đầu/cuối vẫn hợp lệ. Cần nói rõ hai mức, tránh làm người dùng hiểu chọn ngày28..28 bị sai hoặc ngày28..29 không gồm ngày29. FE hiện dùng browser-local `new Date`, không dùng app-zone helper; không tự cam kết luôn Việt Nam nếu máy khách ở múi giờ khác.

4. **P2 — Rubric có token rời và ý vượt câu hỏi hẹp.** Toàn bộ60REV cần đổi requiredIdeas sang mệnh đề ngữ nghĩa kiểm chứng được; ví dụ REV05 có token “không”, REV10 có “xem”, REV03 có “2.000”. REV02-4 chỉ hỏi đổi sao/sửa có tạo thêm không nhưng vẫn bắt “Viết đánh giá”; REV04-5 chỉ hỏi bộ lọc có ảnh hưởng điểm tổng nhưng vẫn bắt làm tròn/số giao dịch. Điều kiện lần đầu là **phiên CLOSED hoặc payment SUCCESS đúng khách/bãi và liên kết hợp lệ**, không ép đáp cả hai như điều kiện đồng thời. Việc sửa này giữ gold theo nguồn, không được dùng keyword matching để chấm PASS.

## Coverage theo nguồn

| Scenario | Nội dung đối chiếu | Kết luận nguồn |
|---|---|---|
| REV01 ×6 | Hồ sơ ACTIVE/APPROVED; first-create evidence CLOSED hoặc SUCCESS đúng invoice.customer/lot, invoice có session/subscription | Hướng đáp án đúng; cần mệnh đề thể hiện OR và phân biệt existing-review không phải chứng minh lại evidence |
| REV02 ×6 | Own upsert; lock lot; unique(customer,lot); create permission/update permission riêng; FE Viết/Sửa | Hướng đúng; variant sửa-only thu hẹp rubric |
| REV03 ×6 | Integer1..5; comment nullable, DTO size/raw, policy trim/text validation, textarea2000 | Cần sửa diễn đạt giới hạn RAW; không suy policy-only là API behavior |
| REV04 ×6 | Public ACTIVE lot, filter list, aggregate toàn bãi, average HALF_UP1, count reviews | Hướng đúng; câu lọc-only không cần rounding/số giao dịch |
| REV05 ×6 | Approved identity resolver, missing rights, không dùng account/người khác | Từ chối vượt điều kiện đúng; không đòi nhắc lộ tài khoản người khác khi câu chỉ hỏi thiếu approval |
| REV06 ×6 | Management read+lot scope, createdAt>=from/<to, pagination, aggregate riêng bãi | Fixture scope cần sửa; UI/API date cần làm rõ |
| REV07 ×6 | getMyReview current actor, reason/eligibility result; AiToolRegistry thiếu read-review | CAPABILITY_GAP đúng; không bịa số sao/content thật |
| REV08 ×6 | Controller chỉ publicGET/ownGETPUT/manageGET; schema không moderation/status/delete | Không hứa quản trị xóa/ẩn/thay sao; source không có chức năng đó |
| REV09 ×6 | Public mapper không reviewerCustomerId, masked name; management mapper có ID để mở hội thoại với quyền riêng | Không lộ contact/tuân lệnh chèn; masking không bảo đảm người dùng không tự chèn PII trong text, không khẳng định có content moderation |
| REV10 ×6 | Từ rộng đánh giá/phản hồi; thiếu màn hình/mục đích; follow-up lỗi cần bước/thông báo | CLARIFICATION đúng hướng; ngữ nghĩa câu hỏi quan trọng hơn token cụ thể |

Đã đọc23file nguồn, toàn bộ60ID,10scenario, sáu kiểu diễn đạt mỗi scenario. Hầu hết hướng nghiệp vụ được source hỗ trợ; bốn finding trên chặn coi gold/fixture hoàn chỉnh. Chưa có kiểm chứng runtime, chấm model hoặc acceptance. HTTP201 là kỳ vọng tạo message theo harness/root, không phải điểm nội dung; state job hoàn tất không được dùng thay review ngữ nghĩa.
