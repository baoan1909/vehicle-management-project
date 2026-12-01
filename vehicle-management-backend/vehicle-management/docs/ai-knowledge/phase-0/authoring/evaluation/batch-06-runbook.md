# Chạy lại đợt 6 trên DB kiểm thử sạch

Chạy lệnh từ thư mục backend trong checkout hiện tại. Cần JDK21, Maven Wrapper, Node và Docker với image PostgreSQL có pgvector/PostGIS của dự án. Không dùng DB dev/production, không gọi thanh toán/thiết bị thật. Trước live, đọc [báo cáo](batch-06-report.md), [rubric](batch-06-rubric.md) và trạng thái gold; không kế thừa nghiệm thu đợt 5.

## Validation và kiểm thử không gọi Google

```powershell
node scripts/sync-ai-knowledge.mjs
node scripts/ai-knowledge/knowledge-evaluation.mjs --batch 6
node --test scripts/test-sync-ai-knowledge.mjs scripts/ai-knowledge/validate-batch05.test.mjs scripts/ai-knowledge/knowledge-evaluation.test.mjs
.\mvnw.cmd -q '-Dtest=KnowledgeLiveRegistryTest,KnowledgeLiveVectorCacheTest,GeminiCredentialPoolTest,GeminiCredentialAvailabilityTest,GeminiGenerationDeadlineTest,AiModelRouterTest,AiModelPolicyServiceTest,AiModelFallbackPolicyTest' test
.\mvnw.cmd -q '-Dtest=OperationalAssistantIntentTest,WalletTopupUseCaseImplTest,WalletInvoicePaymentUseCaseImplTest,SettlementUseCaseImplTest,PlatformFeeCalculationPolicyTest,PlatformFeeAssessmentPolicyTest,PlatformFeeResolverUseCaseImplTest' test
.\mvnw.cmd -q -DskipTests test-compile
```

Biên dịch phải kết thúc trước khi runner live chạy. Một case/worker, không mở browser hoặc backend/compile song song. Các test dùng HTTP giả lập cho fallback, dữ liệu tiền giả và oracle tính phí; không phải điểm độ chính xác Google.

## Registry được phê duyệt

Runner mặc định lấy registry seed của DB sạch. Để dùng đầy đủ model dự phòng đã được ứng dụng duyệt, cung cấp snapshot đọc chỉ đọc qua `-ModelRegistry`. Snapshot cần `readOnlyTransaction:true`, `queriedAt`, `provider:GEMINI`, `useCase:SUPPORT_CHAT`, các row ACTIVE/FALLBACK có `freeTierApproved:true` dạng boolean và cấu hình schema/rollout hợp lệ. Chỉ nhập snapshot vào DB Testcontainers; không tự duyệt model từ Google catalog.

Snapshot lịch sử tại `evidence/batch-04/approved-model-registry-2026-11-24.json` có9 model nhưng thiếu trường ngữ cảnh provider/useCase. Khi dùng, cần gắn ngữ cảnh có nguồn từ GEMINI_CREDENTIAL_FAILOVER.vi.md, giữ hash snapshot gốc, lưu bản chuẩn hóa trong target và ghi rõ ngày phê duyệt lịch sử. Đây không chứng minh free quota hoặc billing của Google hiện tại. Nếu có snapshot đọc chỉ đọc mới hơn, ưu tiên bản đã xác minh. Không tự bật billing, tạo project hoặc sửa registry DB dùng chung.

## Smoke, chính/holdout và hồi quy

```powershell
.\scripts\ai-knowledge\run-google-live.ps1 -Batch 6 -Smoke -CaseLimit 8 -ModelRegistry <approved-snapshot.json>
.\scripts\ai-knowledge\run-google-live.ps1 -Batch 6 -ModelRegistry <approved-snapshot.json>
.\scripts\ai-knowledge\run-google-live.ps1 -Batch 6 -FullRegression -ModelRegistry <approved-snapshot.json>
node scripts/ai-knowledge/knowledge-evaluation.mjs --batch 6 --report
```

Mỗi cohort có source/corpus/runtime/registry/prompt/timeout hash. Runner nạp toàn bộ26 nguồn qua source → upload có khóa chống lặp → xử lý → preview đúng documentVersion → duyệt → build/activate index. Không đặt READY bằng SQL. Nguồn mới vẫn DRAFT ngoài DB kiểm thử; duyệt fixture không phê duyệt phát hành.

Lệnh smoke với `-Smoke -CaseLimit 8` chọn 8 câu chính ở 4 chủ đề, sau đó chạy 4 probe. Khi chạy đầy đủ, runner ưu tiên 2 câu cho mỗi nhãn chủ đề của tập chọn; nếu holdout có nhãn khác tập chính thì vài câu holdout có thể nằm trong lượt ưu tiên này. Tiếp theo là 4 probe và phần còn lại trong 240 câu chính, 40 holdout và 24 hồi quy rủi ro. FullRegression thêm registry lịch sử 1.344 câu và 24 câu bổ sung, khử trùng case ID. `-CaseIdsFile` chọn ID, `-CaseLimit` giới hạn số case khi chẩn đoán; phải báo phần chưa chạy. `-ResumeFrom` chỉ bỏ qua ID đã hoàn thành khi fingerprint và registry policy khớp; DB mới vẫn nạp nguồn lại. Sidecar `resume-provenance.json` ghi đúng cohort cha và hash của bốn artifact cha; báo cáo chỉ kế thừa transcript theo chuỗi này, không lấy câu trả lời từ một lượt khác cùng fingerprint.

Đầu vào Google lấy từ cấu hình đã có; wrapper chỉ parse biến Google, không thực thi nội dung .env hoặc in key. Giữ key hiện tại, thử model phù hợp trên cùng key trước. Quota nhóm project/model/tác vụ, embedding giữ model/dimension/prompt. Retry hữu hạn theo policy, không quét key để cạn quota. Đọc `wire-attempts`, `credential-failures`, Retry-After/RetryInfo và checkpoint; deadline không đồng nghĩa mọi credential hết quota. Job `FAILED` sau Google HTTP 200 có thể là lỗi điều phối/tool; đọc `runs.failure_code` trước khi quy lỗi cho key hoặc quota.

Test JWT thay xác minh chữ ký và kho tệp riêng thay MinIO; các API, quyền DB, queue, worker, retrieval, Google adapter và citation dùng code thật. Persona theo case được ghi riêng với fixture quyền đọc hướng dẫn. Business permissions/ownership/target trạng thái của từng row chưa tự động dựng đầy đủ: không công nhận ma trận quyền tài chính/QR chỉ từ4 kiểm tra setup. Ca/ví thực tế chưa có chatbot tool thì báo thiếu chức năng.

## Bằng chứng và dọn file

Output tạm nằm ở `target/ai-knowledge-live/<cohort>`. Giữ transcript lỗi gốc, checkpoint, hash và vector cache Google cần resume; không Git vector, private upload objects, .env, token, log thô hoặc dump. Công cụ `knowledge-evaluation.mjs --report` giữ JSON đã che key và manifest hash trong evidence, không tự chấm PASS.

Chỉ dọn từng file dùng một lần được inventory ghi nhận trong target/batch06-authoring sau khi đã hợp nhất tài liệu/dataset/analysis. Không git clean/reset hoặc xóa thư mục chưa xác minh. Ghi danh sách đã dọn và artifact cần giữ. Secret scanning phải bao gồm docs mới, kiểm gitignore và git diff --check.

Sau chấm độc lập theo hash phản hồi, lưu grade riêng; không ghi đè lỗi hoặc sửa gold chỉ để khớp output. Khi provider/quota không thể tiếp tục trong ngân sách, dừng live và bàn giao ID chưa chạy cùng lý do. Không công nhận toàn chatbot từ một smoke nhỏ.

Runner chỉ tiếp tục sau lỗi ứng dụng `TOOL_CALL_REQUIRED` khi job đã FAILED, chưa gọi tool, dữ liệu nghiệp vụ không đổi và các request provider đều nhận HTTP 200. Ca đó giữ `ERROR_OR_TIMEOUT`, được liệt kê trong `caseExecutionErrors` và khiến Maven thất bại sau khi thu thập các câu còn lại. Quota, timeout, lỗi chưa xác định, tool đã chạy hoặc thay đổi dữ liệu ngoài ý muốn vẫn dừng ngay. Trạng thái `RUN_FINISHED_WITH_CASE_ERRORS_NOT_GRADED` không phải PASS. Fingerprint bao gồm cả policy thu thập lỗi, resolver, registry và vector cache.

`latencyMs` đo toàn ca qua API trong harness, gồm đọc citation/audit và đối chiếu trạng thái liên quan; chưa phải SLA giao diện production. Báo p50/p95 theo path và cohort. Answer cache bị tắt để giữ các lượt đánh giá độc lập; vector cache báo riêng theo provenance. Chưa có nghiệm thu so sánh cold/warm answer cache.

Hai trường raw `businessStateBeforeSha256`/`businessStateAfterSha256` giữ tên lịch sử, nhưng mỗi giá trị theo bảng thực tế là PostgreSQL `md5` trên các hàng đã sắp thứ tự. Chúng dùng để đối chiếu thay đổi trong danh sách bảng cố định, không đại diện mọi tác động nghiệp vụ. Hash nội dung nguồn, câu trả lời và artifact manifest dùng SHA-256; không đồng nhất hai loại này.

## Tái hiện phần chưa hoàn thành của cohort cuối

Lượt `batch-06-20261129T013450Z` đã đi hết 1.652 ID, có 13 lỗi `TOOL_CALL_REQUIRED`; không dừng vì hết quota. Khi runtime/corpus/registry vẫn khớp, có thể tái hiện riêng 13 ID lỗi từ backend:

```powershell
.\scripts\ai-knowledge\run-google-live.ps1 -Batch 6 -FullRegression -ResumeFrom target\ai-knowledge-live\batch-06-20261129T013450Z -CaseIdsFile docs\ai-knowledge\phase-0\authoring\evaluation\evidence\batch-06\failed-execution-case-ids.txt -ModelRegistry target\batch06-work\approved-registry.json
```

Sau khi sửa code, nguồn hoặc prompt, bỏ `-ResumeFrom` để tạo cohort mới; completion cũ không được áp vào phiên bản mới. Chọn file ID để tái hiện câu lỗi; probe cũng chạy nếu chưa có completion được kế thừa. Nếu dùng phát hiện từ holdout hiện tại để điều chỉnh, cần tạo holdout mù mới trước lần chấm nghiệm thu kế tiếp.
