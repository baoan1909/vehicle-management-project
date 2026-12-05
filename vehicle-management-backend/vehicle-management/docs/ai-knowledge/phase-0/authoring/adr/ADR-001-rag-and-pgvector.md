# ADR-001: PostgreSQL + pgvector cho RAG

- Trạng thái quyết định: `PROPOSED` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-09-14.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: đọc code, cấu hình và migration; không chạy lại test hoặc live trong lần cập nhật ADR này.

## Context

Kho tri thức đã dùng PostgreSQL với pgvector và full-text search. Mô tả cũ rằng embedding còn là `REAL[]` và retrieval chỉ full-text không còn đúng. Migration hiện hành là các file schema tổng hợp ngày 2026-12-03; file tồn tại không chứng minh mọi DB triển khai đã chạy migration.

## Decision

Giữ source/document/chunk/embedding trong PostgreSQL hiện hữu, kết hợp vector và lexical theo [ADR-002](ADR-002-hybrid-retrieval.md). Code hiện có:

- Extension `vector` trong schema `public`.
- `ai.knowledge_embeddings.embedding` dùng `public.vector(768)`, cùng model, dimension, document version và index version. Bảng embedding staging cũng dùng vector 768 chiều.
- HNSW index với `vector_cosine_ops`; GIN index cho `search_vector` và `search_vector_unaccent`.
- Retrieval ràng buộc embedding với index được chọn và phiên bản tài liệu; không trộn vector khác model/dimension vào một index.

## Alternatives

Lexical-only hạn chế cách diễn đạt tương đương; vector database riêng thêm vận hành và đồng bộ quyền/phiên bản. Mảng số rồi quét toàn bộ không phải định dạng hiện hành. Các phương án này không thay thế đường hybrid đang được triển khai.

## Consequences and security

Corpus SQL lọc chunk/document `READY`, source `ACTIVE`, thông tin review, hiệu lực, phiên bản, scope và tenant trước khi xếp hạng. Scope/tenant phải đến từ context do ứng dụng xác lập theo [ADR-005](ADR-005-permission-driven-knowledge-governance.md).

Vector index không tự bảo đảm recall, latency hoặc độ đúng câu trả lời; cần đo trên dữ liệu và môi trường cụ thể. Embedding vẫn cần kiểm soát truy cập theo nguồn gốc dữ liệu.

## Data migration impact

Schema, kiểm tra index và mapper Gemini hiện cố định dimension 768. Đổi dimension cần thay đổi schema/code tương ứng trước khi build và kiểm chứng index mới; chỉ thêm index version hoặc sửa cấu hình là chưa đủ. Đổi embedding model trong dimension hỗ trợ vẫn cần index tương thích theo [ADR-003](ADR-003-model-and-index-versioning.md).

Shadow comparison và migration đa dimension chưa được ghi nhận là khả năng đã hoàn thành trong luồng này.

## Rollback strategy

Rollback sang index cũ chỉ được chấp nhận nếu còn thỏa điều kiện corpus, vector và model configuration; không phải đổi pointer vô điều kiện.

`KnowledgeRetrievalService` thử FAQ đã review trước luồng embedding/index. Khi phải retrieval hybrid mà query embedding lỗi hoặc sai dimension, service ghi nhận `EMBEDDING_FAILED`; chưa có fallback tự động sang pure lexical. Không dùng hướng dẫn cũ “tắt vector bằng feature flag để giữ lexical” như một khả năng runtime đã có.

## Giới hạn còn lại

Rà soát source chưa kết luận khả năng chịu tải hoặc cấu hình HNSW tối ưu. Retention index cũ và phương án đổi dimension cần quyết định triển khai riêng.

## Nguồn đối chiếu

- [Extension/schema](../../../../../src/main/resources/db/migration/V20261203160100__extensions_and_schemas.sql), [bảng AI/knowledge](../../../../../src/main/resources/db/migration/V20261203161200__google_ai_and_knowledge.sql), [constraints/indexes](../../../../../src/main/resources/db/migration/V20261203161300__audit_constraints_and_indexes.sql).
- [KnowledgeChunkRepository](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/ai/KnowledgeChunkRepository.java), [KnowledgeRetrievalService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeRetrievalService.java).
- [GeminiEmbeddingRequestMapper](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/ai/gemini/GeminiEmbeddingRequestMapper.java), [KnowledgeIndexVersionUseCaseImpl](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeIndexVersionUseCaseImpl.java).
