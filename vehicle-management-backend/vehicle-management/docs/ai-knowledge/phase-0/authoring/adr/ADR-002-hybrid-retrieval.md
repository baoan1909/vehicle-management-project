# ADR-002: Hybrid retrieval vector + lexical

- Trạng thái quyết định: `PROPOSED` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-09-14.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: đọc source; không chạy lại test hoặc live trong lần cập nhật ADR này.

## Context

`KnowledgeChunkRepository.hybridSearch` đã có vector và lexical cùng weighted Reciprocal Rank Fusion (RRF). Mô tả cũ “chỉ có ts_rank” không còn đúng. Service còn có FAQ đã review trả đáp án trực tiếp.

## Decision

Giữ thứ tự xử lý hiện hành:

1. Chuẩn hóa/che dữ liệu nhạy cảm của query, xác lập scope/tenant. Với câu hỏi đủ điều kiện `STATIC_KNOWLEDGE`, tìm FAQ đã review trước khi yêu cầu query embedding hoặc active index.
2. FAQ hợp lệ trả canonical answer và source snapshot qua `COMMON_FAQ`; đáp án xung đột đi vào `COMMON_CONFLICT`. Không bắt buộc Google viết lại FAQ. Lỗi lookup FAQ được ghi nhận là lỗi retrieval.
3. Không có FAQ phù hợp thì kiểm tra cấu hình embedding/active index tương thích rồi tạo query embedding. Lỗi embedding không tự chuyển sang pure lexical.
4. Trong mỗi truy vấn hybrid SQL, dùng corpus đã lọc quyền/trạng thái/phiên bản cho nhánh cosine và full-text qua `immutable_unaccent`/`plainto_tsquery('simple', ...)`.
5. Hợp nhất theo chunk bằng tổng `weightVector / (k + vectorRank)` và `weightLexical / (k + lexicalRank)` của các nhánh có ứng viên; giới hạn chunk mỗi tài liệu và lấy top-k.
6. Service có thể bổ sung query facet có giới hạn, gom ứng viên rồi dùng `HybridEvidenceSelector` chọn theo độ liên quan, chống trùng và giới hạn theo tài liệu. Đây là heuristic; chưa có cross-encoder/LLM reranker chuyên biệt trong luồng này.

Hai nhánh trong một lần gọi SQL dùng chung corpus. Các lần gọi facet là truy vấn riêng; không khẳng định tất cả chạy trong cùng một DB snapshot.

## Configuration and observability

Mặc định `RetrievalProperties`: final top-k 5, mỗi nhánh 20 ứng viên, tối đa 3 chunk/tài liệu, hằng số RRF 60, trọng số vector 0.6/lexical 0.4. Ngưỡng ứng viên là vector 0.15/lexical 0.01. Đây là mặc định source, không phải xác nhận cấu hình hiệu lực mọi môi trường.

Bộ tính confidence có ngưỡng grounded 0.80/caution 0.55 riêng; confidence hoặc RRF không phải tỷ lệ trả lời đúng. Audit lưu điểm/hạng nhánh, hạng cuối, policy/threshold/index/context, latency và thông tin facet. Cache key phân biệt index/checksum, policy, scope, tenant và query.

## Security impact

Không tìm rộng rồi lọc quyền sau ranking. Corpus áp dụng review, hiệu lực, phiên bản, scope và tenant theo [ADR-001](ADR-001-rag-and-pgvector.md) và [ADR-005](ADR-005-permission-driven-knowledge-governance.md).

FAQ có bước kiểm tra fingerprint nguồn; cache/citation còn được kiểm tra theo luồng sử dụng. `GroundedContextPack` phân biệt bằng chứng với chỉ dẫn, output validator kiểm tra schema/citation/claim. Những kiểm tra này không chứng minh câu trả lời đúng và đủ về nghiệp vụ.

## Alternatives and consequences

Vector-only bỏ lợi thế từ khóa chính xác; lexical-only hạn chế cách hỏi tương đương. Provider File Search chưa thay repository hiện hành. RRF tránh cộng trực tiếp hai thang điểm khác nhau, nhưng facet/heuristic vẫn có thể chọn sai hoặc thiếu đoạn. Cần đo riêng từng tài liệu, nhóm ngôn ngữ và loại câu hỏi.

## Data migration and rollback

Thay retrieval không tự sửa nội dung AI. Đổi embedding model/index theo [ADR-003](ADR-003-model-and-index-versioning.md); thay policy/threshold cần version cache tương ứng và lượt đo mới.

FAQ có cấu hình bật/tắt riêng. Service không có fallback pure lexical tự động khi embedding lỗi. Khôi phục cấu hình phải theo phiên bản đã kiểm chứng, không dựa vào feature flag “tắt vector/reranker” chưa triển khai.

## Bằng chứng và giới hạn

[Báo cáo 1.824 câu](../evaluation/evidence/full-1824-20261204/FINAL_PRIMARY_REPORT.vi.md) và [báo cáo 192 câu candidate-02](../evaluation/evidence/unseen-192-20261205/cohorts/candidate-02-independent-reasoning/REPORT.vi.md) giữ nguyên. Bộ 1.824 có nhiều cohort, không phải một lượt đóng băng toàn bộ trên code cuối. Báo cáo còn ghi nhận tiêu chí chưa đạt; cập nhật ADR không tạo kết quả nghiệm thu mới.

## Nguồn đối chiếu

- [KnowledgeChunkRepository](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/ai/KnowledgeChunkRepository.java), [KnowledgeRetrievalService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeRetrievalService.java).
- [CommonKnowledgeService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/CommonKnowledgeService.java), [RetrievalProperties](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/RetrievalProperties.java).
- [HybridEvidenceSelector](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/HybridEvidenceSelector.java), [GroundedContextPack](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/GroundedContextPack.java), [AssistantOutputValidator](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/model/AssistantOutputValidator.java), [AiCacheKeyFactory](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/cache/AiCacheKeyFactory.java).
