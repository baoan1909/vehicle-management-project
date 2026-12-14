# ADR-005: Quản trị tri thức theo permission, không hard-code role

- Trạng thái quyết định: `PROPOSED` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-09-14.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: API/use case và frontend quản trị AI knowledge; không khái quát thành mọi phân hệ đều không kiểm tra role. Không chạy lại test/live.

## Context and problem

IAM hiện dùng role, permission và `role_permissions`. Source đã tách permission đọc, quản lý, duyệt và reindex; đây không còn là đề xuất cho phase sau. UI chỉ ẩn/hiện hành động; backend kiểm tra effective permission độc lập.

## Decision: administration capabilities

Controller và use case dùng các permission sau:

| Capability | Permission |
| --- | --- |
| Đọc source/document/index/job quản trị | `AI_KNOWLEDGE_READ_ALL` |
| Tạo/sửa/deactivate/reactivate source, upload document, tạo/build index | `AI_KNOWLEDGE_MANAGE_ALL` |
| Publish/reject/archive document; activate/rollback index | `AI_KNOWLEDGE_APPROVE_ALL` |
| Yêu cầu reindex document | `AI_KNOWLEDGE_REINDEX_ALL` |

Route frontend quản trị yêu cầu `READ_ALL`; các tab kiểm tra riêng manage/approve/reindex cho nút hành động. Backend kiểm tra permission từng endpoint/use case. Tài khoản có manage nhưng thiếu read có thể không vào được route UI dù một API thao tác riêng kiểm tra manage.

Permission được seed và gán qua IAM hiện hữu; không thêm `account_permissions` riêng cho knowledge. Tên role không thay effective permission ở những điểm kiểm tra này.

## Decision: retrieval scopes

`KnowledgeAccessContextResolver` ánh xạ context đáng tin sang scopes:

- `PUBLIC` luôn có, kể cả anonymous hoặc permission set rỗng.
- Có một trong `READ_ALL`, `MANAGE_ALL`, `APPROVE_ALL`, `REINDEX_ALL` thì thêm `CUSTOMER`, `EMPLOYEE`, `ADMIN`.
- Nếu không thuộc nhóm trên, permission đọc customer/employee chỉ thêm scope tương ứng.
- `TENANT_PRIVATE` chỉ thêm khi có permission tenant tương ứng và tenant ID do ứng dụng bind. Query/model không được tự chọn tenant để mở quyền.

Retrieval SQL lọc scope/tenant, trạng thái, review, hiệu lực và document/index version trước ranking theo [ADR-002](ADR-002-hybrid-retrieval.md). Quyền đọc knowledge không cấp quyền đọc dữ liệu cá nhân hoặc gọi API nghiệp vụ; tool vẫn kiểm tra quyền/ownership theo [ADR-004](ADR-004-tool-security-and-confirmation.md).

## Publishing and separation of duties

`publishDocument` yêu cầu `APPROVE_ALL`, tài liệu ở `REVIEW` và đủ embedding coverage; ghi reviewer, chuyển chunk phù hợp sang `READY` rồi bảo đảm có candidate index tự động.

Chưa có guard buộc reviewer khác uploader. Một tài khoản có thể được gán cả manage và approve. Tách permission hỗ trợ phân nhiệm nhưng chưa cưỡng chế quy tắc hai người độc lập duyệt. Nếu cần, phải có yêu cầu/triển khai riêng, không chỉ thay lời ADR.

## Alternatives and consequences

Hard-code role trong mỗi Java/React action hoặc chỉ chặn frontend gây lệch authorization và khó phân nhiệm. Permission phù hợp IAM hiện hữu, nhưng người vận hành vẫn cần quản lý assignments và quyền thực tế.

Scope tenant đã có trong resolver/repository; lần rà soát này không xác nhận mọi luồng ứng dụng đã bind tenant end-to-end. Trạng thái account và ownership nghiệp vụ vẫn phải kiểm tra độc lập với quyền quản trị knowledge.

## Data migration and rollback

Migration hiện hành đã có permission đọc/quản lý/duyệt/reindex và assignments theo schema IAM. Lần cập nhật ADR không tạo/sửa migration. Thu hồi assignment qua IAM làm mất capability tương ứng khi effective permissions được cập nhật; quyền đọc `PUBLIC` vẫn theo chính sách public, không phải mọi retrieval đều bị chặn khi thiếu permission quản trị.

## Nguồn đối chiếu

- [KnowledgeSourceController](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/ai/KnowledgeSourceController.java), [KnowledgeDocumentController](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/ai/KnowledgeDocumentController.java), [KnowledgeIndexVersionController](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/ai/KnowledgeIndexVersionController.java).
- [KnowledgeDocumentUseCaseImpl](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeDocumentUseCaseImpl.java), [KnowledgeAccessContextResolver](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeAccessContextResolver.java), [CurrentAccountSecurityAdapter](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/security/adapter/CurrentAccountSecurityAdapter.java).
- [Seed IAM hiện hành](../../../../../src/main/resources/db/migration/V20261203161400__seed_security_reference_data.sql).
- Frontend: [routePermissions](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/app/routePermissions.ts), [KnowledgeDocumentsTab](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/ai/pages/components/KnowledgeDocumentsTab.tsx), [KnowledgeIndexVersionsTab](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/ai/pages/components/KnowledgeIndexVersionsTab.tsx).
