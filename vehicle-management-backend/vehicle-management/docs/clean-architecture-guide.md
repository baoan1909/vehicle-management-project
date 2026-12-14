# Clean Architecture Guide

Cập nhật theo repository ngày **06/12/2026**. Đây là chuẩn kiến trúc cho phát triển tiếp; thông tin triển khai nằm trong code, Flyway và cấu hình được dẫn ở cuối tài liệu. Không coi các tên lớp minh họa trong phần hướng dẫn là API đã tồn tại.

Đọc cùng [coding standard](backend-coding-standard.md), [cấu trúc package và phân quyền](package-structure.md), [nghiệp vụ và vận hành](project-business-and-operations-guide.md). Bộ tài liệu này mô tả phiên bản đang có, không phải yêu cầu nâng thư viện lên bản phát hành mới nhất.

## 1. Purpose

This document defines the architecture guide for backend modules in `vehicle-management`, based on the PostgreSQL schema and reference data in `src/main/resources/db/migration/`.

Use this file for:

- deciding module boundaries
- deciding layer responsibilities
- deciding when a module can stay lightweight
- deciding when domain models are required
- deciding when ports and adapters are needed

For code-level conventions, also read:

- `docs/backend-coding-standard.md`

## 2. Architecture goal

The goal is not to create unnecessary layers.

The goal is to separate:

- delivery concerns
- business concerns
- persistence concerns
- integration concerns

## 3. Current business module map from the schema

The database already groups the system by business schemas.
The architecture should follow those boundaries whenever practical.

### IAM

Tables:

- `iam.roles`
- `iam.permissions`
- `iam.accounts`
- `iam.role_permissions`
- `iam.account_status_history`

Main concern:

- authentication
- authorization
- account state

### People

Tables:

- `people.user_profiles`
- `people.customers`
- `people.employees`
- `people.customer_vehicles`

Main concern:

- personal profile
- customer-specific business data
- employee-specific business data
- customer-owned vehicles
- customer approval workflow and customer operational active or inactive lifecycle as separate concerns

### Catalog

Tables:

- `catalog.vehicle_types`
- `catalog.ticket_types`
- `catalog.card_types`
- `catalog.price_plans`
- `catalog.price_rules`
- `catalog.holiday_calendar`

Main concern:

- lookup catalogs
- pricing configuration

### Access control

Tables:

- `access_control.cards`
- `access_control.subscriptions`
- `access_control.lost_card_reports`

Main concern:

- physical card lifecycle
- subscription and registered ticket lifecycle
- lost card reporting and handling

### Parking

Tables:

- `parking.parking_lots`
- `parking.zones`
- `parking.parking_spaces`
- `parking.lanes`
- `parking.parking_sessions`
- `parking.parking_events`

Main concern:

- parking topology
- ingress and egress
- real parking sessions
- camera and lane events

### Billing

Tables:

- `billing.invoices`
- `billing.payments`

Main concern:

- invoice lifecycle
- payment recording

### Operations

Tables:

- `operations.shifts`
- `operations.shift_assignments`
- `operations.approval_requests`
- `operations.support_ticket_categories`
- `operations.support_tickets`
- `operations.chat_conversations`
- `operations.chat_conversation_members`
- `operations.chat_messages`
- `operations.chat_message_attachments`

Main concern:

- shift operations
- operational approval
- support workflows
- online chat between internal staff and between staff and customers
- chat files and context links to operational records such as support tickets, parking sessions, invoices, payments, and lost card reports

### Hardware

Tables:

- `hardware.devices`

Main concern:

- physical device registry
- heartbeat and operational status

### Notification

Tables:

- `notification.notifications`

Main concern:

- outbound notification workflow

### Audit

Tables:

- `audit.audit_logs`

Main concern:

- cross-module auditing and traceability

## 4. Layer responsibilities

### Controller

Responsible for:

- HTTP request and response
- request validation trigger
- calling application use case
- schema-first delivery package organization in `entrypoint.controller.<schema>`
- using request and response DTOs from `entrypoint.dto.<schema>.<table>.request` and `entrypoint.dto.<schema>.<table>.response`

Must not contain:

- business rules
- repository logic
- persistence details

Package note:

- keep controllers grouped by schema under `entrypoint.controller`
- keep API DTOs grouped by schema under `entrypoint.dto`
- do not nest DTO packages inside controller packages

### Application

Responsible for:

- use case orchestration
- transaction boundary
- coordination across ports
- invoking domain models and domain services
- authorization checks at use case level

### Domain

Responsible for:

- business rules
- invariants
- policies
- state transitions
- domain services
- domain models

### Infrastructure

Responsible for:

- persistence adapters
- JPA repositories and entities
- security integration
- storage integration
- external services

## 5. Preferred flow

For non-trivial modules:

Controller
-> Request DTO
-> Application use case
-> Domain model or domain service
-> Output port
-> Infrastructure adapter
-> Persistence

In this repository, the delivery layer package layout should normally look like:

- `entrypoint.controller.<schema>`
- `entrypoint.dto.<schema>.<table>.request`
- `entrypoint.dto.<schema>.<table>.response`

## 6. Which modules can stay lightweight

The following parts are mostly configuration-oriented and can usually stay lightweight if the task is simple CRUD:

- `catalog.vehicle_types`
- `catalog.ticket_types`
- `catalog.card_types`
- `catalog.holiday_calendar`
- simple maintenance on `parking.parking_lots`, `parking.zones`, `parking.parking_spaces`, `parking.lanes`
- simple maintenance on `hardware.devices`

Typical structure for these:

- controller
- application use case
- persistence adapter

Rich domain modeling is not mandatory unless new complex rules appear.

## 7. Which modules should be treated as non-trivial

The following areas should not collapse into one CRUD-style service:

- `iam.accounts`, `iam.roles`, `iam.permissions`, `iam.role_permissions`
- `access_control.cards`
- `access_control.subscriptions`
- `access_control.lost_card_reports`
- `parking.parking_sessions`
- `parking.parking_events`
- `billing.invoices`
- `billing.payments`
- `operations.shifts`
- `operations.approval_requests`
- `operations.support_tickets`
- `operations.chat_conversations`
- `operations.chat_messages`

These modules contain or are expected to contain:

- business state transitions
- approval logic
- pricing logic
- operational control
- participant-based access control
- file and context-link handling
- audit-sensitive behavior

## 8. Domain-driven guidance for important flows

### 8.1. IAM and authorization

Roles supply permission grants through the following tables; business actions are authorized by effective permissions, account prerequisites and resource scope:

- `iam.roles`
- `iam.permissions`
- `iam.role_permissions`
- `iam.accounts`

Architecture implication:

- permission resolution is not trivial enough to be scattered
- keep authorization logic centralized
- do not invent account-level permission override logic unless the schema changes

Good candidates:

- `AuthorizationProfile`
- `PermissionResolver`
- `AccountStatusPolicy`

### 8.2. Card lifecycle

`access_control.cards` is not a trivial lookup.

Its status values already imply lifecycle:

- `AVAILABLE`
- `RESERVED`
- `ASSIGNED`
- `IN_USE`
- `LOST`
- `BLOCKED`
- `RETIRED`

Architecture implication:

- card assignment
- card blocking
- lost-card transition
- retirement

should live in domain logic, not in controllers.

Current state machine for `access_control.cards`:

```mermaid
stateDiagram-v2
    [*] --> AVAILABLE : create
    AVAILABLE --> RESERVED : reserve
    RESERVED --> ASSIGNED : assignReserved
    RESERVED --> AVAILABLE : release
    AVAILABLE --> ASSIGNED : assign
    ASSIGNED --> IN_USE : markInUse
    IN_USE --> ASSIGNED : registered checkout

    ASSIGNED --> AVAILABLE : release
    IN_USE --> AVAILABLE : release
    BLOCKED --> AVAILABLE : unblock/restore
    BLOCKED --> RESERVED : unblock/restore
    BLOCKED --> ASSIGNED : unblock/restore
    BLOCKED --> IN_USE : unblock/restore

    AVAILABLE --> BLOCKED : block
    RESERVED --> BLOCKED : block
    ASSIGNED --> BLOCKED : block
    IN_USE --> BLOCKED : block

    AVAILABLE --> LOST : markLost
    RESERVED --> LOST : markLost
    ASSIGNED --> LOST : markLost
    IN_USE --> LOST : markLost
    BLOCKED --> LOST : markLost

    AVAILABLE --> RETIRED : retire
    RESERVED --> RETIRED : retire after business guards
    ASSIGNED --> RETIRED : retire
    BLOCKED --> RETIRED : retire
    LOST --> RETIRED : retire
    LOST --> AVAILABLE : recover after inspection
```

Practical interpretation:

- `AVAILABLE` means the card is ready to be assigned or reused.
- `RESERVED` means the card is held by a pending workflow; it is not available for another assignment.
- `ASSIGNED` means the card has been issued but is not yet actively used in an operational parking flow.
- `IN_USE` means the card is currently participating in an active operational flow and must not be retired directly.
- `BLOCKED` is a temporary control state and returns to the status captured before it was blocked.
- `LOST` describes an incident state and can return to `AVAILABLE` only through the explicit inspection-and-recovery workflow. `RETIRED` is the terminal lifecycle state that permanently removes the card from normal operation.
- Physical damage is recorded as the retirement reason; it is not a separate card status.

Implementation notes for the current codebase:

- `delete` on cards should map to `RETIRED`, not hard delete by default.
- `retire` must be blocked when the card is still in active business flow such as open parking session, active subscription, or open lost-card report.
- `ASSIGNED` and `IN_USE` are lifecycle transitions and should not be mixed into a generic metadata update request.

### 8.3. Subscription lifecycle

`access_control.subscriptions` connects:

- customer
- customer vehicle
- card
- ticket type
- price rule
- approval
- validity period

Architecture implication:

- creation, approval, activation, expiry, rejection, cancellation

should be modeled as a business flow.

This module deserves:

- use cases
- domain validation
- repository ports

### 8.4. Parking session flow

`parking.parking_sessions` and `parking.parking_events` are core operational aggregates.

Important concerns:

- check-in
- check-out
- lost-card escalation
- session closing
- event recording
- captured plate evidence
- lane actor tracking

Architecture implication:

- do not implement this as plain insert/update endpoints
- use dedicated check-in and check-out use cases
- keep pricing and session state rules in domain or domain-supporting application use cases

### 8.5. Billing flow

`billing.invoices` and `billing.payments` are separate business concerns.

Architecture implication:

- invoice generation
- payment capture
- invoice paid-state transition
- refund or cancellation handling

must not be buried inside controller or repository logic.

### 8.6. Shift and approval flow

`operations.shifts`, `operations.shift_assignments`, and `operations.approval_requests` are operational workflows.

Architecture implication:

- opening and closing shifts
- assigning employees
- approving subscriptions or other target records

should be implemented as explicit use cases.

## 9. Ports

Use ports when:

- you want application independent from infrastructure
- you want easier testing
- you want easier substitution of persistence or integrations

Typical ports in this project:

- `CurrentUserPort`
- `AccountRepositoryPort`
- `RoleRepositoryPort`
- `PermissionRepositoryPort`
- `UserProfileRepositoryPort`
- `CustomerRepositoryPort`
- `EmployeeRepositoryPort`
- `CardRepositoryPort`
- `SubscriptionRepositoryPort`
- `LostCardReportRepositoryPort`
- `ParkingSessionRepositoryPort`
- `ParkingEventRepositoryPort`
- `InvoiceRepositoryPort`
- `PaymentRepositoryPort`
- `ShiftRepositoryPort`
- `ApprovalRequestRepositoryPort`
- `NotificationPort`
- `AuditLogPort`

## 10. Adapters

Adapters implement ports.

Examples:

- `CurrentUserSecurityAdapter`
- `AccountPersistenceAdapter`
- `SubscriptionPersistenceAdapter`
- `ParkingSessionPersistenceAdapter`
- `AuditLogPersistenceAdapter`

Do not create one identical adapter per feature if the behavior is shared.

Persistence package note for this repository:

- JPA entities live under `infrastructure.persistence.database.entity.<schema>`
- Spring Data repositories live under `infrastructure.persistence.database.repository.<schema>`
- JPA specification builders live under `infrastructure.persistence.database.specification.<schema>`
- persistence adapters live under `infrastructure.persistence.adapter.<schema>`
- Specification folders should contain real specification classes only. Do not add placeholder files purely to keep empty schema folders in version control.

## 11. Domain model versus entity boundary

Keep these distinct:

- request and response DTOs
- domain models
- persistence entities

JPA entities belong to persistence.
Domain models belong to business behavior.

Do not put complex session, subscription, or authorization rules directly into persistence entities.

## 12. PostgreSQL-specific architecture alignment

The architecture must respect the actual PostgreSQL design:

- UUID-based identifiers
- `TIMESTAMPTZ` semantics
- `CITEXT` intent for account email
- `JSONB` for flexible device config and audit snapshots
- trigger-driven `updated_at` maintenance in the schema

Application and infrastructure design should not fight these database decisions.

## 13. Practical guidance for this repository

Apply architecture proportionally:

- do not over-engineer simple catalog CRUD
- do not under-engineer parking, access-control, billing, and IAM flows

When in doubt:

1. read the nearest schema section in `src/main/resources/db/migration/`
2. identify whether the table models state or just metadata
3. if it models state, prefer explicit use cases and domain rules

## 14. How to use this file with the coding standard

When starting a module:

1. Read this file to choose the right module shape
2. Read `docs/backend-coding-standard.md` to apply naming, mapping, entity, repository, and testing conventions

If there is conflict:

- architecture decisions follow `docs/clean-architecture-guide.md`
- code-level conventions follow `docs/backend-coding-standard.md`

## 15. Bản đồ kiến trúc hiện tại và nguồn dữ liệu

Mục 3 là nhóm nghiệp vụ, không phải danh sách bảng đầy đủ. Bổ sung hiện tại:

| Boundary | Trách nhiệm bổ sung |
| --- | --- |
| IAM/People | Organization/membership, phân công bãi, effective access, lifecycle/approval và avatar moderation |
| Catalog/Parking | Partner DRAFT catalog, phục vụ từng bãi, readiness/topology, hold/reservation/allocation |
| Billing | Wallet/top-up/ledger/custody, revenue allocation và reconciliation tách invoice/payment |
| Operations | Support requester/assistant/direct boundaries, guest security, ca và approval |
| AI | Knowledge source/version/chunk/index, authorized retrieval, model routing, tool confirmation/audit |
| Reference | Địa giới hiện hành/legacy và ánh xạ candidate; không dựa JSON tĩnh frontend |
| Notification | Delivery/read state, user guides/audience, post-onboarding readiness |

Đặt file theo [package map](package-structure.md); luồng chi tiết tại [nghiệp vụ](project-business-and-operations-guide.md). Schema ở [Flyway](../src/main/resources/db/migration), build ở [pom](../pom.xml), switches ở [application.yaml](../src/main/resources/application.yaml).

## 16. Luồng yêu cầu và hướng phụ thuộc

```mermaid
flowchart LR
    C[HTTP Controller / Converter] --> I[Application Input Port]
    I --> U[Use Case / Guard]
    U --> D[Domain Policy / Model]
    U --> O[Application Output Port]
    A[Infrastructure Adapter] -. implements .-> O
    A --> R[Spring Data Repository / External SDK]
```

Luồng gọi runtime không cấp quyền import ngược. Application phụ thuộc port, không SDK/JPA adapter; adapter triển khai port và dịch dữ liệu persistence/provider. Domain giữ invariant; application điều phối actor, scope, transaction và nhiều aggregate; controller chỉ transport/mapping qua mapper.

Module đơn giản có thể nhẹ, không tạo mọi layer chỉ để đủ hình vẽ. Module nhiều trạng thái như card/subscription/session/payment/support không rút thành generic CRUD. Port giúp kiểm tra use case không cần provider thật.

## 17. Authorization xuyên suốt

Quyết định gồm identity, effective action permission, lifecycle, organization/bãi/ca/ownership và resource state. Hành vi mới không kiểm tra tên role. Sáu role và ngoại lệ hiện hữu ghi tại [permission guide](package-structure.md#authorization).

Guard feature tái sử dụng policy thay vì sao chép permission/status resolution vào controller/scheduler/tool. HTTP, worker hay AI tool đều phải qua authorization tương ứng. Public capability/callback có authentication riêng.

Giới hạn tập dữ liệu theo quyền trước pagination/ranking phù hợp. UI filtering hoặc bỏ row sau query không thay backend isolation. List/detail/write/citation/file read cùng scope. Platform scope không tự cấp action, quyền đọc không tự cấp ghi.

## 18. Transaction và integration consistency

Use case định nghĩa unit of work DB; repository khai báo query/lock/constraint. Quyết định dựa tài nguyên có thể thay đổi phải recheck dưới khóa/uniqueness phù hợp. Preview hoặc `exists` trước transaction không bảo đảm cạnh tranh.

MinIO/Keycloak/Gemini/OCR/payment provider/RabbitMQ không chung ACID transaction PostgreSQL. Mỗi integration cần timeout/retry/idempotency/recovery/compensation rõ. Publish sau commit tránh sự kiện của dữ liệu rollback nhưng vẫn có cửa sổ mất sự kiện; không ghi outbox/exactly-once là đã có.

Nguồn sự thật: PostgreSQL cho state/quan hệ/ledger, MinIO cho byte file, Keycloak cho identity credentials, provider cho giao dịch ngoài được xác minh, REST cho history sau reconnect. Redis tối ưu AI nhưng guest security có fail-closed riêng. UI/realtime/model text không tự xác nhận payment hoặc đổi state.

## 19. Luồng liên module cần giữ

- Partner approval/tạo organization → catalog DRAFT seed một lần → publish dependencies → bật dịch vụ từng bãi → activation readiness.
- Subscription → approval/payment/card/space/validity theo state → ACTIVE. Quote/preview/QR không tự hoàn tất.
- Check-in → guard bãi/ca/làn/thẻ/xe/chỗ → hold/lock → session/event/ảnh private. Check-out → xác minh phiên/biển số/nghĩa vụ → payment truth nếu cần → completion/release.
- Requester/assistant → ticket workflow → người xử lý/direct conversation. Membership/context link không tự cấp quyền tài nguyên khác.
- AI FAQ/retrieval/tool → authorized corpus/business port → citations/summary → confirm write tool. Model không tự chọn owner hoặc gọi tài chính/cổng ngoài registry.

Invariant/failure path thuộc module owner, không gom mọi nghiệp vụ vào orchestration controller hoặc “common service”. Tái dùng use case qua port thay vì query bảng module khác để vượt policy.

## 20. Tiêu chí thay đổi kiến trúc

Trước sửa boundary: nêu nghiệp vụ, aggregate owner, dữ liệu/state thay đổi, quyền/scope, compatibility và phục hồi. Thêm layer/queue/cache khi có nhu cầu kiểm chứng được. Giữ query ownership, MapStruct, UUID/Instant và migration append-only.

Sau sửa: kiểm tra domain/use case/auth/concurrency/persistence/provider tùy phạm vi, cập nhật guide sở hữu. Tách đã có/đề xuất/lỗi còn lại. [Payment](payment-methods-guide.md) ghi ZaloPay chưa có/VNPay return gap; [storage](minio-guide.md) và [realtime](project-business-and-operations-guide.md#realtime) ghi giới hạn consistency. Guide mới không chứng nhận các khoảng trống đã sửa.

Sáu ADR và evidence AI là artifact độc lập. Quyết định mới cần quy trình/task riêng; không sửa lịch sử nghiệm thu để khớp mô tả kiến trúc mới.
