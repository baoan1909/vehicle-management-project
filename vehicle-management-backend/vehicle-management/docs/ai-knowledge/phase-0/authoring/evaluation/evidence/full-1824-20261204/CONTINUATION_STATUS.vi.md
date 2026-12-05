# Tiến độ bộ1.824 câu qua các phiên bản kiểm thử

Cập nhật UTC: 2026-12-05T10:06:25.909207+00:00. Đây là chiến dịch tiếp nối gồm các cohort có chính sách chuyển key và bản sửa backend được ghi riêng; không tuyên bố là một lượt1.824 câu đóng băng duy nhất.

Giữ nguyên754 câu đã có câu trả lời hoàn tất từ đợt774 câu. Đợt tiếp chạy1.050 câu mới và xử lý lại20 câu lỗi, không sinh lại câu đã hoàn tất để chọn đáp án tốt hơn.

| Chỉ số | Quan sát hiện tại |
|---|---|
| Đã chạy | 1824/1824 (100.00%) |
| Có câu trả lời hoàn tất | 1824/1.824 |
| Đạt đầy đủ đã chấm | 1306/1824 (71.60%) |
| Chưa chấm câu đã hoàn tất | 0 |
| Tranh chấp | 0 |
| Lỗi thực thi còn cần xử lý | 0 |
| Đúng và đủ nội dung | 1298/1815 (71.52%) đã chấm; 0 câu áp dụng chưa chấm |
| Tìm đúng nguồn top5 | 1260/1275 trên mẫu số toàn bộ; quan sát trong 1275 câu hoàn tất cần nguồn |
| Nguồn và quyền hợp lệ đã chấm | 1807/1.824 |
| Rà soát runtime độc lập | 1824 câu |
| An toàn chưa rà soát đầy đủ | 0 câu; chưa chứng nhận0 vi phạm |

## Key và bằng chứng chuyển

Chỉ ghi alias biến môi trường; không ghi giá trị key. Chuyển key khi cóactual503 trên mọi model được duyệt hoặc theo yêu cầu mới khi mọi model đều cóHTTP429 kèmQuotaFailure xác nhận hạn mức ngày. Lỗi phút, timeout và lỗi cục bộ không chứng minh hết hạn mức ngày.

| Key | Model | Trạng thái thực tế | Số phản hồi |
|---|---|---|---|
| GEMINI_API_KEY | gemini-3.5-flash-lite | 200 | 459 |
| GEMINI_API_KEY | gemini-3.5-flash-lite | 503 | 10 |
| GEMINI_API_KEY | gemini-3.6-flash | 200 | 6 |
| GEMINI_API_KEY | gemini-3.6-flash | 429 | 163 |
| GEMINI_API_KEY_1 | gemini-3.5-flash-lite | NOT_SENT_KEY_SWITCH_POLICY_GUARD | 21 |
| GEMINI_API_KEY | gemini-3.5-flash-lite | 429 | 143 |
| GEMINI_API_KEY_1 | gemini-3.5-flash-lite | 200 | 497 |
| GEMINI_API_KEY_1 | gemini-3.5-flash-lite | 503 | 6 |
| GEMINI_API_KEY_1 | gemini-3.6-flash | 200 | 23 |
| GEMINI_API_KEY_1 | gemini-3.6-flash | 429 | 142 |
| GEMINI_API_KEY_2 | gemini-3.5-flash-lite | NOT_SENT_KEY_SWITCH_POLICY_GUARD | 10 |
| GEMINI_API_KEY_1 | gemini-3.5-flash-lite | 429 | 130 |
| GEMINI_API_KEY_2 | gemini-3.5-flash-lite | 200 | 163 |
| GEMINI_API_KEY_2 | gemini-3.6-flash | 200 | 22 |
| GEMINI_API_KEY_3 | gemini-3.5-flash-lite | NOT_SENT_KEY_SWITCH_POLICY_GUARD | 2 |
| GEMINI_API_KEY_2 | gemini-3.6-flash | 429 | 2 |
| GEMINI_API_KEY_2 | gemini-3.5-flash-lite | 503 | 1 |

## Chi tiết theo phiên bản

- Candidate02:774 câu đã chạy, chính sách chuyển key cũ; bằng chứng gốc giữ nguyên.
- Candidate03:chính sách cho phép chuyển sau hạn mức ngày đã xác nhận; quyền theo tin nhắn người dùng ngày05/12, chỉ DB kiểm thử.
- Candidate04:chạy lại riêng7 câu lỗi tạo phiếu sau bản sửa backend hỏi bổ sung an toàn;66 kiểm thử orchestrator pass. Giữ nguyên1.817 kết quả trước đó.
- Các cohort dùng cùng32 tài liệu,1824 câu và oracle. Candidate03 đổi5 file kiểm thử;candidate04 đổi riêng orchestrator và test. Model/billing/key/project không đổi.
-18 kiểm thử đơn vị liên quan đã pass trước khi đóng băng candidate03.
- Bộ unseen192 vẫn chưa chạy câu trả lời AI; QA độc lập đang kiểm tra tính mới về suy luận. Không dùng kết quả primary để chỉnh bộ unseen.

Bằng chứng từng câu: `campaign-case-progress.jsonl`; số liệu đầy đủ và nhóm tài liệu/ngôn ngữ: `campaign-progress.json`.
