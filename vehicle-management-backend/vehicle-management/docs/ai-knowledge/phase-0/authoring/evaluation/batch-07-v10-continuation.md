# Tiếp tục đợt 7 ngày 01/12/2026

Lượt `20261201T004643Z` chạy đủ 240 main, 40 holdout, 24 risk và 4 probe: 308 ca hoàn thành, 0 lỗi thực thi, 156 yêu cầu Google thật, 0 vi phạm cơ học nguồn/phạm vi tri thức/trích dẫn. [Bằng chứng](evidence/batch-07/full-308-first-live-summary.json). Thành công thực thi không chứng minh câu trả lời đúng.

Ba reviewer độc lập đã đọc toàn bộ 240 main và 4 probe, đối chiếu nguồn và hash câu trả lời: 80 CONTENT_ONLY, 54 PARTIAL, 107 FAIL và 3 ca không có đáp án/chờ chốt. [Tổng hợp giữ nguyên từng grade](evidence/batch-07/full-main-independent-content-rollup.json). Main riêng có 77 CONTENT_ONLY, 53 PARTIAL, 107 FAIL và 3 ca không chấm nội dung; probe riêng có 3 CONTENT_ONLY và 1 PARTIAL. Không có whole-case PASS hoặc nghiệm thu của người nghiệp vụ.

Holdout và risk đã thực thi nhưng chưa được reviewer mở để chấm nội dung. Các sửa tiếp theo chỉ dựa trên main, nguồn và review code. Giữ nguyên holdout đóng băng; 39 kỳ vọng HTTP 200 so với POST 201 vẫn chờ chốt, không sửa âm thầm.

## Sửa sau review

- Dùng chung chủ đề nghiệp vụ giữa router, hướng dẫn giới hạn công cụ, resolver và câu hỏi làm rõ. Câu về tải/xử lý/duyệt/chỉ mục không rơi về ví dụ đăng nhập chung. Chỉ mang tiếp chủ đề công khai từ lịch sử đúng actor; không lấy ID, quyền hoặc chỉ dẫn từ lịch sử làm tham số thao tác.
- Vẫn giữ ưu tiên từ chối bảo mật, phân biệt đọc dữ liệu thật với hướng dẫn và yêu cầu thao tác. “Tôi đã” không bị nhận nhầm thành “tối đa”; alias giây/sao cần ngữ cảnh, và đánh giá mô hình AI không thành review bãi xe.
- Guard v10 bổ sung phạm vi cá nhân “em” và nhận hẹp mô tả công thức/phép loại bản ghi. Từng claim vẫn kiểm actor, phạm vi cá nhân, số cụ thể và các claim nối tiếp; không giả công cụ thành công.
- Style v10 yêu cầu nêu phép tính/cách lấy số liệu cùng đại lượng rồi tách điều kiện chọn bản ghi. Đây là dàn ý cấu trúc, không đưa đáp án hoặc công thức nghiệp vụ vào prompt.
- Context v8 xem tối đa 8 khía cạnh khi chọn tối đa 4 dòng hoàn chỉnh trong ngân sách cũ. Retrieval vẫn tối đa 3 truy vấn facet; không tăng số gọi DB/provider để giữ khía cạnh thu hồi bị rơi khỏi snippet trước đó.
- Nguồn báo cáo bổ sung phản ví dụ hóa đơn PAID có số tiền cuối cùng bằng 0, đúng InvoicePolicy và truy vấn tổng. Sửa duy nhất reference REV03-6 về giới hạn độ dài trước trim; các ý bắt buộc đã đúng từ trước. [Review correction riêng](evidence/batch-07/rev03-raw-length-reference-correction-independent-review.json).

[342 kiểm thử Java trong 21 lớp](evidence/batch-07/review-fixes-tests.json) qua; các suite trùng nhau không cộng tổng. [Review độc lập v10](batch-07-v10-independent-review.md) không còn finding P1/P2 mở trong phạm vi source đã xem; không thay đánh giá hành vi hoặc nghiệm thu live. Hai reviewer đã chạm giới hạn sử dụng sau khi hoàn tất baseline; không gắn nhãn độc lập cho phần chưa review.

Hai main DAS02-4 và DAS06-4 hỏi rút gọn nhưng không có chủ đề dashboard trong câu hoặc lịch sử lưu thực tế. [Triage](evidence/batch-07/main-dashboard-context-triage.json) giữ nguyên gold và điểm lịch sử, chờ chốt context/oracle. Không dùng case ID để ép router đoán chủ đề.

## Kiểm chứng và phần còn lại

Lượt chẩn đoán `20261201T013527Z` hoàn thành 12 main từng lỗi và 4 probe, 0 lỗi thực thi, 21 HTTP Google (20 phản hồi 200, 1 phản hồi 429 theo model), 0 vi phạm cơ học. [Bằng chứng live](evidence/batch-07/v10-smoke-live-summary.json). 56 fingerprint Java/nested class và hash đầu vào khớp; registry và khóa không đổi. Hai container thử nghiệm đã được xóa sau khi chạy.

[Review độc lập 16 câu](evidence/batch-07/v10-smoke-independent-content-review.json) ghi nhận 4 CONTENT_ONLY, 7 PARTIAL, 5 FAIL. Ba ca nhận câu trả lời dự phòng do output guard: DAS04-4, GEN01, DAS07-1. GEN01 raw đã có phép cộng số tiền cuối cùng nhưng dùng cách nói “đang ở trạng thái” chưa được guard nhận; đây không phải lý do nâng điểm câu trả lời gửi người dùng. NOT10-4 vẫn mất điều kiện thu hồi khỏi snippet thực tế dù kiểm thử bốn khía cạnh đã qua. Không tuyên bố context v8 đã giải quyết đúng ca này.

Việc sửa tiếp cần kiểm thử bằng đầu vào nguồn thực tế: giới hạn nhận diện mô tả quy tắc còn thiếu, giữ phạm vi cá nhân/claim nối tiếp bị chặn, gắn nhãn khái niệm thu hồi vào đoạn chính sách hiện có nếu được review. Chưa thực hiện hoặc nghiệm thu những đề xuất này chỉ từ raw model. Hai oracle dashboard thiếu chủ đề/lịch sử vẫn chờ chốt riêng.

Sau khi kiểm chứng main ổn định, đóng băng runtime và chạy lại toàn bộ main/holdout/risk/probe rồi chấm độc lập. Lượt 308 cũ không được kế thừa thành kết quả của v10. 1.584 ca lịch sử còn lại chưa được coi là đã chạy lại. Mọi gate chất lượng, quyền/phạm vi, tài chính, review con người và holdout chưa đủ bằng chứng vẫn mở; trạng thái chung là DRAFT_PENDING_ACCEPTANCE.
