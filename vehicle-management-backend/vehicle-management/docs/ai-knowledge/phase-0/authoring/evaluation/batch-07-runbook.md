# Runbook đợt 7

Kết quả hiện tại: [v13 đã chạy và review đủ 308 ca, chưa đạt nghiệm thu](batch-07-v13-results.md). Lượt `20261201T074812Z` không còn worker/container chạy; source/JSONL/registry vẫn khớp freeze. Chỉ bước thực thi và review đã hoàn tất; 70 FAIL, 55 PARTIAL và các gate còn lại phải được giữ rõ. Không lặp toàn bộ lịch sử 1.584 ca để thay cho việc xử lý quality gate đang thất bại.

Cập nhật mới nhất: [continuation v10](batch-07-v10-continuation.md), [342 kiểm thử Java](evidence/batch-07/review-fixes-tests.json), [review source độc lập](batch-07-v10-independent-review.md), [smoke 16 ca](evidence/batch-07/v10-smoke-live-summary.json). Smoke vẫn còn lỗi nên chưa mở gate nghiệm thu hoặc chạy hồi quy lịch sử lớn chỉ để có đủ số. Những checkpoint phía dưới giữ để đối chiếu lịch sử, không thay phiên bản mới nhất.

Runtime mới dùng `contextual-response-v9`: chỉ thêm dàn ý cho câu hỏi ghép, mọi điều kiện nghiệp vụ phải lấy từ nguồn đã truy xuất. [Kiểm thử hiện tại](evidence/batch-07/grounded-outline-tests.json): 152 Java và 24 Node qua; không cộng với các suite cũ. Delta này còn chờ review độc lập và kiểm tra nội dung live.

Delta tiếp theo `output-validation-v8` xử lý hẹp câu điều kiện trạng thái hóa đơn/thanh toán từ raw Google mới: [red 55/2 lỗi, green 158 Java](evidence/batch-07/state-condition-guard-tests.json). Các câu khẳng định đã giao dịch hoặc claim nối tiếp vẫn bị chặn. Đây là sửa guard, không chứng minh model đã trả đủ công thức. Lượt main đầy đủ dùng danh sách 240 ID tường minh và tự bổ sung 4 probe; tất cả tiếp tục là NOT_GRADED cho đến khi chấm nội dung độc lập.

Mỗi cohort mới lưu `evaluationInputsSha256` cho toàn bộ file JSONL được dùng hoặc chuẩn bị đánh giá. Resume và coverage hiện tại yêu cầu khớp cả manifest, Java đã biên dịch và hash byte đầu vào, kể cả fixture/gold/probe. Cohort cũ thiếu trường này vẫn giữ lịch sử HTTP nhưng không được nhận coverage cho phiên bản hiện tại.

Thực hiện tại thư mục backend `vehicle-management-backend/vehicle-management`. Không commit/push, sửa khóa hoặc thao tác shared DB. Tài liệu repo giữ DRAFT; publication trong Testcontainers không đồng nghĩa publication production.

## Kiểm tra trước live

1. `node scripts/sync-ai-knowledge.mjs` và `node scripts/ai-knowledge/knowledge-evaluation.mjs validate --batch 7`. Phải có 32 nguồn, 240 main, 40 holdout và 501 artifact lịch sử không đổi. Khi sửa source/main phải dùng exporter `--write` rồi kiểm lại; không chỉnh export bằng tay.
2. `node --test scripts/ai-knowledge/knowledge-evaluation.test.mjs`. Kiểm variant-specific oracle, freeze, resume fingerprint và null effectivity bounds; không nới check để hết lỗi.
3. Chạy focused Java tests cho routing, CommonKnowledgePersistenceTest, Phase1KnowledgeRetrievalIT, quyền/customer/review/dashboard/notification và Gemini credential/availability/deadline/registry/vector cache/case policy. Fake HTTP là kiểm cơ chế fallback, không phải evidence chất lượng Google.
4. Chạy fixture-only qua chính harness, DB riêng và socket API. Dùng `AI_KNOWLEDGE_GOOGLE_LIVE=true`, `AI_KNOWLEDGE_FIXTURE_ONLY=true`, `AI_KNOWLEDGE_BATCH=7`, `AI_KNOWLEDGE_CASE_IDS_FILE` và output riêng. Đây chỉ bật test class; nhánh fixture-only phải xác nhận WIRE rỗng. Không được gọi đây là live. Không để biến FIXTURE_ONLY=true khi chạy live thật.
5. Review main từ source trước output; tài chính/quyền/AI admin cần reviewer khác tác giả. Trạng thái thiếu review, thiếu rollback/target binding hoặc holdout gold sai phải giữ gate PENDING. Chọn smoke từ ca đã có đủ fixture; không lặng lẽ skip các check trong cùng ca.

## Google smoke và mở rộng

`scripts/ai-knowledge/run-google-live.ps1 -Batch 7 -Smoke -CaseIdsFile <reviewed-case-ids> -ModelRegistry target/batch06-work/approved-registry.json`

Snapshot registry phải qua KnowledgeLiveRegistry: đúng GEMINI/SUPPORT_CHAT, approval thực, rollout hợp lệ, model/apiVersion và provenance ngày/hash. Catalog chỉ xác nhận visibility/action; không tự duyệt model hoặc suy free/quota. Giữ model/dimension/prompt embedding hiện hành. Không thay .env, thêm key hoặc dùng AI local.

Wrapper compile xong mới chạy một live worker. Trong khi Maven/live chạy không sửa Java, không build khác hoặc chạy nhiều worker. Kết thúc mới sửa lỗi rồi tạo cohort mới. Resume chỉ khi manifest/runtime/prompt/registry fingerprint khớp và checkpoint xác nhận ID completed; không kế thừa output khác corpus để làm đủ số.

Harness phải upload -> xử lý -> preview -> publish -> build/activate index thật cho toàn corpus. Không chèn READY SQL để chứng minh ingestion. Cache vector chỉ dùng artifact Google HTTP200 đúng content/model/dimension/prompt hash; cache hit không tính thêm HTTP. Ghi ingestion/status/citation/provider attempts/response hash và actual actor/per-case HTTP. Email và realtime transport chỉ dùng sink; không gửi tin thật.

Smoke đạt điều kiện kỹ thuật và review rồi mới main/holdout/risk. Mỗi model fallback có bảng outcome/semantic riêng. Pool unavailable/call budget exhausted phải checkpoint và dừng; HTTP200 sai function-call là lỗi ứng dụng, giữ evidence, không kết luận mọi khóa hết quota. Không chờ vô hạn hoặc tự reset khóa. Nếu thiếu quota/gate thì giữ phần chưa chạy NOT_RUN/NOT_GRADED.

## Chấm, tổng hợp, bảo toàn

Chấm theo [rubric](batch-07-rubric.md), reviewer gắn answer hash. Holdout mở sau freeze/execution, không dùng tuning; nếu tuning trên lỗi holdout thì cần holdout mới. Phân biệt CONTENT_ONLY với whole-case acceptance và human signoff. Không publish từ HTTP/job completion.

`node scripts/ai-knowledge/knowledge-evaluation.mjs --report --batch 7` tổng hợp đúng cohort của đợt 7. Không chạy report cho đợt 6 để ghi lại historical evidence. Raw transcript/ingestion/wire/vector cache lớn ở target ignored; artifact-manifest lưu private pointer/checksum, bản report chỉ giữ kết quả gọn. Không đưa key, .env, signed URL hoặc log riêng vào Git.

Giữ lỗi preflight/test/live và checkpoint để tiếp tục. Chỉ xóa generator/staging một lần sau khi canonical đã merge và hash xác nhận; dùng LiteralPath trong workspace. Không xóa dependency/cache dùng lại, migration, DB chung, gold/bằng chứng cũ hoặc .env. Ghi cleanup/change/secret scan inventory; kiểm `git diff --check` trước bàn giao.

## Checkpoint cập nhật 30/11/2026

Full main fixture-only: 240 đã thử, 238 hoàn tất và2ca B7-AIM07-4/5 chờ provider control, GoogleHTTP0. Snapshot role/customer/employee/org/lot và preflight được dựng từngca; các field không được assert không được ngầm coi đã nghiệm thu. Financial DTO đã đối chiếuSQL/canonical140/14/previous80/20%/10%, gồm75%changePercent. Toàn holdout40 vẫnchưa thực thi; metadataHTTP200 frozen cầnadjudication.

Withdrawal control dùng nguồnADMIN đã upload/duyệt/index bằngGoogle thật: truy hồi positive, kiểm HYBRID/diagnostic khỏe/cùng activeindex; sauexpire/archive phải không hit target trong khi control độc lập khác vẫnhit. Khôi phục metadata nguồn trước generation và finallycleanup dự phòng. Không thay source bằngREADYSQL/vectorgiả. App answer/retrieval cache tắt nên control này chưa nghiệm thu transition của cachebật.

IDlist đã review là cohortsmoke chính; heuristic2ca/topic chỉ áp khi không có explicitIDfile. Giữ checkpoint cohort090838 bịloạiIDtrướcquestion, không tínhđó làcasefailure hayquotaexhausted. Không resumecompleted từcohortkhácruntime.

## Kiểm tra policy v5 trước mở rộng
Cohort chẩn đoán mới phải kiểm sourceSnapshot strategy/facets/candidateCount và raw retrievalResults: đoạn điều kiện có vào candidate không, có được chọn vào context không, câu trả lời có đủ ý và trích đúng chunk không. Candidate đầy đủ không tự chứng minh output đầy đủ. So sánh riêng các lỗi handoff do guard và thiếu bằng chứng; giữ nguyên lỗi cũ. [Review source](batch-07-facet-policy-code-review.md) và [suite offline 100 ca](evidence/batch-07/facet-policy-tests.json) không thay thế review live.
Không diễn giải giới hạn ba facet là khả năng bao phủ mọi câu nhiều ý. Main/holdout/risk chưa được mở rộng nếu smoke còn lỗi tài chính, quyền hoặc thiếu điều kiện quan trọng.

## Delta guard và selector v6
Sau review raw 135528Z, bản sửa phân biệt mô tả tập bản ghi/điều kiện với khẳng định giao dịch thật; không miễn toàn intent hay toàn câu. Selector giữ tín hiệu câu hỏi gốc để chọn đoạn chính sách thay vì chỉ FAQ thao tác; cache policy v6. [Phân tích](batch-07-rule-description-guard-analysis.md), [review source](batch-07-guard-selector-v6-code-review.md), [115 kiểm thử](evidence/batch-07/rule-description-guard-tests.json). Chưa dùng kết quả unit để đổi grading của cohort cũ.
61 fixture tài chính đã được chạy lại với declared date; [proof](evidence/batch-07/financial-temporal-fixture-proof.json). FixtureOnly explicit ID hiện kiểm đủ số ID yêu cầu và có thể chọn probe/holdout; không được coi chọn 0 ca là thành công. FixtureOnly mặc định vẫn chỉ main, không gọi provider.

## Chuẩn bị holdout metadata-only
Adapter chỉ dịch metadata runtime, giữ nguyên frozen question/gold/HTTP. Đã hỗ trợ scope assigned so với partner, alias `${B7_H_*}`, query gồm date/boolean/cursor/rating và binding ID thật. Không thay scope để hợp thức hóa lỗi; actor vẫn có đúng grants đã khai báo. Unit adapter [evidence](evidence/batch-07/holdout-fixture-adapter-tests.json).
Lượt 144156Z thử40, hoàn tất30preflight, 9target đặc thù bị chặn trước khi seed, 1partner assignment lỗi cần rerun. [Chi tiết và hash](evidence/batch-07/holdout-fixture-preparation.json). HTTP preflight qua không chứng minh target/time/owner/cursor đủ; những chiều chưa assert giữ NOT_GRADED. Không có generation hoặc GoogleHTTP trong lượt này.

[Chuẩn bị holdout và chín target còn thiếu](batch-07-holdout-fixture-readiness.md) ghi riêng trạng thái preflight, lỗi đã giữ và điều kiện trước khi chạy generation.

## ControlOnly cho nguồn bị thu hồi
Dùng `scripts/ai-knowledge/run-google-live.ps1 -Batch 7 -ControlOnly -CaseIdsFile target/batch07-work/knowledge-provider-control-case-ids.txt -ModelRegistry target/batch06-work/approved-registry.json`. Chỉ cho phép AIM04/AIM05, ID file rõ ràng, không kết hợp FixtureOnly hoặc resume. Output riêng ở target/ai-knowledge-controls, không cộng vào coverage câu trả lời.

Mode này nhập 32 tài liệu canonical và hai canary kỹ thuật ADMIN qua upload, xử lý, preview, duyệt và index thật. Canary chỉ chứa marker fixture cùng thông báo không phải chính sách; không lấy question/reference/gold làm nội dung upload. SHA nội dung và private preview được ghi riêng, không thay manifest hoặc tài liệu canonical. Provider chỉ nhận nội dung embedding/query retrieval; không có generation câu hỏi holdout.

Mỗi control cần positive hit đúng canary đã có vector từ Google trong active index, rồi INACTIVE nguồn hoặc xóa hai dấu duyệt của document. Negative phải không có document đó, cùng active index, HYBRID khỏe và một nguồn canonical khác vẫn hit. READY, chunk READY và vector giữ nguyên khi kiểm thiếu approval. Khôi phục metadata sau control và khi cleanup. Không dùng HTTP200 hay marker keyword làm đủ proof.

FixtureOnly vẫn bắt buộc GoogleHTTP0; retrieval cần provider giữ deferred. ControlOnly có catalog/embedding HTTP thật và báo mode REAL_GOOGLE_PROVIDER_CONTROLS_NO_CHAT_GENERATION. Chưa được suy thành nghiệm thu semantic hoặc holdout generation.

[Quyết định scope NOT01 của người dùng](batch-07-not01-scope-adjudication.md) đã đồng bộ case oracle/manifest, không sửa điểm review lịch sử. [Hai provider control cùng request](evidence/batch-07/knowledge-provider-controls-03.json) đóng confound query khác nhau và không tính generation holdout.
