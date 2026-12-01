# Batch 7 — delta review hai sửa withdrawal

Review source lúc 2026-11-30T09:10:23.997Z, nối tiếp snapshot09:08:28Z bằng artifact mới; không sửa báo cáo cũ. Chưa mở hoặc poll cohort batch-07-20261130T090838Z đang chạy.

Đã xác nhận đóng **ở source**:

- **FV6-02:** cả positive/negative bắt HTTP200, diagnostic trống hoặc INSUFFICIENT_EVIDENCE, retrievalMethod HYBRID và activeIndexVersionId hợp lệ. Negative và control không bị ảnh hưởng phải dùng cùng index với positive ban đầu. Sau withdrawal, tài liệu reports-and-dashboard khác vẫn phải được truy hồi. Lỗi vận hành với results rỗng không còn đủ để qua điều kiện này.
- **FV6-03:** restoreWithdrawalControl chạy trước khi quay lại flow sinh câu trả lời. Nó khôi phục và so sánh đúng5 field đã chụp: status, effective_from, effective_to, reviewed_at, reviewed_by; close() giữ đường restore dự phòng khi bước trước ném lỗi. Đây không phải khẳng định khôi phục mọi cột hoặc cache bên ngoài.

Không thấy blocker mới trong hai phần code thay đổi này. Hash main hiện khớp ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Hash code, vị trí và giới hạn ở [JSON](evidence/batch-07/withdrawal-proof-delta-review.json).

Không compile/live/DB, không sửa Java/main/source/holdout. Chờ root báo cohort hoàn tất trước review14 output/captures. Chưa có runtime, whole-case hoặc human acceptance.
