# ADR-003: Tách model generation/embedding và version hóa index

- Trạng thái quyết định: `PROPOSED` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-09-14.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: đọc source; không chạy lại test hoặc live trong lần cập nhật ADR này.

## Context and problem

Model configuration đã phân theo use case, gồm generation và `EMBEDDING`. Đổi model viết câu trả lời không tự làm vector cũ tương thích với model embedding khác. Cần tách routing khỏi vòng đời index để tránh trộn vector hoặc chuyển sang corpus chưa build đủ.

## Decision: model routing

- `AiModelRouter` lấy cấu hình bật cho đúng use case và lọc theo policy. Trong nhánh rollout theo conversation/account, tổng rollout `ACTIVE` phải bằng 100; bucket ổn định dùng use case và rollout version. Sau active được chọn là các cấu hình `FALLBACK` theo priority.
- `AiModelPolicyService` không cho cấu hình disabled; chế độ `UNPAID` chỉ dùng cấu hình đã `freeTierApproved`. Catalog không tự cấp phép model hoặc chứng minh quota/miễn phí.
- Fallback phụ thuộc loại lỗi được policy cho phép, gồm timeout, một số lỗi provider/schema, 408, 429, 5xx hoặc model không tồn tại. Không tự bật model trả phí để vượt quota.
- Enum provider hiện chỉ có `GEMINI`. Abstraction planner/provider không chứng minh có fallback sang nhà cung cấp khác.

Đổi credential trong danh sách model được phép theo [ADR-006](ADR-006-gemini-credential-and-evidence-failover.md).

## Decision: index lifecycle

`KnowledgeIndexVersion` lưu model configuration, provider/model/dimension, chunker version, embedding prompt version, distance metric, normalization, counts, checksum và dấu vết tạo/kích hoạt/nghỉ sử dụng.

| Trạng thái | Chuyển tiếp được policy cho phép |
| --- | --- |
| `DRAFT` | `BUILDING` |
| `BUILDING` | `READY`, `FAILED` |
| `READY` | `ACTIVE` |
| `ACTIVE` | `RETIRED` |
| `RETIRED` | `ACTIVE` |
| `FAILED` | Không có chuyển tiếp |

Build ghi embedding theo index version; staged embedding chỉ tái sử dụng khi fingerprint phù hợp. Không build lại index `ACTIVE`. Đổi embedding model cần draft/build index tương thích rồi kích hoạt; đổi generation model riêng không bắt buộc reindex.

## Activation and rollback

Kích hoạt/rollback yêu cầu `AI_KNOWLEDGE_APPROVE_ALL`. Use case khóa bản ghi index liên quan trong transaction, retire active cũ rồi activate target sau khi kiểm tra:

- Có expected chunk, không có failed chunk, số embedding đã lưu đủ expected count.
- Dimension được hỗ trợ là 768 và không có vector không hợp lệ.
- Checksum khớp corpus đủ điều kiện hiện tại.
- Model configuration tồn tại, thuộc `EMBEDDING`, chưa disabled, provider/model/dimension khớp snapshot và embedding prompt version còn được hỗ trợ.

Rollback chỉ áp dụng cho index `RETIRED` đã từng activate, vẫn vượt qua các kiểm tra trên, và đang có active index để thay thế. Corpus hoặc cấu hình đổi có thể khiến rollback bị từ chối; không phải đổi pointer vô điều kiện. Use case này không tự bật chế độ vận hành `SWITCHING`.

## Data migration impact

Schema, mapper Gemini và kiểm tra index hiện cố định 768 chiều. Đổi dimension cần thay schema/code trước khi build và activate, không chỉ sửa configuration. Giữ index cũ cho rollback phải đi cùng kiểm tra compatibility và retention.

Dual-read, shadow evaluation tự động và hỗ trợ nhiều dimension chưa được xác lập là khả năng đã triển khai trong luồng này.

## Security, alternatives and consequences

Backend quản trị bằng permission/policy, không nhận tên model từ AI để tự mở quyền. Một model cho mọi use case hoặc sửa vector active tại chỗ tăng coupling và nguy cơ mixed index. Version hóa tốn storage/build time nhưng hỗ trợ kiểm tra trước cutover và truy vết vector.

Đổi index/model không tự chứng minh chất lượng tăng. Cần lượt đo đóng băng riêng; model được cho phép thử trong DB cô lập không tự được thêm vào registry production.

## Nguồn đối chiếu

- [AiModelRouter](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AiModelRouter.java), [AiModelPolicyService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AiModelPolicyService.java), [AiProvider](../../../../../src/main/java/com/ban/vehicle_management/shared/enumeration/ai/AiProvider.java).
- [KnowledgeIndexVersion](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/KnowledgeIndexVersion.java), [KnowledgeIndexVersionPolicy](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/KnowledgeIndexVersionPolicy.java).
- [KnowledgeIndexVersionUseCaseImpl](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeIndexVersionUseCaseImpl.java), [KnowledgeIndexBuildService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeIndexBuildService.java).
- [GeminiEmbeddingRequestMapper](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiEmbeddingRequestMapper.java), [schema AI/knowledge](../../../../../src/main/resources/db/migration/V20261203161200__google_ai_and_knowledge.sql).
