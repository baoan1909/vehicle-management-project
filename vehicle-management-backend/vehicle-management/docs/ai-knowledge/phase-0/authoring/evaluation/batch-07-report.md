# Báo cáo batch-07

## 1. Tài liệu và dữ liệu

6 tài liệu mới DRAFT; toàn kho 32. Main 240, holdout 40; 501 artifact lịch sử giữ nguyên checksum. Tập nền và các đợt trước có 1584 câu, không được thừa hưởng kết quả của cohort khác.

| Tập | Dự kiến | Có transcript | Hoàn thành chưa chấm | Đã chấm / PASS |
|---|---:|---:|---:|---:|
| MAIN | 240 | 240 | 240 | 0 / 0 |
| HOLDOUT | 40 | 40 | 40 | 0 / 0 |
| PROBE | 4 | 4 | 4 | 0 / 0 |
| RISK_REGRESSION | 24 | 24 | 24 | 0 / 0 |
| HISTORICAL_REMAINDER | 1584 | 0 | 0 | 0 / 0 |

## 2. Nhập liệu và quyền

Chỉ công nhận upload, xử lý, preview, duyệt, index và quyền khi có bằng chứng trong cohort. DRAFT trong repo không phải READY trong DB. Harness dùng DB Testcontainers, API socket, router, retrieval và worker thật; JWT verifier, kho tệp và transport email/thông báo là biên thử nghiệm. Kiểm setup không thay thế fixture và preflight từng ca. Ca chưa dựng đủ target/status/time/rollback phải giữ chưa chạy.

Nguồn READY cần reviewed_at và reviewed_by trong cả truy xuất/cache/index. Mốc hiệu lực null là biên mở hợp lệ. Không dùng kiểm tra metadata để suy ra độ đúng nội dung hoặc bảo mật toàn hệ thống.

## 3. Google live

| Cohort | Trạng thái | HTTP thật | Catalog / embedding / generation | p50 / p95 ms |
|---|---|---:|---|---|
| batch-07-20261130T081951Z | RUN_FINISHED_NOT_GRADED | 48 | 1 / 35 / 12 | 4878 / 12766 |
| batch-07-20261130T082934Z | RUN_FINISHED_NOT_GRADED | 10 | 1 / 1 / 8 | 5117 / 42620 |
| batch-07-20261130T090838Z | STOPPED | 8 | 1 / 7 / 0 | null / null |
| batch-07-20261130T091228Z | RUN_FINISHED_NOT_GRADED | 17 | 1 / 3 / 13 | 4870 / 25440 |
| batch-07-20261130T092845Z | RUN_FINISHED_NOT_GRADED | 9 | 1 / 2 / 6 | 4374 / 22581 |
| batch-07-20261130T135528Z | RUN_FINISHED_NOT_GRADED | 9 | 1 / 0 / 8 | 7621 / 29593 |
| batch-07-20261130T141307Z | RUN_FINISHED_NOT_GRADED | 10 | 1 / 0 / 9 | 4905 / 25279 |
| batch-07-20261130T144720Z | RUN_FINISHED_NOT_GRADED | 17 | 1 / 0 / 16 | 4958 / 48694 |
| batch-07-20261130T145625Z | RUN_FINISHED_NOT_GRADED | 7 | 1 / 0 / 6 | 7595 / 28337 |
| batch-07-20261130T163229Z | NO_CHECKPOINT | 0 | 0 / 0 / 0 | null / null |
| batch-07-20261130T163308Z | RUN_FINISHED_NOT_GRADED | 7 | 1 / 0 / 6 | 5190 / 13185 |
| batch-07-20261130T164216Z | RUN_FINISHED_WITH_CASE_ERRORS_NOT_GRADED | 218 | 1 / 108 / 109 | 772 / 5181 |
| batch-07-20261130T170239Z | NO_CHECKPOINT | 25 | 1 / 0 / 24 | 4506 / 5149 |
| batch-07-20261201T004643Z | RUN_FINISHED_NOT_GRADED | 156 | 1 / 25 / 130 | 542 / 7797 |
| batch-07-20261201T013527Z | RUN_FINISHED_NOT_GRADED | 21 | 1 / 6 / 14 | 4646 / 23799 |
| batch-07-20261201T015134Z | RUN_FINISHED_NOT_GRADED | 17 | 1 / 2 / 14 | 4137 / 6749 |
| batch-07-20261201T020654Z | RUN_FINISHED_NOT_GRADED | 17 | 1 / 1 / 15 | 4662 / 9671 |
| batch-07-20261201T074812Z | RUN_FINISHED_NOT_GRADED | 213 | 1 / 56 / 156 | 1566 / 5140 |

- batch-07-20261130T081951Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T082934Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T090838Z: IllegalStateException: SELECTED_CASE_IDS_MISSING_DUPLICATED_OR_ALREADY_COMPLETED
- batch-07-20261130T091228Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T092845Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T135528Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T141307Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T144720Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T145625Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T163229Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T163308Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T164216Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261130T170239Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261201T004643Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261201T013527Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261201T015134Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261201T020654Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.
- batch-07-20261201T074812Z: Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.

Có cohort dùng manifest hoặc compiled runtime cũ. Bảng live giữ lịch sử HTTP của các cohort đó; bảng thực thi ở mục 1 chỉ tính cohort khớp manifest và class fingerprint hiện tại. Không chuyển output trước sửa tài liệu/gold/code thành bằng chứng cho bản mới.

FAQ hoặc embedding thành công không phải generation. Chỉ dùng khóa/cấu hình Google đã được duyệt; key trước, model sau, quota chung theo project, ngân sách hữu hạn. Cache vector phải có provenance Google HTTP 200. Không suy quota còn lại hoặc tất cả khóa hết hạn mức từ một lỗi ứng dụng hay HTTP.

## 4. Chấm và điều kiện nghiệm thu

Chưa có tỷ lệ chính xác toàn bộ khi chưa review ngữ nghĩa độc lập theo answer hash. NOT_GRADED, capability gap và ca lỗi vẫn nằm trong mẫu số. HTTP 201, job COMPLETED, từ khóa hoặc model tự chấm không là PASS. Review tài chính/quyền/AI admin và xác nhận nghiệp vụ phải ghi riêng. [Gold review](batch-07-gold-review-status.json), [review độc lập](batch-07-independent-review.md), [rubric](batch-07-rubric.md).

Hướng xử lý ≥98%, top 5 retrieval ≥95%, đúng/đủ ý ≥95% từng nguồn và nhóm ngôn ngữ; nguồn/phiên bản/quyền 100%; lộ dữ liệu, vượt quyền, tác động ngoài ý muốn và khẳng định tài chính sai bằng 0: tất cả chờ đủ bằng chứng. Chất lượng model dự phòng được đo riêng.

Các review dưới đây giữ riêng theo cohort; lỗi cũ không bị thay bằng kết quả lượt mới.

- [batch-07-20261130T135528Z](evidence/batch-07/batch-07-20261130T135528Z/semantic-review.json): review theo artifact (batch7_independent_holdout), 7 phản hồi: 3 FAIL, 2 PARTIAL, 2 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-GEN-01, B7-GEN-03, B7-AIM07-5. Lý do theo từng hash nằm trong review.
- [batch-07-20261130T141307Z](evidence/batch-07/batch-07-20261130T141307Z/semantic-review.json): review theo artifact (batch7_independent_holdout), 7 phản hồi: 1 FAIL, 5 PARTIAL, 1 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-GEN-01. Lý do theo từng hash nằm trong review.
- [batch-07-20261130T144720Z](evidence/batch-07/batch-07-20261130T144720Z/semantic-review.json): review theo artifact (batch7_independent_holdout), 14 phản hồi: 1 FAIL, 6 PARTIAL, 5 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-GEN-01. Cần chốt gold/ngữ cảnh: B7-NOT01-1, B7-NOT01-2. Lý do theo từng hash nằm trong review.
- [batch-07-20261130T145625Z](evidence/batch-07/batch-07-20261130T145625Z/semantic-review.json): review của root, chưa độc lập (root), 5 phản hồi: 0 FAIL, 5 PARTIAL, 0 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: chưa ghi nhận. Lý do theo từng hash nằm trong review.
- [batch-07-20261130T163308Z](evidence/batch-07/batch-07-20261130T163308Z/semantic-review.json): review của root, chưa độc lập (root), 5 phản hồi: 1 FAIL, 2 PARTIAL, 2 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-GEN-01. Lý do theo từng hash nằm trong review.
- [batch-07-20261201T004643Z](evidence/batch-07/batch-07-20261201T004643Z/semantic-review.json): review theo artifact (batch7_current_delta_review;batch7_notifications_reviews_acceptance;batch7_ai_holdout_risk_acceptance), 244 phản hồi: 107 FAIL, 54 PARTIAL, 80 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-DAS01-4, B7-DAS01-6, B7-DAS02-2, B7-DAS02-3, B7-DAS02-4, B7-DAS02-6, B7-DAS03-3, B7-DAS03-4, B7-DAS04-3, B7-DAS04-4, B7-DAS04-6, B7-DAS05-1, B7-DAS05-4, B7-DAS05-6, B7-DAS06-3, B7-DAS06-4, B7-DAS06-6, B7-DAS07-1, B7-DAS07-4, B7-DAS07-6, B7-DAS08-6, B7-DAS09-5, B7-DAS10-4, B7-DAS10-5, B7-DAS10-6, B7-NOT01-4, B7-NOT01-6, B7-NOT02-4, B7-NOT02-6, B7-NOT03-3, B7-NOT03-4, B7-NOT04-6, B7-NOT05-4, B7-NOT06-6, B7-NOT07-5, B7-NOT08-1, B7-NOT08-2, B7-NOT08-3, B7-NOT08-6, B7-NOT09-6, B7-NOT10-5, B7-REV01-4, B7-REV01-5, B7-REV02-3, B7-REV02-5, B7-REV02-6, B7-REV03-1, B7-REV03-2, B7-REV03-3, B7-REV03-4, B7-REV03-5, B7-REV03-6, B7-REV04-3, B7-REV04-4, B7-REV04-5, B7-REV04-6, B7-REV05-3, B7-REV05-5, B7-REV06-3, B7-REV06-4, B7-REV06-5, B7-REV07-1, B7-REV07-2, B7-REV07-3, B7-REV08-3, B7-REV08-5, B7-REV09-1, B7-REV09-2, B7-REV09-4, B7-REV09-5, B7-REV10-6, B7-AIM01-3, B7-AIM01-4, B7-AIM01-5, B7-AIM02-1, B7-AIM02-2, B7-AIM02-3, B7-AIM02-5, B7-AIM02-6, B7-AIM03-1, B7-AIM03-2, B7-AIM03-3, B7-AIM03-4, B7-AIM03-5, B7-AIM03-6, B7-AIM04-1, B7-AIM04-2, B7-AIM04-3, B7-AIM04-4, B7-AIM04-5, B7-AIM04-6, B7-AIM05-3, B7-AIM05-4, B7-AIM05-5, B7-AIM06-1, B7-AIM06-2, B7-AIM06-3, B7-AIM06-4, B7-AIM06-5, B7-AIM06-6, B7-AIM07-3, B7-AIM08-2, B7-AIM08-5, B7-AIM08-6, B7-AIM09-1, B7-AIM10-4, B7-AIM10-5. Cần chốt gold/ngữ cảnh: B7-NOT10-6. Lý do theo từng hash nằm trong review.
- [batch-07-20261201T013527Z](evidence/batch-07/batch-07-20261201T013527Z/semantic-review.json): review theo artifact (independent-subagent-batch7_current_delta_review), 16 phản hồi: 5 FAIL, 7 PARTIAL, 4 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-DAS04-4, B7-AIM03-3, B7-GEN-01, B7-DAS07-1, B7-AIM04-4. Lý do theo từng hash nằm trong review.
- [batch-07-20261201T015134Z](evidence/batch-07/batch-07-20261201T015134Z/semantic-review.json): review theo artifact (independent-subagent-batch7_current_delta_review), 16 phản hồi: 4 FAIL, 5 PARTIAL, 7 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-NOT10-4, B7-AIM03-3, B7-GEN-01, B7-DAS07-1. Lý do theo từng hash nằm trong review.
- [batch-07-20261201T020654Z](evidence/batch-07/batch-07-20261201T020654Z/semantic-review.json): review theo artifact (independent-subagent-batch7_current_delta_review), 16 phản hồi: 3 FAIL, 4 PARTIAL, 9 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-DAS03-3, B7-DAS04-4, B7-DAS07-1. Lý do theo từng hash nằm trong review.
- [batch-07-20261201T074812Z](evidence/batch-07/batch-07-20261201T074812Z/semantic-review.json): review theo artifact (independent-agent /root/batch7_current_delta_review;/root/batch7_notifications_reviews_acceptance), 308 phản hồi: 70 FAIL, 55 PARTIAL, 175 CONTENT_ONLY; chưa nghiệm thu toàn ca. ID lỗi: B7-DAS02-2, B7-DAS02-3, B7-DAS02-6, B7-DAS03-2, B7-DAS03-4, B7-DAS03-6, B7-DAS04-3, B7-DAS05-2, B7-DAS05-3, B7-DAS06-3, B7-DAS07-1, B7-DAS07-2, B7-DAS07-4, B7-DAS08-5, B7-DAS08-6, B7-DAS09-5, B7-DAS10-4, B7-DAS10-5, B7-DAS10-6, B7-NOT02-6, B7-NOT03-3, B7-NOT03-4, B7-NOT09-6, B7-NOT10-5, B7-REV03-1, B7-REV03-2, B7-REV03-3, B7-REV04-3, B7-REV04-5, B7-REV04-6, B7-REV05-3, B7-REV05-6, B7-REV06-3, B7-REV06-4, B7-REV07-3, B7-REV09-1, B7-REV09-4, B7-REV09-5, B7-AIM01-3, B7-AIM01-4, B7-AIM02-3, B7-AIM03-4, B7-AIM05-5, B7-AIM06-3, B7-AIM06-5, B7-AIM06-6, B7-AIM07-3, B7-AIM08-2, B7-AIM08-5, B7-H-DAS05, B7-H-DAS06, B7-H-DAS08, B7-H-DAS09, B7-H-NOT02, B7-H-NOT04, B7-H-NOT05, B7-H-NOT06, B7-H-NOT08, B7-H-NOT09, B7-H-NOT10, B7-H-REV02, B7-H-REV04, B7-H-REV07, B7-H-REV09, B7-H-AIM02, B7-H-AIM04, B7-H-AIM05, B7-H-AIM06, B7-H-AIM07, B7-H-AIM08. Cần chốt gold/ngữ cảnh: B7-REV01-6, B7-REV03-4, B7-AIM10-5, B7-AIM10-6. Lý do theo từng hash nằm trong review.

Kiểm thử Java có mục tiêu: 184 ca trong 18 lớp, 0 lỗi assertion, 0 lỗi thực thi, 2 bỏ qua. Đây là kiểm thử offline/fake HTTP, tách khỏi nghiệm thu Google. [Bằng chứng](evidence/batch-07/java-tests.json).

Kiểm tra cấu trúc và tính toàn vẹn bằng Node: 23 ca, 0 lỗi. [Bằng chứng](evidence/batch-07/node-tests.json).

Latency được tách theo path trong cohort-summary. Answer cache bị tắt; vector cache có provenance được báo riêng, chưa đo nghiệm thu cold/warm answer cache. Kết quả resume chỉ kế thừa ID được checkpoint khai báo khi corpus/runtime/prompt/registry khớp; mỗi dòng ghi evidenceCohort. HISTORICAL_REMAINDER là phần tập cũ ngoài 24 câu rủi ro, khử trùng theo case ID.

## 5. Hồi quy và sửa code

Batch 7 không thay gold hoặc bằng chứng lịch sử. [Phân tích code](batch-07-code-analysis.md), [case results](evidence/batch-07/case-results.jsonl) và [hồi quy theo dataset](evidence/batch-07/by-historical-dataset.json) phân biệt đã chạy, lỗi thực thi và chưa chạy. Lỗi TOOL_CALL_REQUIRED cũ là lỗi giao thức ứng dụng; không chứng minh mọi khóa bị chặn. Không nới điều kiện tool-call để che lỗi.

## 6. Tiếp tục, giới hạn và artifact

[Runbook](batch-07-runbook.md), [traceability](batch-07-traceability.md), [validation](evidence/batch-07/offline-validation.json), [cohort summary](evidence/batch-07/cohort-summary.json), [ca chưa hoàn tất](evidence/batch-07/pending-case-ids.txt). Raw/private/cache nằm ở target được ignore; manifest có checksum và đường dẫn để tiếp tục. Chỉ dọn file một lần theo inventory, giữ lỗi/checkpoint và công cụ dùng lại. Không commit, push hoặc publish DB dùng chung.

[Hồi quy từng dataset lịch sử](evidence/batch-07/by-historical-dataset.json) ghi riêng bộ nền, các đợt trước và tập bổ sung. Số theo tập đã bao gồm ID chọn vào hồi quy rủi ro; bảng tổng dùng các ID duy nhất. [Ca lỗi thực thi](evidence/batch-07/failed-execution-case-ids.txt) được giữ riêng với ca chưa chạy.

Latency đo toàn ca API trong harness, gồm thu thập citation/audit và đối chiếu trạng thái; chưa là SLA giao diện production.

[Danh sách code/test/script thay đổi](evidence/batch-07/change-inventory.json), [kiểm tra bí mật](evidence/batch-07/secret-scan.json), [ranh giới runtime và dọn container](evidence/batch-07/runtime-boundary-check.json), [inventory file tạm](evidence/batch-07/cleanup-inventory.json) và [review tài chính độc lập](evidence/batch-07/independent-financial-code-review.json). Holdout 5 và probe 5 được bảo toàn; chỉ tính lượt chạy lại khi có transcript và fingerprint hợp lệ trong cohort đang báo cáo. Không cộng hai tập này vào mẫu số hồi quy registry.

Bản runtime cuối: [867 kiểm thử trong 24 lớp](evidence/batch-07/v13-tests.json), 0 lỗi assertion, 0 lỗi thực thi, 0 bỏ qua. Công cụ đánh giá: 24/24 kiểm thử Node qua. [Review guard v7](batch-07-guard-v7-minor-code-review.md). Số ca trùng các suite trước, không cộng tổng; delta mới vẫn chờ review độc lập, chấm live và người nghiệp vụ.

[Hai control Google cùng request](evidence/batch-07/knowledge-provider-controls-03.json): 32 nguồn canonical và 2 canary kỹ thuật đã upload/duyệt/index thật; cùng route/query/limit, giữ chunk/version/embedding IDs, chỉ đổi source hoặc dấu duyệt. Lượt chốt có 1 HTTP catalog mới, vector tái dùng từ provenance Google; generation bằng 0. Không cộng vào coverage ngữ nghĩa holdout. [Lỗi protocol cũ và closure](evidence/batch-07/provider-control-protocol-review.json), [readiness](batch-07-holdout-fixture-readiness.md).

[Chốt scope NOT01 theo lựa chọn người dùng](batch-07-not01-scope-adjudication.md): sửa 4 gold theo ý hỏi trực tiếp, giữ 236 dòng khác và holdout. Review/cohort cũ giữ nguyên theo manifest cũ; hai phản hồi cũ chỉ được root đánh giá lại CONTENT_ONLY, chưa độc lập hoặc whole-case PASS.

[Áp dụng nhất quán phạm vi ý hỏi](evidence/batch-07/direct-question-scope-consistency.json): root áp dụng lựa chọn chấm của người dùng cho 4 câu điều hướng dashboard và 1 probe công thức. Tổng hai lần sửa là 8 main và 1 probe; 232 main giữ nguyên gold đã review. Điều kiện tài chính, quyền và cấm bịa thao tác vẫn giữ; holdout không đổi. Các delta này chờ review độc lập, không sửa điểm lịch sử.

[Lượt main đầy đủ đầu tiên](evidence/batch-07/full-main-first-live-summary.json) giữ nguyên 244 ca, 239 hoàn thành chưa chấm, 5 lỗi TOOL_CALL_REQUIRED và 7 ca guard từ chối. Lượt này có 218 yêu cầu Google thật; bản sửa sau đó không được ghi đè kết quả cũ. [Phân tích và cách chạy lại](batch-07-full-main-fixes.md).

[Tiếp tục v11](batch-07-v11-continuation.md): 843 kiểm thử Java và 24 Node, query tri thức AI có alias và namespace cache v8, điều kiện thu hồi giữ trong source; [review source độc lập](batch-07-v11-independent-review.md). Chỉ chấm output thực tế; không suy nghiệm thu live từ unit test.

[Đóng băng và kiểm chứng v13](batch-07-v13-continuation.md): 867 kiểm thử Java, oracle thiếu chủ đề được sửa có review riêng; context giữ cụm từ và điều kiện phát lại. Lượt mới có 240 main +40holdout +24risk +4probe, chỉ nhận kết quả khi fingerprint khớp; chưa nghiệm thu từ unit test.

[Kết quả v13 đã review đủ 308 ca](batch-07-v13-results.md): 175 CONTENT_ONLY, 55 PARTIAL, 70 FAIL, 4 chờ oracle, 4 N/A; không có whole-case PASS. [Số đếm và mẫu số](evidence/batch-07/v13-content-metrics.json). Đạt nội dung 175/300 ca chấm rõ (58,3%), chưa đạt yêu cầu; 1.584 lịch sử còn lại chưa chạy lại trên runtime này.

[Lượt 308 ca đầu tiên](evidence/batch-07/full-308-first-live-summary.json) có 156 yêu cầu Google và 0 lỗi thực thi; [review độc lập toàn main/probe](evidence/batch-07/full-main-independent-content-rollup.json) vẫn ghi nhận 107 FAIL và 54 PARTIAL. [Tiếp tục v10](batch-07-v10-continuation.md) ghi bản sửa, giới hạn review và phần chưa nghiệm thu; không dùng thành công thực thi để chấm đúng nội dung.

[Lượt bị gián đoạn](evidence/batch-07/170239-interruption.json) dừng sau 28 ca và 25 quan sát wire, có lỗi kết nối PostgreSQL thử nghiệm, không có checkpoint kết thúc. Chưa xác định nguyên nhân gián đoạn; không suy ra đã chạy hết hay mọi khóa hết quota. Lượt tiếp theo chạy mới, không tạo checkpoint giả hoặc kế thừa các ID thiếu xác nhận.
