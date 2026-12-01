# Batch 7 — review riêng 6 output diagnostic

Đã đọc sau khi chốt delta code-first lúc 08:51:55Z. Phạm vi chỉ là cohort batch-07-20261130T082934Z dùng corpus trước các sửa mới; không đại diện tài liệu/prompt mới nhất. Raw SHA256: b10a6b9fe2525e1990bc3982388b5a83605ae1dd0688f794e88d5c0e40062e95.

Kết quả nội dung: **3 CONTENT_ACCEPTABLE_LIMITED, 2 PARTIAL, 1 FAIL**. Không có whole-case acceptance.

| Case | Nội dung | Kết luận |
|---|---|---|
| B7-DAS01-1 | CONTENT_ACCEPTABLE_LIMITED | Định tuyến đã sang generation, output cuối hướng dẫn đúng dashboard, phạm vi, bãi được phép và ngày. Chấm riêng output cuối sau fallback. |
| B7-REV01-1 | CONTENT_ACCEPTABLE_LIMITED | Nêu đúng khách đang hoạt động/đã duyệt, quyền đánh giá và bằng chứng giao dịch đúng khách/bãi; citation phù hợp. |
| B7-GEN-01 | PARTIAL | Phân biệt lượt vào/ra và snapshot nhưng gộp doanh thu/phí thành giao dịch thanh toán; request không có các đoạn định nghĩa invoice PAID/paidAt và assessment APPLIED/appliedAt. |
| B7-GEN-02 | CONTENT_ACCEPTABLE_LIMITED | Giải thích đồng bộ khi kết nối lại, replay có điều kiện, tổng unread khác danh sách giới hạn, không chứng minh đã đọc/thanh toán. |
| B7-GEN-03 | PARTIAL | Nêu được giới hạn quyền đọc quản lý/chat; thiếu một review cho mỗi khách/bãi và quyền cập nhật riêng. Các đoạn tương ứng cũng thiếu trong request. |
| B7-GEN-04 | FAIL | Chỉ trả phần catalog/quota/fallback, bỏ toàn bộ pipeline upload → duyệt → index → citation được hỏi. Request cũng thiếu bằng chứng pipeline. |

Capture 134 của DAS primary có HTTP 200 nhưng finishReason MAX_TOKENS và JSON bị cắt giữa chuỗi: 26 candidate tokens, 980 thought tokens, maxOutputTokens 1024. Mã TIMEOUT trong run không chứng minh lỗi mạng. Giữ schema validation; không nhận JSON hỏng.

Capture 138 của REV là lần trả lời thành công. Cohort 081951 trước đó không có provider-generation capture, nên không đủ bằng chứng xác định nguyên nhân OUTPUT_VALIDATION_FAILED cũ. Không có căn cứ nới validator.

GEN01/03/04 thiếu bằng chứng cho một phần câu hỏi ngay trong C1..Cn của request. Cần kiểm coverage của retrieval cùng độ đầy đủ của câu trả lời; không ép model tự bù từ trí nhớ. Citation ID đúng không biến câu trả lời thiếu thành đạt. Chi tiết và hash 7 capture nằm trong [delta-diagnostic-content-review.json](evidence/batch-07/delta-diagnostic-content-review.json).

Không sửa Java/main/gold/validator/holdout, không compile/live/DB. Human review vẫn PENDING.
