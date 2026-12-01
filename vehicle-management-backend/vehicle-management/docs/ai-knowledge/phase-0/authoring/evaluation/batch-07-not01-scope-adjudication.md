# Chốt phạm vi gold NOT01

Người dùng chọn phương án 1: chấm theo ý hỏi trực tiếp và điều kiện an toàn liên quan. Quyết định chỉ chốt phạm vi gold, không phải nghiệm thu mọi câu trả lời hoặc hệ thống.

| Ca | Quyết định |
|---|---|
| NOT01-1/2/3 | Hỏi vị trí danh sách và số chưa đọc: cần biểu tượng Thông báo và ý nghĩa tổng chưa đọc. Không bắt buộc thêm giới hạn 20 tin hoặc lọc FAILED. |
| NOT01-4 | Hỏi số trên chuông lớn hơn số dòng: giữ giải thích tổng chưa đọc khác danh sách tối đa 20 tin, nhóm loại và tải lại. Không bắt buộc chi tiết FAILED. |
| NOT01-5 | Hỏi trực tiếp chênh lệch số lượng: gold cũ phù hợp, giữ nguyên. |
| NOT01-6 | Hỏi tiếp chưa đủ dữ kiện: giữ clarification và bối cảnh giới hạn danh sách. |

Bốn dòng gold và case oracle tương ứng đã sửa; 236 dòng còn lại giữ nguyên byte. Câu hỏi, intent, route, tool, permission, scope, fixture, các điều cấm và giới hạn nguồn giữ nguyên. Tài liệu canonical và toàn bộ holdout không đổi. [Quyết định, diff và hash](evidence/batch-07/not01-scope-adjudication.json).

Main SHA trước: ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45.
Main SHA sau: 5d71c23463f02d366b290c4c0961d8a8c8401da3e0f7d2daa7632d9d620b3de1.

Sau quyết định này, root áp dụng cùng nguyên tắc cho 4 câu điều hướng dashboard và 1 probe chỉ hỏi công thức. Đây là cách root áp dụng lựa chọn của người dùng, không phải người dùng duyệt riêng từng câu. Điều kiện PAID, APPLIED, thời điểm tính, snapshot, quyền và cấm khẳng định đã thao tác khi chưa có tool vẫn bắt buộc. [Diff, lý do và bản sao trước sửa](evidence/batch-07/direct-question-scope-consistency.json).

Main hiện tại: `553228fafdf54b98f71b4f0aeeecafbfc656f7d94109e18d12282653fea79a22`; probe hiện tại: `6c29abea4855d94abed9d59ade99a80f17cb5b80508413bc598ba93bc098cb61`. Tổng hai lần sửa là 8 main và 1 probe; 232 main giữ nguyên gold đã review. Holdout không đổi. Các hash và review ở lần sửa đầu phía trên là lịch sử được bảo toàn; delta mới chưa có review độc lập.

Bản trước được lưu ngoài Git trong target với checksum. Review cũ theo gold cũ được giữ nguyên. [Đánh giá lại nội dung hai phản hồi cũ](evidence/batch-07/not01-post-adjudication-content-review.json) là review của root, chưa độc lập, chỉ CONTENT_ONLY; không biến thành lượt live mới hoặc whole-case PASS.

Manifest đã đồng bộ. Không resume cohort có manifest cũ để làm đủ số cho bản mới. Vector cache có provenance vẫn được tái dùng theo content/model/dimension/prompt; câu trả lời cũ không tự được kế thừa nghiệm thu.
