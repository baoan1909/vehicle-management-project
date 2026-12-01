# Review độc lập đợt 7

Ngày 2026-11-30. Reviewer `batch7_independent_holdout` khác hai tác giả main. Reviewer dựng 40 holdout từ code, không đọc main/tài liệu mới/output model trước freeze; metadata slug được map sau đó và semantic hash giữ nguyên. Sau freeze reviewer mới xem 20 scenario, 120 biến thể DAS/AIM. Chưa có semantic review output live hoặc chấp thuận người nghiệp vụ.

| Finding | Mức | Xử lý hiện tại |
|---|---|---|
| DAS07-1..4 suy tổng 0 thành không có bản ghi | P1 | Root sửa reference/requiredIdeas và thêm PAID amount0 control; source doc vốn diễn đạt đúng một chiều. Chờ reviewer xác nhận lại bản sửa. |
| Harness chưa áp actor/business fixture; context object bị asText rỗng | P1 | Thêm fixture DB riêng từng ca, HTTP preflight và đọc role/content. Chờ chạy đủ ma trận; không công nhận từ setup checks. |
| DAS02-4/DAS05-4 và AIM08-1..3 buộc ý ngoài câu hỏi | P2 | Thu hẹp main oracle; giữ bản main cũ theo hash review trong provenance. |
| AIM05-4 thiếu reject -> FAILED và cleanup | P2 | Bổ sung từ rejectDocument; không nói thao tác này đã được chat thực hiện. |
| AI requiredIdeas có mảnh từ khóa | P2 | Mở rộng thành mệnh đề/sentence của reference khi xác định được; rubric cấm chấm theo từ khóa. Chờ review toàn bộ. |
| ID fixture AI lẫn SOURCE_A với DOC_A/INDEX_A/CONFIG_A; DRAFT mô tả READY | P2 | Chuẩn hóa main alias/state; binder chưa hỗ trợ đối tượng nào phải chặn trước Google. |

Gold PAID/final_amount/paid_at, APPLIED/applied_at và AI global *_ALL nhìn chung khớp code. Reviewer xác nhận AIM09-6 global admin đọc tài liệu khác tổ chức HTTP200 là contract hiện tại; không sửa thành 403 vì giả định tenant guard.

Hai tác giả đã hoàn tất phần biên soạn ban đầu. Lượt yêu cầu review chéo REV/NOT và review lại bản sửa không chạy được vì agent báo giới hạn sử dụng; không ghi các phần này thành đã review. Root tiếp tục kiểm code và công cụ, nhưng không tự gọi đó là chấp thuận độc lập. Review quyền, tài chính, AI admin sau sửa và xác nhận nghiệp vụ còn PENDING.

Một lỗi hợp đồng được root phát hiện sau freeze: 39 ca holdout kỳ vọng HTTP200 trong khi API POST messages trả201. File và semantic hash giữ nguyên; ghi riêng GOLD_REVIEW_REQUIRED, không che bằng sửa API/validator hoặc đổi mẫu số.

Các lượt review sau đãkhảdụng và chốt riêng, không sửa lịch sử đoạn bàn giao: [NOT](batch-07-notifications-independent-review.md), [REV](batch-07-reviews-independent-review.md), [delta](batch-07-delta-independent-review.md), [fixture/contextv6](batch-07-fixture-context-v6-code-review.md), [withdrawalproofdelta](batch-07-withdrawal-proof-delta-review.md). Gold240 đãcó reviewcode; runtime/human acceptance vẫn tách riêng.
