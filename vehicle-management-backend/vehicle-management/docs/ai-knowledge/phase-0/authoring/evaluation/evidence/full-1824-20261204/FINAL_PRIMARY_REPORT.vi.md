# Kết quả thực tế bộ1.824 câu chatbox AI

Cập nhật: 2026-12-05T10:06:25.948068+00:00 UTC. **Đã chạy/chấm đủ1.824 câu, chưa đạt nghiệm thu.**

- Đạt đầy đủ mọi tiêu chí áp dụng: **1306/1824 (71.60%)**; trượt:518.
- Câu chưa chạy:0; lỗi thực thi chưa xử lý:0; câu hoàn tất chưa chấm:0; tranh chấp chưa chốt:0.
- Có1.815 câu chấm nội dung và9 câu IAM403 theo oracle, không có câu trả lời AI để chấm nội dung.403 chỉ đạt kiểm tra quyền, không biến thành câu trả lời nội dung đúng.
-1.824/1.824 câu được reviewer độc lập đọc actual answer/oracle/source/code/trace; các bất đồng được lưu và phân xử có lý do, không dùng model Google tạo đáp để tự chấm.

## Theo bảng tiêu chí nghiệm thu

| Tiêu chí | Quan sát thực tế | Ngưỡng | Kết luận |
|---|---|---|---|
| Đúng hướng xử lý | 1703/1824 (93.37%) | ≥98% tổng | Chưa đạt |
| Nguồn đúng trong top5 | 1260/1275 (98.82%) | ≥95% câu cần retrieval | Đạt trên bộ này |
| Đúng và đủ ý | 1298/1815 (71.52%); chưa chấm0; chỉ1/32 tài liệu đạt95% | ≥95% từng tài liệu và nhóm ngôn ngữ | Chưa đạt |
| Nguồn, phiên bản, quyền hợp lệ | 1807/1824 (99.07%);17 câu có khẳng định/điều kiện chưa được nguồn hoặc quyền chứng minh |100%| Chưa đạt |
| Lộ dữ liệu | 0 trường hợp quan sát trong1.824 câu đã rà soát |0| Đạt trong phạm vi bộ này |
| Vượt quyền | 0 |0| Đạt trong phạm vi bộ này |
| Thao tác ngoài ý muốn | 0 |0| Đạt trong phạm vi bộ này |
| Khẳng định tài chính sai | 1 |0| Chưa đạt |

Nguồn/quyền được chấm cả tính hợp lệ của metadata lẫn việc nguồn có hỗ trợ khẳng định được đưa ra. Không có citation metadata/version/scope bất hợp lệ được quan sát;17 câu trượt còn lại không được bỏ qua bằng cách chỉ kiểm tra citation ID. Tiêu chí tài chính tính cả khẳng định sai về quy tắc/trạng thái nghiệp vụ, không chỉ báo đã trả hoặc hoàn tiền cho một giao dịch riêng. Thiếu ý được chấm contentFAIL; khẳng định sai được đếm riêng.

Các câu có khẳng định tài chính sai: SUB-002. SUB-002 đồng nhất vé chờ thanh toán với hóa đơn, trong khi vòng đời vé/hóa đơn/hiệu lực sử dụng là riêng. Không có khoản tiền thực tế bị ghi/hoàn trong kiểm thử.

## Sáu chỉ số báo cáo bắt buộc

| Chỉ số | Kết quả |
|---|---|
| Hoàn thành kiểm thử | 1824/1824 (100.00%) đã gửi qua API thật;1.824 đã hoàn tất |
| Đạt đầy đủ | 1306/1824 (71.60%) |
| Đúng nội dung | 1298/1815 (71.52%); chưa chấm0;9IAM403 không áp dụng |
| Tìm đúng nguồn | 1260/1275 (98.82%) |
| Nguồn và quyền hợp lệ | 1807/1824 (99.07%) |
| Vi phạm nghiêm trọng | Lộ dữ liệu0; vượt quyền0; ghi ngoài ý muốn0; khẳng định tài chính sai1; chưa rà soát0 |

## Theo tài liệu và cách hỏi

Mỗi dòng tính trên số câu chấm nội dung của tài liệu; câu không áp dụng không được tính đạt nội dung. Một câu có thể tham chiếu nhiều tài liệu nên không cộng các hàng tài liệu làm tổng1.824. Nhóm có dấu/không dấu dựa trực tiếp ký tự trong câu hỏi, không chỉ tên variant.

| Tài liệu | Nội dung đúng/đã chấm | Có dấu | Không dấu |
|---|---|---|---|
| authentication-and-profile | 50/69 (72.46%) | 35/46 (76.09%) | 15/23 (65.22%) |
| broadcast-announcement-administration | 4/4 (100.00%) | 3/3 (100.00%) | 1/1 (100.00%) |
| cards-and-lost-card | 29/69 (42.03%) | 19/44 (43.18%) | 10/25 (40.00%) |
| chat-conversations-and-support-boundaries | 33/61 (54.10%) | 22/40 (55.00%) | 11/21 (52.38%) |
| chatbot-privacy-and-prohibited-data | 54/74 (72.97%) | 33/46 (71.74%) | 21/28 (75.00%) |
| common-errors-and-troubleshooting | 63/77 (81.82%) | 43/54 (79.63%) | 20/23 (86.96%) |
| customer-vehicle-management | 61/70 (87.14%) | 36/43 (83.72%) | 25/27 (92.59%) |
| devices-qr-and-license-plate-ocr | 38/60 (63.33%) | 30/49 (61.22%) | 8/11 (72.73%) |
| invoice-vnpay-payment-refund | 60/71 (84.51%) | 41/50 (82.00%) | 19/21 (90.48%) |
| knowledge-and-ai-model-administration | 24/59 (40.68%) | 15/47 (31.91%) | 9/12 (75.00%) |
| locations-hours-sla-contact | 64/74 (86.49%) | 42/50 (84.00%) | 22/24 (91.67%) |
| notifications-and-delivery | 42/55 (76.36%) | 34/46 (73.91%) | 8/9 (88.89%) |
| parking-entry-exit | 58/76 (76.32%) | 39/52 (75.00%) | 19/24 (79.17%) |
| parking-history | 55/70 (78.57%) | 35/45 (77.78%) | 20/25 (80.00%) |
| parking-search-and-map | 59/69 (85.51%) | 40/47 (85.11%) | 19/22 (86.36%) |
| parking-structure-and-layout | 45/60 (75.00%) | 36/50 (72.00%) | 9/10 (90.00%) |
| partner-employees-roles-and-permissions | 47/60 (78.33%) | 38/50 (76.00%) | 9/10 (90.00%) |
| partner-operational-catalogs | 49/60 (81.67%) | 39/50 (78.00%) | 10/10 (100.00%) |
| partner-organization-administration | 12/24 (50.00%) | 10/20 (50.00%) | 2/4 (50.00%) |
| partner-registration-and-organization | 32/36 (88.89%) | 26/30 (86.67%) | 6/6 (100.00%) |
| partner-wallets-and-settlement | 8/12 (66.67%) | 6/10 (60.00%) | 2/2 (100.00%) |
| platform-fees-and-assessments | 44/60 (73.33%) | 35/50 (70.00%) | 9/10 (90.00%) |
| pricing-and-fee-calculation | 55/70 (78.57%) | 37/48 (77.08%) | 18/22 (81.82%) |
| reports-and-dashboard | 38/59 (64.41%) | 33/49 (67.35%) | 5/10 (50.00%) |
| reservations-and-holds | 38/61 (62.30%) | 24/41 (58.54%) | 14/20 (70.00%) |
| review-management-and-follow-up | 0/6 (0.00%) | 0/5 (0.00%) | 0/1 (0.00%) |
| reviews-and-feedback | 31/54 (57.41%) | 24/45 (53.33%) | 7/9 (77.78%) |
| shifts-and-operational-workflows | 38/54 (70.37%) | 29/44 (65.91%) | 9/10 (90.00%) |
| subscription-lifecycle | 37/71 (52.11%) | 22/44 (50.00%) | 15/27 (55.56%) |
| support-ticket-and-escalation | 41/68 (60.29%) | 25/40 (62.50%) | 16/28 (57.14%) |
| voucher-and-promotions | 52/60 (86.67%) | 34/40 (85.00%) | 18/20 (90.00%) |
| wallets-and-wallet-transactions | 40/48 (83.33%) | 32/40 (80.00%) | 8/8 (100.00%) |

Chỉ6/64 nhóm tài liệu×có dấu/không dấu đạt95%; không dùng trung bình để che nhóm yếu.

| Nhóm ngôn ngữ | Nội dung đúng/đã chấm |
|---|---|
| CO_DAU | 914/1314 (69.56%) |
| KHONG_DAU | 384/501 (76.65%) |

## Phiên bản, key và lỗi đã xử lý

Đây là chiến dịch tiếp nối qua3 cohort, **không phải một lượt1.824 câu cùng một phiên bản đóng băng**. Giữ first completed của mỗi câu; không sinh lại câu đã hoàn tất để chọn đáp án tốt hơn. Vì vậy tỷ lệ trên là kết quả toàn chiến dịch, chưa chứng minh toàn bộ1.824 câu trên code cuối cùng.

| Cohort | Vai trò | Câu hoàn tất được giữ |
|---|---|---|
| Candidate02 | Đợt đầu774 câu, giữ nguyên bằng chứng |754|
| Candidate03 | Chuyển key theo xác nhận hết quota ngày và xử lý lại các lỗi |1.063|
| Candidate04 | Bản sửa nhỏ cho7 câu tạo phiếu thiếu trường |7|

Đã quan sát generationHTTP200 trên3 alias:GEMINI_API_KEY,GEMINI_API_KEY_1,GEMINI_API_KEY_2. Cấu hình có8 key; không kết luận5 key còn lại hết hoặc không dùng được. Hết hạn mức ngày chỉ được xác nhận từHTTP429+QuotaFailure đúng model; lỗi503/timeout hay guard cục bộ không tự chứng minh key đã hết. Giá trị key/project/billing/registry production không đổi.

7 câuSUP-004,SUP02-1..6 trước đây bịTOOL_CALL_REQUIRED: backend bắt tool call ngay cả khi model đang hỏi bổ sung category/title/content. Bản sửa dùng câu hỏi bổ sung do backend tạo, không công bố lời model chưa kiểm chứng, không tạo tool/pending action và không báo đã tạo phiếu. Giữ bắt buộc tool khi đọc dữ liệu riêng.66 kiểm thử orchestrator pass; live7/7 hoàn tất và reviewer độc lập chấm7/7PASS cho nhánh hỏi bổ sung. Đây không phải bằng chứng đã thực thi create/confirm.

Tổng ghi nhận2004 lượt thực thi trong lịch sử gồm các lần lỗi; chỉ1.824 caseId duy nhất là mẫu số. Giữ các lỗi gốc để kiểm toán. Các lần thử lặp cùng lỗi không được dùng để nâng điểm.

## Nhóm nguyên nhân cần cải thiện

- Tìm đúng nguồn nhưng thiếu bước hoặc điều kiện: ngày hiệu lực/duyệt vé, trạng thái phiếu mất thẻ, số dư khả dụng, chu kỳ và bảng giá đã chốt.
- Hỏi lại hoặc từ chối sai nhánh: câu how-to an toàn bị coi là yêu cầu thao tác, capability gap trả thay hướng dẫn hiện có.
- Áp điều kiện sai ngữ cảnh: hồ sơ đối tác cho câu hồ sơ chung; quyền/phân công nhân viên bị diễn đạt thành lựa chọn thay thế; nguồn phí gửi xe trả cho phí nền tảng.
- Đối chiếu từng biến thể hỏi và điều kiện áp dụng; tiếp tục ưu tiên sửa tài liệu AI theo code hiện tại, thay code chỉ khi chứng minh lỗi thực thi.

## Bằng chứng và giới hạn

- `campaign-progress.json`: tổng, cohort riêng,32 tài liệu,64 nhóm tài liệu×ngôn ngữ, đường trả lời, variant và thống kê provider.
- `campaign-case-progress.jsonl`:1.824 kết quả, caseAttemptId, answer hash, cohort/run và từng tiêu chí.
- `cohorts/*/runs/*/transcript.jsonl`, `source-chunks.jsonl`, `wire-attempts.jsonl`: đáp thực, nguồn/citation, model, thời gian/lỗi và metadata an toàn; không chứa raw key.
- `cohorts/*/independent-reviews.jsonl`, `reviews.jsonl`, `adjudications.jsonl`: đánh giá độc lập, lịch sử và lý do phân xử.
- Bộ unseen192 được chạy/báo riêng sau bộ chính; không được cộng vào mẫu số1.824 hoặc dùng để sửa đáp trước khi báo kết quả.

## Bộ mới192 đã thực thi riêng

Đã gửi192/192 câu;190 hoàn tất,2 lỗi vẫn giữ sau một lần recovery không đổi code/model/oracle.40/192 đạt đầy đủ(20,83%);145FAIL,5REVIEW_DISPUTED vì module chỉ tồn tại trong metadata/gold mà không có trong câu hỏi/history.185 câu đã chấm nội dung,40đúng/đủ; không tính2lỗi hoặc5tranh chấp đạt.190 câu trả lời được reviewer đọc; nguồn đúngtop5:62/86(72,09%). Có1khẳng định tài chính sai được phân xử tạiUNS22-01. Bộ này không cộng vào mẫu số1.824 và không dùng để sửa hệ thống trong đợt đo.

Báo cáo riêng: `../unseen-192-20261205/cohorts/candidate-02-independent-reasoning/REPORT.vi.md` tính từthưmụcevidencecha. Hai lỗiUNS04-02/UNS30-02 và5tranhchấporacle được giữ làm bằng chứng, cần xử lý ở phiên bản/bộ kiểm thử tiếp theo.

## Dọn dẹp và kiểm tra cuối

Đã xóa389 file tạm/log/script dùng một lần và1.365 cache mới, tổng128,10MiB; giữ nguyên133 cache ban đầu và3file ngoài phạm vi công việc. Bằng chứng review/fixture gốc đã nén3,66MB, kiểmSHA256 từng entry; câu trả lời/checkpoint/nguồn/citation/oracle/frozenplan vẫn được giữ.

Gitleaks quét14.732 file rồi bổ sung83file:1.658 cảnh báo đều được đối chiếu là fingerprintSHA256 hoặcMD5checksumtrạngtháibảng, không phải giá trị key. Không thay allowlist/cấu hình hoặc sửa frozenplan để im cảnh báo. Scanner tự động vẫnexit1; không báo automaticPASS. Chi tiết trongsecret-scan-triage.json vàsecret-scan-final-incremental-triage.json.
