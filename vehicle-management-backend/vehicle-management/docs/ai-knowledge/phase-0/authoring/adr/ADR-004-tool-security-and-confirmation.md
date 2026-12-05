# ADR-004: Bảo mật tool, xác nhận và idempotency

- Trạng thái quyết định: `PROPOSED` (giữ nguyên; lần rà soát này không phê duyệt ADR).
- Trạng thái triển khai: `IMPLEMENTED_IN_CODE` trong phạm vi và giới hạn dưới đây; chưa xác nhận nghiệm thu production.
- Ngày ghi nhận ban đầu: 2026-09-14.
- Đối chiếu source: 2026-12-05, working tree tại HEAD `c8e681b21cf3120ba61e9aee555e20e5e162dc56`, có thay đổi chưa commit.
- Phạm vi xác minh: đọc source/test hiện có; không chạy lại test hoặc live trong lần cập nhật ADR này.

## Context and problem

Worker hiện hỗ trợ tool đọc tri thức và dữ liệu của chính người dùng, không còn chỉ search knowledge. Model output không có thẩm quyền cấp quyền hoặc thực hiện write. Tool ghi cần actor từ hệ thống, kiểm tra quyền khi thực thi, xác nhận và chống tạo trùng khi retry.

## Decision: registry and actor

Runtime dùng allowlist `AiToolRegistry`, với schema, loại tool, permission, validator, timeout, yêu cầu xác nhận và idempotency scope. Schema không cho additional properties; backend tiếp tục validate arguments. Bảy tool hiện hành:

| Tool | Loại | Permission bắt buộc |
| --- | --- | --- |
| `search_support_knowledge` | `READ_ONLY` | `SUPPORT_WIDGET_ACCESS_OWN` |
| `get_my_support_ticket` | `READ_ONLY` | `SUPPORT_TICKET_READ_OWN` |
| `list_my_support_tickets` | `READ_ONLY` | `SUPPORT_TICKET_READ_OWN` |
| `get_my_subscription_status` | `READ_ONLY` | `SUBSCRIPTION_READ_OWN` |
| `list_my_vehicles` | `READ_ONLY` | `CUSTOMER_VEHICLE_READ_OWN` |
| `list_my_parking_history` | `READ_ONLY` | `PARKING_SESSION_READ_OWN` |
| `create_support_ticket` | `WRITE` | `SUPPORT_TICKET_CREATE_OWN` |

Actor được bind từ sender/requestedBy đã persist, không lấy account ID từ model/frontend. `AssistantActorScope` phục hồi/xóa context trong `finally`. Orchestrator giới hạn declaration theo intent; `AiToolExecutionService` kiểm tra permission và arguments. Tool đọc kiểm tra ownership trực tiếp hoặc qua business use case; định dạng đầu ra có che biển số và loại dữ liệu như ảnh/URL riêng tư.

## Decision: read and write paths

`executeFromAssistantWorker` chỉ dispatch tool đọc đã đăng ký; write phải qua xác nhận ở request người dùng. Câu hỏi cá nhân đơn giản còn có đường router gọi tool đọc theo kiểu dữ liệu xác định. Nếu nhánh `PERSONAL_DATA` cần tool mà model không gọi, hệ thống trả `TOOL_CALL_REQUIRED`, không tự nhận đã đọc dữ liệu.

Với yêu cầu tạo hỗ trợ thiếu thông tin, phản hồi model không có function call được thay bằng câu hỏi do backend tạo để thu thập category/title/content và giải thích bước xác nhận. Chưa tạo ticket từ câu hỏi này.

Khi có tool ghi hợp lệ, backend lưu actor, conversation, input message, arguments, idempotency key và trạng thái `AWAITING_CONFIRMATION`, rồi gửi action card. Registry khai báo timeout 8 giây cho tool đọc; `timeout` 10 phút của tool ghi được dùng làm hạn xác nhận, không phải giới hạn thời gian chạy thao tác ghi.

## Confirmation and replay handling

`AiToolCallUseCaseImpl.confirm` khóa bản ghi trong transaction, kiểm tra chủ sở hữu và tool ghi. Chỉ `AWAITING_CONFIRMATION` còn hạn được chuyển sang `EXECUTING`; quá hạn thành `EXPIRED`. Confirm lặp khi đã `SUCCEEDED`/`EXECUTING` trả bản ghi hiện có. Người dùng có thể deny khi trạng thái cho phép.

Backend lấy arguments đã lưu, không nhận payload mới từ frontend khi confirm. Khi execute vẫn kiểm tra lại quyền, arguments và nghiệp vụ. Kết quả thành `SUCCEEDED`/`FAILED`; audit lưu người/thời điểm xác nhận.

Tool call có idempotency key gắn input message/tool, unique constraint, pessimistic lock khi confirm và optimistic version trên entity. Tạo ticket còn kiểm tra conversation thuộc requester, trạng thái tài khoản/hỗ trợ và idempotency theo requester; DB có unique index tương ứng. Đây là chống replay trong luồng hiện tại, không phải bằng chứng exactly-once cho mọi hệ thống bên ngoài.

## Security boundaries and limits

`AiToolDefinition` chưa có trường version tool hoặc canonical payload hash riêng. Registry nằm trong code; chưa có cơ chế bật/tắt từng tool động. Assistant có cấu hình bật/tắt chung, không có kill switch riêng theo tool được xác lập trong luồng này.

Allowlist không có tool thanh toán, hoàn tiền, mở cổng hoặc thay đổi ví. API nghiệp vụ tồn tại không tự trở thành tool. Step-up authentication cho giao dịch tài chính, version/hash và mở rộng write tool cần quyết định riêng nếu triển khai sau này.

## Alternatives and rollback

Không cho model gọi REST tùy ý hoặc coi frontend confirmation là cấp quyền. Khi cần dừng assistant, dùng cấu hình assistant hiện có theo quy trình triển khai; thay đổi allowlist/write behavior cần thay code được duyệt. Không dựa vào kill switch theo tool chưa tồn tại.

## Nguồn đối chiếu

- [AiToolRegistry](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java), [AiToolDefinition](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolDefinition.java), [AiToolExecutionService](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AiToolExecutionService.java).
- [AssistantActorScope](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/security/assistant/AssistantActorScope.java), [AssistantOrchestrator](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AssistantOrchestrator.java), [AiToolCallUseCaseImpl](../../../../../src/main/java/com/ban/vehicle_management/application/ai/service/AiToolCallUseCaseImpl.java).
- [SupportTicketUseCaseImpl](../../../../../src/main/java/com/ban/vehicle_management/application/operations/supportticket/usecase/SupportTicketUseCaseImpl.java), [constraints/indexes](../../../../../src/main/resources/db/migration/V20261203161300__audit_constraints_and_indexes.sql).
- Test source: [AiToolRegistryTest](../../../../../src/test/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistryTest.java), [AiToolCallUseCaseImplTest](../../../../../src/test/java/com/ban/vehicle_management/application/ai/service/AiToolCallUseCaseImplTest.java), [AssistantOrchestratorTest](../../../../../src/test/java/com/ban/vehicle_management/application/ai/service/AssistantOrchestratorTest.java).
