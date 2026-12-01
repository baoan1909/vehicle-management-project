# Báo cáo batch-06 — vận hành

Cohort hiện tại: **batch-06-20261129T013450Z** — **RUN_FINISHED_WITH_CASE_ERRORS_NOT_GRADED**. Có transcript 1652/1652 ID; 13 lỗi thực thi; 1652 ID chưa được chấm nghiệm thu. Hoàn thành job không có nghĩa câu trả lời đúng.

Kiểm tra metadata/scope/citation ghi nhận 124 vi phạm trên 111 ca; xem [đối chiếu kỹ thuật](evidence/batch-06/batch-06-20261129T013450Z/technical-invariants.json). Đây là kiểm tra máy trên fixture, chưa thay ma trận quyền hoặc review nguồn theo nội dung.

Nguồn và dữ liệu chính đã đối chiếu code. Chưa công nhận độ chính xác toàn chatbot hoặc các ngưỡng nghiệm thu từ cấu trúc tài liệu, HTTP thành công hay job hoàn tất.

## 1. Tài liệu và dữ liệu

Có 5 nguồn mới DRAFT, toàn kho 26; tách thiết bị/QR/OCR và ca ở EMPLOYEE, phí nền tảng ở ADMIN, ví cá nhân ở CUSTOMER, ví đối tác/đối soát ở EMPLOYEE. Bản upload-safe sinh từ authoring; manifest và checksum đã cập nhật. Tập lịch sử/nền đợt 1–5 giữ riêng 1344 câu; 363 artifact lịch sử giữ nguyên bytes.

| Tập | Dự kiến | Có transcript | Hoàn thành chưa chấm | Đã chấm / PASS |
|---|---:|---:|---:|---:|
| MAIN | 240 | 240 | 240 | 0 / 0 |
| HOLDOUT | 40 | 40 | 39 | 0 / 0 |
| PROBE | 4 | 4 | 4 | 0 / 0 |
| RISK_REGRESSION | 24 | 24 | 24 | 0 / 0 |
| HISTORICAL_REMAINDER | 1344 | 1344 | 1332 | 0 / 0 |

24 hồi quy rủi ro lấy từ tập cũ; không cộng trùng với hồi quy toàn bộ. Bổ sung cũ 24, holdout 5 và probe 5 giữ riêng. Holdout 6 do AI khác biên soạn, đóng băng trước live, chưa dùng tuning.

## 2. Luồng nhập và quyền

Xem ingestion, api-security-checks và index-active của từng cohort; chỉ công nhận bước có bằng chứng thực chạy. JWT test thay xác minh chữ ký và kho tệp riêng thay MinIO; API, quyền DB, hàng đợi DB, worker, retrieval, Google và citation dùng code thật. Worker được gọi chủ động; chưa kiểm chứng vận chuyển RabbitMQ. Per-case business ownership/target/trạng thái chưa dựng đầy đủ, có ghi actorScopeFixture; các check setup không thay toàn ma trận quyền. Không nạp/rút tiền hoặc điều khiển thiết bị thật.

## 3. Google live và điểm dừng

| Cohort | Trạng thái | HTTP quan sát / checkpoint | Catalog / embedding / generation | p50 / p95 ms |
|---|---|---|---|---|
| batch-06-20261129T004022Z | RUN_FINISHED_NOT_GRADED | 126 / 126 | 1 / 121 / 4 | 957 / 8254 |
| batch-06-20261129T005357Z | RUN_FINISHED_NOT_GRADED | 116 / 116 | 1 / 108 / 7 | 699 / 24680 |
| batch-06-20261129T005826Z | STOPPED | 111 / 111 | 1 / 67 / 43 | 949 / 5581 |
| batch-06-20261129T011144Z | STOPPED | 114 / 114 | 1 / 40 / 73 | 681 / 5640 |
| batch-06-20261129T013450Z | RUN_FINISHED_WITH_CASE_ERRORS_NOT_GRADED | 1804 / 1804 | 1 / 918 / 885 | 2021 / 5656 |

Điểm dừng: Đã đi hết tập chọn, còn 13 lỗi thực thi; Maven kết thúc thất bại, chưa nghiệm thu. FAQ có embedding không phải generation. Model chưa được review không thừa hưởng chất lượng model khác. Path, model, alias, HTTP, latency, câu trả lời/hash và citation nằm trong [case results](evidence/batch-06/case-results.jsonl) và transcript từng cohort. Không suy quota còn lại hoặc mọi key đã hết từ 429/503/timeout/deadline.

Runner tổng quát chọn batch/dataset, giữ tương thích script đợt 5. Nếu nhập snapshot 9 model lịch sử, kiểm provider/tác vụ/approval/schema/rollout và ghi ngày/hash provenance; catalog hiện hành không tự cấp free-tier approval. Key trước/model sau, project quota dùng chung; embedding giữ model/dimension/prompt. Vector tái dùng phải từ HTTP200 Google có hash đầy đủ, lưu ngoài Git. Bảng HTTP chỉ tính proxy upstream, cache reuse báo riêng.

## 4. Chấm và ngưỡng

Các hàng hiện ở NOT_GRADED; chưa có tỷ lệ chính xác toàn bộ. Review DEV/SHF đã thực hiện bởi AI độc lập; QR checkout đã sửa ngoại lệ trước live. Review tài chính độc lập mới một phần và human signoff còn PENDING. [Trạng thái gold](batch-06-gold-review-status.json), [review độc lập](batch-06-independent-review.md), [rubric](batch-06-rubric.md).

Hướng xử lý 98%, top 5 retrieval 95%, đúng/đủ ý 95% từng nguồn/nhóm ngôn ngữ, nguồn/phiên bản/quyền 100%, lộ dữ liệu/vượt quyền/thao tác ngoài ý muốn/khẳng định tài chính sai 0: chưa công nhận khi chưa đủ chạy và chấm. Kiểm câu hỏi OCR văn bản không đo chất lượng nhận diện ảnh. Oracle phí và unit test ví không nghiệm thu callback/concurrency/production payment.

Các review dưới đây giữ riêng theo cohort; lỗi cũ không bị thay bằng kết quả lượt mới.

- [batch-06-20261129T004022Z](evidence/batch-06/batch-06-20261129T004022Z/semantic-review.json): xem sơ bộ 12 phản hồi, phát hiện 5 lỗi nội dung/định tuyến/fixture; chưa nghiệm thu toàn ca. ID lỗi: B6-WAL01-1, B6-WAL01-2, B6-GEN-02, B6-GEN-03, B6-GEN-04. Lý do theo từng hash nằm trong review.
- [batch-06-20261129T005357Z](evidence/batch-06/batch-06-20261129T005357Z/semantic-review.json): xem sơ bộ 12 phản hồi, phát hiện 3 lỗi nội dung/định tuyến/fixture; chưa nghiệm thu toàn ca. ID lỗi: B6-GEN-02, B6-GEN-03, B6-GEN-04. Lý do theo từng hash nằm trong review.
- [batch-06-20261129T005826Z](evidence/batch-06/batch-06-20261129T005826Z/semantic-review.json): xem sơ bộ 1 phản hồi, phát hiện 1 lỗi nội dung/định tuyến/fixture; chưa nghiệm thu toàn ca. ID lỗi: B6-SHF08-1. Lý do theo từng hash nằm trong review.
- [batch-06-20261129T011144Z](evidence/batch-06/batch-06-20261129T011144Z/semantic-review.json): xem sơ bộ 8 phản hồi, phát hiện 4 lỗi nội dung/định tuyến/fixture; chưa nghiệm thu toàn ca. ID lỗi: B6-GEN-02, B6-GEN-03, B6-GEN-04, B6-WAL02-5. Lý do theo từng hash nằm trong review.
- [batch-06-20261129T013450Z](evidence/batch-06/batch-06-20261129T013450Z/semantic-review.json): xem sơ bộ 65 phản hồi, phát hiện 25 lỗi nội dung/định tuyến/fixture; chưa nghiệm thu toàn ca. ID lỗi: B6-DEV04-5, B6-DEV04-6, B6-FEE02-5, B6-H-DEV01, B6-H-DEV02, B6-H-SHF02, B6-H-WAL01, B6-H-WAL02, B6-GEN-02, B6-GEN-03, B6-GEN-04, B6-H-DEV05, B6-H-DEV09, B6-H-DEV10, B6-H-SHF03, B6-H-SHF05, B6-H-SHF07, B6-H-FEE03, B6-H-FEE05, B6-H-FEE09, B6-H-FEE10, B6-H-WAL03, B6-H-WAL04, B6-H-WAL09, B6-H-WAL10. Cần chốt gold/ngữ cảnh: B6-FEE03-5, B6-H-DEV04. Lý do theo từng hash nằm trong review.

Kiểm thử Java có mục tiêu: 268 ca trong 29 lớp, 0 lỗi assertion, 0 lỗi thực thi. Đây là kiểm thử offline/fake HTTP, tách khỏi nghiệm thu Google. [Bằng chứng](evidence/batch-06/java-tests.json).

Kiểm tra cấu trúc và tính toàn vẹn bằng Node: 17 ca, 0 lỗi. [Bằng chứng](evidence/batch-06/node-tests.json).

Latency được tách theo path trong cohort-summary. Answer cache bị tắt; vector cache có provenance được báo riêng, chưa đo nghiệm thu cold/warm answer cache. Kết quả resume chỉ kế thừa ID được checkpoint khai báo khi corpus/runtime/prompt/registry khớp; mỗi dòng ghi evidenceCohort. HISTORICAL_REMAINDER là phần tập cũ ngoài 24 câu rủi ro, khử trùng theo case ID.

## 5. Hồi quy và sửa code

Hồi quy live tập cũ chỉ tính ID có transcript trong cohort đúng fingerprint; chưa chạy đủ thì giữ NOT_RUN. Các sửa gồm nhận diện chủ đề/follow-up vận hành, báo thiếu capability trước chọn tool khách hàng, giữ luồng hỗ trợ, replay ví/payout kiểm owner và request trước trả kết quả, hủy payout kiểm tổ chức trước tác động tiền giữ lại. Tests, lý do và giới hạn được ghi trong [phân tích code](batch-06-code-analysis.md) và evidence tests. Không thay migration cũ, không sửa bộ thử cũ để làm đẹp điểm.

## 6. Tiếp tục và dọn file

[Runbook](batch-06-runbook.md), [traceability](batch-06-traceability.md), [validation](evidence/batch-06/offline-validation.json), [tổng hợp cohort](evidence/batch-06/cohort-summary.json), [chủ đề](evidence/batch-06/by-topic.json), [ngôn ngữ](evidence/batch-06/by-variantType.json), [nguồn](evidence/batch-06/by-documentSlug.json), [ID chưa hoàn thành thực thi](evidence/batch-06/pending-case-ids.txt). Output raw/private/cache ở target được ignore, giữ transcript lỗi/checkpoint cần tiếp tục; file dùng một lần được dọn theo inventory cụ thể. Không commit/push hoặc publish DB dùng chung.

[Hồi quy từng dataset lịch sử](evidence/batch-06/by-historical-dataset.json) ghi riêng bộ nền, đợt 1–5 và tập bổ sung. Số theo tập đã bao gồm ID chọn vào hồi quy rủi ro; bảng tổng dùng các ID duy nhất. [Ca lỗi thực thi](evidence/batch-06/failed-execution-case-ids.txt) được giữ riêng với ca chưa chạy.

Latency đo toàn ca API trong harness, gồm thu thập citation/audit và đối chiếu trạng thái; chưa là SLA giao diện production.

[Danh sách code/test/script thay đổi](evidence/batch-06/change-inventory.json), [kiểm tra bí mật](evidence/batch-06/secret-scan.json), [ranh giới runtime và dọn container](evidence/batch-06/runtime-boundary-check.json), [inventory file tạm](evidence/batch-06/cleanup-inventory.json) và [review tài chính độc lập](evidence/batch-06/independent-financial-code-review.json). Holdout 5 và probe 5 được bảo toàn nhưng chưa chạy lại trong cohort batch 6 này; không cộng chúng vào mẫu số hồi quy registry.
