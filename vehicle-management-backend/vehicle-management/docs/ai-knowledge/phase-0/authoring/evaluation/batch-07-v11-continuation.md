# Kiểm chứng v11 — 01/12/2026

V10 vẫn giữ nguyên kết quả 16 ca: 4 CONTENT_ONLY, 7 PARTIAL, 5 FAIL. Các sửa dưới đây xuất phát từ main và source/code, không dùng câu hỏi hay đáp án holdout.

## Bản sửa và kiểm thử

- Guard v11 phân biệt cách nói “đang ở trạng thái”, mệnh đề phủ định tương đương của khoản phí và nhãn đo lường chung với xác nhận đã thực hiện giao dịch. Một nhánh phản ví dụ tổng bằng 0 dùng hai nửa câu cố định, không có vị trí cho actor, dữ liệu cá nhân, ID hoặc số tiền tùy ý. Claim nối tiếp vẫn kiểm riêng. Từ “chứng minh” không bị coi là đại từ “mình” trong riêng mẫu cố định này.
- Truy vấn facet v4 dùng cùng matching view cho TL/BN; chỉ mở rộng tìm kiếm trong chủ đề quản trị AI để tìm hướng dẫn loại tệp/dung lượng/trùng nội dung và trạng thái chạy lại công việc. Giữ nguyên câu hỏi và vector gốc, tham số công cụ, quyền/phạm vi, ngưỡng và số query tối đa: một query gốc cộng tối đa 3 facet.
- Namespace cache retrieval chuyển v8, giữ các ràng buộc actor/phạm vi/index hiện có. Không biến cache của bản cũ thành bằng chứng đúng ở bản mới.
- Đoạn chính sách broadcast và FAQ bổ sung nhãn “Giới hạn thu hồi thông báo sau công bố”; quy tắc cấm sửa nội dung/hủy/xóa sau công bố không đổi. Nhãn giúp khái niệm người dùng hỏi trùng với dòng bằng chứng; không tạo chức năng thu hồi mới.

[843 kiểm thử trong 24 lớp](evidence/batch-07/v11-tests.json) qua, 0 fail/error/skip, có các bộ định tuyến Phase1/Phase2 và failed-operation trước đây. Kiểm thử context đọc chính file canonical broadcast và xác nhận câu cấm sau công bố còn trong snippet trong ngân sách cũ. Đây là kiểm thử hồi quy, chưa phải bằng chứng model thực tế đã thấy hoặc trả đủ ý. Bộ Node có 24 ca qua; các suite trùng nhau không cộng tổng.

[Review độc lập v11](batch-07-v11-independent-review.md) xác minh 17 hash và không thấy P1/P2 trong phạm vi delta được xem. Review không thay nghiệm thu hành vi hoặc nghiệp vụ.

## Lượt live và điều kiện nghiệm thu

Lượt `20261201T015134Z` dùng lại cùng 12 main và 4 probe của v10, cùng registry Google đã duyệt, Testcontainers riêng và một worker. Không đổi key, không ghi dữ liệu dùng chung hoặc gửi thông báo thật. Main/probe/holdout JSONL không đổi trong bước v11.

Chỉ chấm câu thực sự gửi người dùng. Raw đúng nhưng bị guard loại vẫn không nhận điểm nội dung. Lỗi context phải được đối chiếu với request thực tế, không kết luận đã sửa chỉ vì unit test qua. Kết quả này chưa tự mở gate chạy và chấm toàn bộ current-runtime main/holdout/risk hoặc 1.584 lịch sử còn lại.

Main SHA hiện tại `80fb2aa8c934e111dcc25a1cffe62684875fc0d1f692599ce943d3769fd06bf5`; probe `6c29abea4855d94abed9d59ade99a80f17cb5b80508413bc598ba93bc098cb61`; holdout `8effc06c368291b03f50d16c307b088248e17dcf20170da0e8a9ac983324467a`. Hai oracle dashboard thiếu context và 39 hợp đồng HTTP holdout còn chờ chốt riêng. Lịch sử output/grade, 501 artifact nền và các lỗi cũ được giữ nguyên; chưa có whole-case PASS hoặc human signoff.
