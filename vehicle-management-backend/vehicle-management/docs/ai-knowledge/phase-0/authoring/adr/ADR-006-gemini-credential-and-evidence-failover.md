# ADR-006: Gemini credentials và bằng chứng trả lời

- Trạng thái quyết định: `DRAFT` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-11-20.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: đọc source/test hiện có; không gọi Google, đổi key/model/config hoặc chạy lại bộ đo trong lần cập nhật ADR này.

## Context

Quota/lỗi có thể thuộc credential, project, model hoặc tác vụ. Nhiều key cùng project không tạo quota độc lập. Fallback duy trì khả dụng nhưng không tự nâng độ đúng nghiệp vụ; tìm đúng tài liệu vẫn có thể chọn thiếu đoạn hoặc viết sai.

## Decision: credential and model selection

`GeminiCredentialPool` đọc credential chính và các biến key/project có chỉ số, bỏ placeholder, loại trùng secret. Project không khai báo hợp lệ dùng nhóm bảo thủ chung; project ID khai báo chưa được xác minh quyền sở hữu qua IAM.

Generation giữ credential/model đã thành công theo use case. Planner sắp credential bên ngoài, model được router/policy cho phép bên trong; trên credential được giữ, model thành công được ưu tiên. Credential bị chặn xác thực và cặp project/tác vụ/model cooldown được bỏ qua. Có giới hạn attempt/deadline chung, nên không bảo đảm mỗi request thử hết mọi model/key.

Generation có thể fallback model theo policy; catalog không tự mở model. Embedding chỉ đổi credential với cùng model configuration/dimension/index; đổi model phải theo [ADR-003](ADR-003-model-and-index-versioning.md). Provider hiện chỉ có Gemini; planner dùng chung guest/auth không chứng minh hỗ trợ nhiều nhà cung cấp.

## Decision: error classification and cooldown

| Nhóm lỗi trong pool | Phân loại hiện hành | Phạm vi và thời gian chờ |
| --- | --- | --- |
| `AUTH` | 401 hoặc thông tin key invalid/expired/leaked/blocked được nhận diện | Theo credential; 1 ngày |
| `DAILY_QUOTA` | 429 có details chỉ quota theo ngày | Theo project/tác vụ/model; đầu ngày tiếp theo ở `America/Los_Angeles` |
| `RATE_LIMIT` | 429 khác | Theo project/tác vụ/model; retry delay |
| `MODEL` | 403/404 còn lại | Theo project/tác vụ/model; 5 phút |
| `TRANSIENT` | 408, 5xx hoặc status 0 | Theo project/tác vụ/model; retry delay |
| `REQUEST` | Lỗi còn lại | Pool không tự tạo cooldown cho nhóm này |

Retry delay tối thiểu 30 giây, xét `Retry-After`/`RetryInfo` và có giới hạn trên trong code. 503/timeout không chứng minh key hết quota; 403 chung không mặc định là key sai. Tiếp tục attempt còn phụ thuộc fallback policy của adapter, deadline và budget.

Mặc định source: tối đa 20 attempt, call budget 60 giây, generation interval 5 giây, embedding interval 650 ms; môi trường có thể ghi đè. Không coi đây là cấu hình hiệu lực live khi chưa đối chiếu triển khai.

Availability lưu cục bộ và chia sẻ cooldown qua cổng cache hiện có; timestamps serialize bằng chuỗi ISO. Semaphore, điều tiết nhịp và sticky theo instance, chưa phải distributed rate limiter/probe lock nguyên tử giữa replica. Cache availability dùng hash secret/project group; diagnostic dùng alias/tên biến và thông tin sanitize, không ghi raw key vào evidence.

## Runtime policy và guard của bộ chạy live

Production runtime không bắt buộc “tất cả model phải thực trả 503 rồi mới đổi key”. Runtime dùng planner, cooldown, phân loại lỗi, fallback policy và budget như trên.

`KnowledgeChatboxGoogleLiveIT` có guard riêng cho kiểm thử cô lập:

- `AI_KNOWLEDGE_REQUIRE_ALL_MODELS_503_BEFORE_KEY_SWITCH` kiểm soát bằng chứng lỗi 503 trên model trước khi chuyển key trong harness.
- `AI_KNOWLEDGE_ALLOW_VERIFIED_DAILY_QUOTA_KEY_SWITCH` cho ngoại lệ có bằng chứng daily quota 429 của model; 429 bất kỳ không đủ.

Đây là chính sách harness, không phải cấu hình đổi key production. Model được phép thử riêng trong DB kiểm thử không tự vào registry production. Không xóa progress hoặc tính câu lỗi/chưa chấm thành đạt để hoàn tất bộ đo.

## Decision: evidence and output

`GroundedContextPack` chọn đoạn liên quan trong token budget bằng heuristic, coi bằng chứng là dữ liệu không đáng tin. `AssistantOutputValidator` kiểm tra output/citation/claim nhưng không thay chấm nghĩa độc lập. Fingerprint generation cache gồm prompt/retrieval/threshold và phiên bản context pack/validator để tránh dùng lại câu trả lời theo policy cũ.

FAQ hợp lệ trả trực tiếp theo [ADR-002](ADR-002-hybrid-retrieval.md), không cần Google. Đổi model/credential xử lý khả dụng, không chứng minh nguồn/quyền/nội dung đã đạt nghiệm thu.

## Recovery and evidence

Xem [runbook credential](../../../GEMINI_CREDENTIAL_FAILOVER.vi.md). Khi dừng credential dự phòng, cập nhật secret/env rồi khởi động lại theo quy trình triển khai; không xóa Redis dùng chung để reset cooldown. Thu hồi/đổi key qua kênh quản lý bí mật, không ghi giá trị key vào ADR/issue/evidence.

[Báo cáo 1.824 câu](../evaluation/evidence/full-1824-20261204/FINAL_PRIMARY_REPORT.vi.md) và [báo cáo 192 câu candidate-02](../evaluation/evidence/unseen-192-20261205/cohorts/candidate-02-independent-reasoning/REPORT.vi.md) giữ nguyên kết quả, lỗi và giới hạn cohort. Test HTTP giả lập/fixture không phải UAT tài chính hoặc kiểm chứng nhiều replica. Cập nhật ADR không đổi trạng thái publish knowledge hoặc tạo bằng chứng đo mới.

## Nguồn đối chiếu

- [GeminiCredentialPool](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiCredentialPool.java), [AiProviderAttemptPlanner](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AiProviderAttemptPlanner.java).
- [GeminiAiProviderAdapter](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiAiProviderAdapter.java), [GeminiEmbeddingProviderAdapter](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiEmbeddingProviderAdapter.java).
- [AssistantOrchestrator](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AssistantOrchestrator.java), [GroundedContextPack](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/GroundedContextPack.java), [AssistantOutputValidator](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/AssistantOutputValidator.java).
- Test source: [GeminiCredentialPoolTest](../../../../../src/test/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiCredentialPoolTest.java), [KnowledgeChatboxGoogleLiveIT](../../../../../src/test/java/com/ban/vehicle_management/ai/golden/KnowledgeChatboxGoogleLiveIT.java).
