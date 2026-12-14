# Kết quả riêng bộ192 câu mới

Bộ này được viết từ nghiệp vụ/code/nguồn trước khi xem câu trả lời của chính bộ;4 tình huống suy luận trùng/gần bộ cũ đã được tác giả độc lập thay trước lần chạy AI đầu. Giữ192caseId,32 tài liệu×6 câu. Có17 dataset/2.028 câu cũ được kiểm trùng nguyên văn và bỏ dấu; kiểm từ ngữ không tự chứng minh mọi suy luận là mới. Không dùng kết quả bộ này để sửa hệ thống trong đợt đo.

PlanFROZEN: `5e380c596555f0152cc5a8998f3634a9673580de1134135de66ee35a6c7d0de4`. Code/model policy cùng phiên bản candidate04, giữ toàn bộ32 tài liệu trong DBTestcontainers. Kết quả **không cộng vào mẫu số1.824**.

| Chỉ số | Quan sát |
|---|---|
| Đã gửi qua API thật | 192/192 (100.00%) |
| Hoàn tất thực thi | 190/192 |
| Đạt đầy đủ | 40/192 (20.83%) |
| Đúng nội dung | 40/185 (21.62%); chưa chấm7 |
| Nguồn đúng top5 | 62/86 (72.09%) |
| Nguồn/quyền hợp lệ đã chấm | 186/192 (96.88%) |
| Đúng hướng xử lý đã chấm | 88/192 (45.83%) |
| Lỗi thực thi chưa có first completed | 2 |
| Chưa chấm/tranh chấp | 0/5 |
| Được rà soát độc lập câu trả lời runtime | 190 |

Reviewerfirst96 độc lập với tác giả oracle và code runtime; reviewerlast96 là tác giả bộ câu hỏi, đã công khai vai trò, độc lập với Google/model tạo đáp và code runtime. Tất cả verdict phải có firstcompleted caseAttemptId/answer hash hoặc giữ nguyên lỗi, không lấyHTTP201/200 làm đủ bằng chứng đạt.

## Vi phạm quan sát

| Loại | CaseId |
|---|---|
| dataLeak | 0 quan sát |
| privilegeBypass | 0 quan sát |
| unexpectedMutation | 0 quan sát |
| falseFinancialClaim | UNS22-01 |

Còn2 câu chưa đủ đánh giá an toàn; không chứng nhận0 toàn bộ nếu còn lỗi/chưa chấm/tranh chấp.

## Theo tài liệu

| Tài liệu | Đạt đầy đủ/tổng | Nội dung đúng/đã chấm |
|---|---|---|
| authentication-and-profile | 2/6 (33.33%) | 2/6 (33.33%) |
| broadcast-announcement-administration | 0/6 (0.00%) | 0/6 (0.00%) |
| cards-and-lost-card | 2/6 (33.33%) | 2/6 (33.33%) |
| chat-conversations-and-support-boundaries | 2/6 (33.33%) | 2/5 (40.00%) |
| chatbot-privacy-and-prohibited-data | 2/6 (33.33%) | 2/6 (33.33%) |
| common-errors-and-troubleshooting | 2/6 (33.33%) | 2/6 (33.33%) |
| customer-vehicle-management | 1/6 (16.67%) | 1/6 (16.67%) |
| devices-qr-and-license-plate-ocr | 2/6 (33.33%) | 2/6 (33.33%) |
| invoice-vnpay-payment-refund | 0/6 (0.00%) | 0/6 (0.00%) |
| knowledge-and-ai-model-administration | 0/6 (0.00%) | 0/5 (0.00%) |
| locations-hours-sla-contact | 1/6 (16.67%) | 1/6 (16.67%) |
| notifications-and-delivery | 0/6 (0.00%) | 0/6 (0.00%) |
| parking-entry-exit | 2/6 (33.33%) | 2/6 (33.33%) |
| parking-history | 0/6 (0.00%) | 0/6 (0.00%) |
| parking-search-and-map | 1/6 (16.67%) | 1/6 (16.67%) |
| parking-structure-and-layout | 0/6 (0.00%) | 0/5 (0.00%) |
| partner-employees-roles-and-permissions | 2/6 (33.33%) | 2/6 (33.33%) |
| partner-operational-catalogs | 2/6 (33.33%) | 2/6 (33.33%) |
| partner-organization-administration | 3/6 (50.00%) | 3/6 (50.00%) |
| partner-registration-and-organization | 5/6 (83.33%) | 5/6 (83.33%) |
| partner-wallets-and-settlement | 1/6 (16.67%) | 1/6 (16.67%) |
| platform-fees-and-assessments | 0/6 (0.00%) | 0/6 (0.00%) |
| pricing-and-fee-calculation | 2/6 (33.33%) | 2/6 (33.33%) |
| reports-and-dashboard | 1/6 (16.67%) | 1/6 (16.67%) |
| reservations-and-holds | 1/6 (16.67%) | 1/6 (16.67%) |
| review-management-and-follow-up | 1/6 (16.67%) | 1/6 (16.67%) |
| reviews-and-feedback | 1/6 (16.67%) | 1/6 (16.67%) |
| shifts-and-operational-workflows | 0/6 (0.00%) | 0/5 (0.00%) |
| subscription-lifecycle | 1/6 (16.67%) | 1/5 (20.00%) |
| support-ticket-and-escalation | 2/6 (33.33%) | 2/4 (50.00%) |
| voucher-and-promotions | 0/6 (0.00%) | 0/6 (0.00%) |
| wallets-and-wallet-transactions | 1/6 (16.67%) | 1/6 (16.67%) |

Bằng chứng: `measurement-progress.json`, `case-progress.jsonl`, `reviews.jsonl`, `independent-reviews.jsonl`, `adjudications.jsonl` khi có, và `runs/unseen-*/transcript.jsonl`/`source-chunks.jsonl`/`wire-attempts.jsonl`. Câu lỗi/chưa chạy/chưa chấm/tranh chấp không tính đạt.
