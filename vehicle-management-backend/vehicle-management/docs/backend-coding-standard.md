# Backend Coding Standard

Cập nhật **06/12/2026** theo code hiện tại. Giữ các quy ước chi tiết đang dùng; phần bổ sung cuối tài liệu quy định permission, giao dịch, API thời gian và kiểm chứng khi phát triển tiếp. Đọc cùng [kiến trúc](clean-architecture-guide.md), [package và quyền](package-structure.md), [nghiệp vụ](project-business-and-operations-guide.md).

## 1. Purpose

This document defines code-level conventions for the backend implementation of `vehicle-management`.

Use this file for:

- package naming
- class naming
- DTO naming
- MapStruct usage
- entity and repository rules
- PostgreSQL persistence conventions
- testing expectations

For architecture and module boundary decisions, also read:

- `docs/clean-architecture-guide.md`

## 2. General principles

This backend serves a vehicle management platform and must remain readable, testable, scalable, and consistent across modules.

Priorities:

1. Correctness
2. Maintainability
3. Reuse
4. Clear boundaries
5. Performance-aware design

## 2.1. Text validation rule

Validate request/domain text before persistence, not only at the database boundary.

Rules:

- for columns backed by `VARCHAR(n)`, enforce the same maximum length in domain or application validation
- reject ISO control characters in normal business text unless the feature explicitly needs them
- reject raw `<` and `>` in ordinary text fields unless the feature explicitly allows rich content
- code-like fields should prefer uppercase letters, digits, underscore, and hyphen only
- phone-like fields should accept only digits with an optional leading `+`
- identifier-like fields such as citizen/identity card numbers should accept only letters and digits unless the schema defines a different format

Prefer shared reusable validation utilities instead of duplicating regex and length checks across policies.
When a validation rule matches the shared utility behavior, use `shared.utils.TextValidationUtils` instead of handwritten trim, regex, and max-length code in feature policies.

## 3. Module vocabulary must follow the schema

The codebase should use the same business language as the versioned PostgreSQL migrations in `src/main/resources/db/migration/`.

Preferred schema-aligned feature names:

- `iam.role`
- `iam.permission`
- `iam.account`
- `people.userprofile`
- `people.customer`
- `people.employee`
- `people.customervehicle`
- `catalog.vehicletype`
- `catalog.tickettype`
- `catalog.cardtype`
- `catalog.priceplan`
- `catalog.pricerule`
- `accesscontrol.card`
- `accesscontrol.subscription`
- `accesscontrol.lostcardreport`
- `parking.parkingsession`
- `parking.parkingevent`
- `billing.invoice`
- `billing.payment`
- `operations.shift`
- `operations.approvalrequest`
- `operations.supportticketcategory`
- `operations.supportticket`
- `operations.chatconversation`
- `operations.chatmessage`
- `operations.chatmessageattachment`
- `hardware.device`
- `notification.notification`
- `audit.auditlog`

Do not create service names based on old MySQL table names or deprecated concepts when the new PostgreSQL schema already defines a clearer name.

## 4. Package conventions

Preferred package structure:

- `entrypoint.controller.<schema>`
- `entrypoint.dto.<schema>.<table>.request`
- `entrypoint.dto.<schema>.<table>.response`
- `application.<schema>.<feature>.port.in`
- `application.<schema>.<feature>.port.out`
- `application.<schema>.<feature>.mapper`
- `application.<schema>.<feature>.usecase`
- `domain.<schema>.<feature>.model`
- `domain.<schema>.<feature>.service`
- `domain.<schema>.<feature>.policy`
- `infrastructure.persistence.database.entity.<schema>`
- `infrastructure.persistence.database.repository.<schema>`
- `infrastructure.persistence.database.specification.<schema>`
- `infrastructure.persistence.adapter.<schema>`
- `infrastructure.security`
- `infrastructure.mapper.<schema>`
- `shared.enumeration.<schema>` for enums that belong to a specific database schema or bounded context

Examples for this project:

- `entrypoint.controller.iam`
- `entrypoint.dto.people.userprofile.request`
- `application.iam.account.port.in`
- `domain.parking.parkingsession.model`
- `infrastructure.persistence.database.entity.accesscontrol`
- `infrastructure.persistence.database.repository.accesscontrol`
- `infrastructure.persistence.database.specification.accesscontrol`
- `infrastructure.persistence.adapter.catalog`

Keep package names schema-first and consistent with the current codebase naming, for example `accesscontrol` as the package form of the `access_control` database schema.

## 4.1. `package-info.java` rule

Use `package-info.java` only for package-level concerns.

Valid use cases:

- documenting the responsibility of a package with package-level JavaDoc
- defining package-level annotations when a framework or project convention needs them
- keeping important package roots visible in the repository when the module skeleton is created before concrete classes exist

Allowed contents:

- package declaration
- package JavaDoc
- package-level annotations

Do not use `package-info.java` for:

- business logic
- helper methods
- constants
- class declarations
- feature behavior of any kind

Recommended usage in this project:

- use it at important architectural roots such as `controller`, `application`, `domain`, `infrastructure`
- optionally use it at schema roots such as `application.iam` or `domain.parking` when package responsibilities need clarification
- do not create it for every leaf package unless it adds real documentation or package-level annotation value

If a package already contains enough concrete classes and its responsibility is obvious, `package-info.java` is optional.

## 5. DTO naming

Use explicit DTO names:

- `CreateXxxRequest`
- `UpdateXxxRequest`
- `XxxFilterRequest`
- `XxxResponse`
- `XxxAdminResponse`
- `XxxUserResponse`

Optional:

- `XxxSummaryResponse`
- `XxxDetailResponse`
- `XxxPageResponse`

Examples aligned with current schema:

- `CreateAccountRequest`
- `UpdateUserProfileRequest`
- `CardFilterRequest`
- `SubscriptionAdminResponse`
- `ParkingSessionDetailResponse`
- `LostCardReportAdminResponse`

Do not use vague names such as `XxxDto` when the actual intent is already known.

Use `XxxFilterRequest` when a `GET` list endpoint has several optional filter
fields and `@ModelAttribute` binding keeps the controller method clearer than
many separate `@RequestParam` arguments.

Request DTOs under `entrypoint.dto.<schema>.<table>.request` should normally be
implemented as Java `record` types. Prefer regular classes only when a concrete
framework-binding or serialization limitation requires mutable DTOs.

## 6. Use case naming

Preferred:

- `XxxPortIn` + `XxxUseCaseImpl`

If separating reads and writes:

- `XxxCommandUseCase`
- `XxxQueryUseCase`

Examples:

- `CreateAccountPortIn`
- `CheckInVehiclePortIn`
- `CloseShiftPortIn`
- `SubscriptionQueryPortIn`

Always define interface first, then implementation.

## 7. Controller rules

Controllers must:

- receive request
- trigger request validation
- call application use case
- return response DTOs
- stay under `entrypoint.controller.<schema>` and use DTOs from `entrypoint.dto.<schema>.<table>.request` and `entrypoint.dto.<schema>.<table>.response`

Controllers must not:

- contain core business logic
- declare helper, normalization, parsing, enrichment, validation, or response-building methods; every declared controller method must be an HTTP endpoint
- call repositories directly
- depend on output ports, persistence adapters, infrastructure services, JPA entities, `JdbcTemplate`, `EntityManager`, or `ObjectMapper`
- expose entities directly
- hardcode persistence or security rules
- accept or assemble raw `Map` payloads; callback payloads must use a typed immutable request/converter
- construct command/request/response DTOs manually, invoke response setters, or perform stream-based DTO mapping
- generate identifiers, read the current time, interpret workflow state, catch broad exceptions, or perform multi-source orchestration

Controllers should stay thin and predictable.

## 8. MapStruct rules

Always use MapStruct for mapping between layers.

Controller request/domain/command/result/response conversion must go through an injected
MapStruct mapper. Transport-only parsing belongs in an entrypoint converter; business
normalization, defaults, permission checks, and orchestration belong in application use cases or policies.

Preferred mapping flow for non-trivial modules:

- Request DTO -> Domain model
- Domain model -> Response DTO
- Domain model <-> Persistence Entity

Create separate mappers when useful:

- `XxxApiMapper`
- `XxxPersistenceMapper`

Place them by responsibility:

- API/request-response mappers under `application.<schema>.<feature>.mapper`
- persistence mappers under `infrastructure.mapper.<schema>`

Use:

- `@Mapper(componentModel = "spring")`
- `uses = {...}`
- `@AfterMapping`
- `@MappingTarget`

Do not map audit fields from request DTOs.

## 9. Manual mapping rule

Copying fields between request/response DTOs, application results, domain models,
persistence entities and repository projections must use MapStruct-generated mapping.
Do not replace a mapper with constructor, setter, builder or stream-based field copies.
`@AfterMapping`, default mapper methods and Java expressions must not become an escape
route for a handwritten field-copy block.

Business decisions, validation, state transitions, JSON parsing and calculated values
remain in their owning policy/use case/converter. Pass their results into a generated
mapper; changing a domain state is distinct from copying fields across layers.

## 10. Entity rule

JPA entities belong to persistence concerns.

Do not:

- expose entities directly to controllers
- place API serialization concerns in entities
- put non-trivial business logic inside entities

If audit is needed, use the shared audit abstraction adopted by the project.

Do not duplicate:

- `createdAt`
- `createdBy`
- `updatedAt`
- `updatedBy`

## 11. PostgreSQL persistence rule

The current schema is PostgreSQL-first.

Follow these rules:

- use `UUID` for identifiers
- use `Instant` for timestamp fields
- keep internal date/time data as `Instant`
- reuse `shared.utils.DateTimeUtils` for shared date/time parsing, formatting, and date-range conversion
- keep absolute API timestamps as `Instant`; Jackson formats them at the API boundary using the application zone. Use `DateTimeUtils` for explicit business date/range conversion, not to turn response timestamps into formatted strings
- for Vietnam date-based filtering and query boundaries, use `DateTimeUtils.startOfDayInVietnamInstant(...)`, `DateTimeUtils.startOfNextDayInVietnamInstant(...)`, and `DateTimeUtils.toVietnamLocalDate(...)`
- model case-insensitive emails consistently with the database `CITEXT` intent
- handle `JSONB`-backed fields with clear typed models or controlled mapping
- respect database defaults such as `gen_random_uuid()` and `now()`

Do not generate new entities with `Long` identifiers when the actual table uses `UUID`.

## 11.1. Database changes require a demonstrated need

Preserve the existing database schema and persisted data by default. Create a migration only when a concrete business requirement, integrity defect, compatibility issue, or measured performance problem genuinely requires a database change and the proposed change is appropriate for the current project.

- Inspect the current schema, migration history, repository queries, constraints, indexes, reference data and affected business flow first. Explain why the existing model cannot meet the requirement through an appropriate application, validation, mapping or query change.
- UI changes, DTO changes, refactoring, naming cleanup, speculative future features and failing tests are not sufficient reasons to change the database. Do not add tables, columns, indexes or migrations merely to make an implementation easier or bypass a failing check.
- Preserve database integrity. Reusing the schema must not become a workaround that permits invalid data; a necessary constraint, index or data correction remains a valid migration when supported by evidence. Index changes need query-plan or workload evidence rather than assumptions.
- Before creating SQL, record the problem, considered alternatives, affected objects/data, intended behavior and verification in the existing task or change description. Do not generate a separate report or planning file for each migration.
- Make the smallest coherent change that solves the demonstrated need. Reuse existing tables and domain concepts; avoid unrelated schema redesign, duplicate representations and destructive replacement of working structures.
- A dropped constraint, unique index, foreign key, column or table must have a specific justification. Identify the invariant being changed, any replacement protection and the effect on existing data. A code change alone does not justify removing database protection; check concurrent writes as well as the normal application path.
- Treat dropping a column/table, truncating rows and rewriting business/reference data as data-impacting changes. Preserve required historical data, define backfill or conversion where needed, and provide a suitable backup/recovery path before applying them. Dropping an index does not delete rows, but its integrity or performance effect still requires review.
- Once a database change is justified, implement it through Flyway. Do not replace a migration with Hibernate schema generation, ad hoc startup DDL, manual edits to the application database or edits to an already applied migration's checksum/history.
- Keep applied or frozen migrations immutable. A necessary correction goes into a forward migration; its version must follow its schema/data dependencies and be valid for the target environment's installed history. Verify both a fresh database and the supported upgrade path, including existing data and JPA schema validation.
- If necessity or compatibility cannot be demonstrated, keep the database unchanged and report the limitation. Do not manufacture a migration merely because the task touches persistence.

See the [PostgreSQL migration and rollout guide](postgresql17-pgvector-postgis-guide.md#11-backup-restore-migration-và-rollback) for operational checks after a change has met this requirement.

## 12. Status and enum rule

Application and domain enums must stay aligned with the actual schema constraints.

Place schema-related enums under `shared.enumeration.<schema>` instead of a flat shared enum package so the enum vocabulary stays aligned with the PostgreSQL schema map.

Important current status sets include:

- `people.user_profiles.status`: `ACTIVE`, `INACTIVE`, `SUSPENDED`, `DELETED`
- `iam.accounts.status`: `ACTIVE`, `LOCKED`, `DISABLED`, `PENDING`, `PENDING_DELETION`, `DELETED`
- `people.customers.status`: `ACTIVE`, `INACTIVE`, `DELETED`
- `people.customers.approval_status`: `PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED`
- `people.employees.status`: `ACTIVE`, `INACTIVE`, `SUSPENDED`, `DELETED`
- `access_control.cards.status`: `AVAILABLE`, `RESERVED`, `ASSIGNED`, `IN_USE`, `LOST`, `BLOCKED`, `RETIRED`
- `access_control.subscriptions.status`: `PENDING`, `PENDING_PAYMENT`, `PENDING_CARD`, `PENDING_SPACE`, `ACTIVE`, `EXPIRED`, `CANCELLED`, `REJECTED`, `TERMINATED`
- `parking.parking_sessions.status`: `OPEN`, `CLOSED`, `LOST_CARD`, `CANCELLED`
- `billing.invoices.status`: `UNPAID`, `PAID`, `CANCELLED`, `REFUNDED`
- `billing.payments.status`: `PENDING`, `SUCCESS`, `FAILED`, `REFUNDED`
- `operations.support_tickets.status`: `OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`
- `operations.chat_conversations.conversation_type`: `INTERNAL_DIRECT`, `INTERNAL_GROUP`, `CUSTOMER_DIRECT`, `ASSISTANT_SUPPORT`, `SUPPORT_REQUESTER_DIRECT`, `SUPPORT_TICKET`, `PARKING_SESSION`, `BILLING`, `LOST_CARD`, `SYSTEM_DIRECT`
- `operations.chat_conversations.status`: `ACTIVE`, `ARCHIVED`, `CLOSED`
- `operations.chat_conversation_members.member_role`: `OWNER`, `MEMBER`, `ASSIGNEE`, `OBSERVER`, `CUSTOMER`
- `operations.chat_conversation_members.status`: `ACTIVE`, `LEFT`, `REMOVED`, `BLOCKED`
- `operations.chat_messages.message_type`: `TEXT`, `IMAGE`, `FILE`, `SYSTEM`, `CONTEXT_CARD`, `ACTION_CARD`, `SUPPORT_REQUEST`, `ASSISTANT_TEXT`, `TOOL_RESULT`
- `operations.chat_message_attachments.bucket`: `PUBLIC`, `PRIVATE`
- `operations.chat_message_attachments.attachment_type`: `IMAGE`, `DOCUMENT`, `AUDIO`, `PARKING_EVIDENCE`, `PAYMENT_PROOF`

Do not invent new values in code unless the schema is being changed intentionally.

When a module has both operational status and approval status, keep them semantically separate. For `people.customers`, use `status` for active or inactive lifecycle and `approval_status` only for approval workflow.

For `access_control.cards.status`, keep the following transition intent consistent with domain policy:

- `AVAILABLE -> ASSIGNED -> IN_USE` is the normal operational path.
- `ASSIGNED`, `IN_USE`, and `BLOCKED` may return to `AVAILABLE` only through explicit lifecycle operations such as release or unblock.
- `BLOCKED` is temporary and must preserve the status that preceded blocking.
- Physical damage is a retirement reason; `RETIRED` is the terminal lifecycle decision.
- `delete` in API/use case should normally map to `RETIRED`, not physical delete.
- `IN_USE -> RETIRED` must be rejected directly.

## 13. Security and current user rule

Use the shared security abstraction for current user access.

Rules:

- application use cases should depend on a current-user abstraction, not framework-specific classes
- security context access must stay in infrastructure
- permission evaluation should be centralized
- do not create duplicate security adapters per feature

## 14. File and image rule

If file storage is used:

- keep file handling in infrastructure
- do not access storage providers directly from controllers
- persist file metadata only when required by business flows

This is especially relevant for camera snapshots, parking event images, and supporting files linked to reports or tickets.

## 15. Repository rule

Repositories belong to persistence concerns.

Rules:

- Spring Data repositories stay in infrastructure persistence packages
- JPA entities stay under `infrastructure.persistence.database.entity.<schema>`
- Spring Data repositories stay under `infrastructure.persistence.database.repository.<schema>`
- JPA `Specification` builders stay under `infrastructure.persistence.database.specification.<schema>`
- Do not add placeholder files under `infrastructure.persistence.database.specification.<schema>` just to preserve empty folders. Create files there only when a real specification class is needed.
- persistence adapters stay under `infrastructure.persistence.adapter.<schema>`
- application layer depends on repository ports, not repository implementations
- domain layer must not know JPA repository details
- when API responses depend on freshly generated audit values such as `updatedAt` or `updatedBy`, flush persistence changes before mapping the saved entity back to domain/response

## 16. Response rule

Every API must return proper response DTOs.

Use HTTP status codes intentionally:

- `201 Created` for successful `POST` create operations
- `200 OK` for successful `GET`, `PUT`, `PATCH`, and body-returning soft delete operations
- `204 No Content` only when the API intentionally returns no response body
- `400 Bad Request` for malformed requests and invalid business input that is not a uniqueness/resource conflict
- `401 Unauthorized` for missing or invalid authentication
- `403 Forbidden` for denied permissions
- `404 Not Found` for missing resources
- `409 Conflict` for duplicate unique data or state conflicts with existing resources
- `500 Internal Server Error` for unexpected failures

When needed, define separate response models for:

- Admin: full internal view
- User: restricted business-safe view

Do not expose internal audit fields, security metadata, workflow details, or hidden operational fields to user-facing responses unless explicitly required.

## 17. Testing rule

Always add tests when code behavior changes.

Preferred:

- unit tests for domain rules
- unit tests for use cases with mocked output ports
- persistence integration tests
- controller contract tests when needed
- use JUnit 5 for all test classes
- use `@ExtendWith(MockitoExtension.class)`, `@Mock`, and `@InjectMocks` for tests that mock collaborators such as repositories, ports, adapters, or external services
- keep pure domain rule and utility tests free of mocks when they have no collaborators

For core flows such as parking check-in/check-out, subscription approval, lost card resolution, invoicing, and payment, tests are mandatory.

## 18. Common mistakes to avoid

Avoid:

- fat controllers
- one generic use case class containing many unrelated flows
- direct entity exposure in APIs
- large manual mapping blocks in services
- business rules hidden inside repository queries
- infrastructure concerns leaking into domain
- duplicate permission or status resolution logic
- using old table vocabulary when the new schema already defines the replacement

## 18.1. Reuse-first implementation rule

Before implementing a new function, endpoint, use case, or business flow:

- read the nearest related module and check whether there are existing methods, services, mappers, adapters, validators, helpers, or policies that can be reused
- prefer enhancing an existing implementation when it can support the new requirement safely without breaking completed behavior
- avoid deleting code unless it is truly unnecessary, clearly inefficient, duplicated beyond safe maintenance, or logically incorrect
- create new code only when reuse is not suitable, and keep the new implementation aligned with the current Clean Architecture rules and schema-first package structure

## 18.2. Database query ownership rule

- persistence adapters, security providers, health indicators, schedulers, metrics collectors, controllers, and application services must not execute SQL or access the database directly
- do not inject or use `JdbcTemplate`, `NamedParameterJdbcTemplate`, `EntityManager`, `DataSource`, JDBC connections, prepared statements, or runtime-created JPA/native queries outside Spring Data repositories
- all fixed JPQL/native SQL must be declared in a Spring Data JPA repository interface with `@Query`; write operations must use `@Modifying` and remain inside an explicit transactional use-case/adapter boundary
- reuse the existing aggregate repository first; create a repository only when the table is a distinct persistence aggregate and no suitable repository exists
- use typed interface projections for native query results instead of `Object[]`, manual result-set mapping, maps, or stringly typed rows
- adapters may coordinate several repositories and map projections into domain models, but must not own query text, Criteria lambdas, database locks, sequences, or persistence-context operations
- do not introduce concrete custom repository classes merely to hold SQL; PostgreSQL-specific functions such as PostGIS, pgvector, advisory locks, `ON CONFLICT`, and `SKIP LOCKED` still belong in Spring Data repository interfaces

## 19. How to use this file with the architecture guide

When starting a new module:

1. Read `docs/clean-architecture-guide.md` to decide the module shape
2. Return to this file to apply naming, mapping, entity, repository, PostgreSQL, and testing conventions

If there is conflict:

- architecture decisions follow `docs/clean-architecture-guide.md`
- coding conventions follow `docs/backend-coding-standard.md`

## 20. Phiên bản và nguồn chuẩn hiện tại

[pom.xml](../pom.xml): Java 21, Spring Boot 4.0.8, MapStruct 1.6.3, Lombok 1.18.38, MinIO SDK 8.6.0; overrides Tomcat 11.0.25/Jackson BOM 3.1.7. Đây là phiên bản repository, không phải yêu cầu tự nâng mọi dependency. Upgrade cần task và kiểm chứng riêng.

Schema chuẩn tại [các Flyway migrations hiện hành](../src/main/resources/db/migration). Bổ sung organization/membership, billing wallets/ledger, reference và AI theo [package guide](package-structure.md). Không sinh code từ dump SQL hoặc tên migration cũ đã gộp. Mọi đề xuất thay đổi DB phải đáp ứng [quy tắc cần thiết và hợp lý](#111-database-changes-require-a-demonstrated-need), không tự tạo migration cho mỗi lần chỉnh chức năng.

## 21. Quy tắc permission bắt buộc

Hành động phải có action permission + scope/ownership/lifecycle. Dùng `CurrentAccountPortIn` và guard; endpoint có thể dùng `@permissionAuthorizer.hasPermission(...)`. Không thêm role-name gating cho thao tác mới. Role cấp grants/ngữ cảnh, không thay quyền. `READ_ALL` vẫn lọc scope; action và `PARKING_SCOPE_*` không thay nhau.

Public endpoint vẫn có contract capability/provider signature/quota tùy use case. Không tự tạo account-level overrides ngoài schema. Frontend dùng effective current-access; backend recheck khi thực thi. Kiểm tra custom role cùng permission, actor khác tenant, membership/phân công hết hạn, ca không mở, customer pending/rejected. Ngoại lệ role hiện hữu ghi tại [authorization](package-structure.md#authorization); không nhân rộng hoặc tự gỡ trong refactor khác phạm vi.

## 22. Transaction, locking và idempotency

Use case sở hữu transaction/thứ tự kiểm tra. Validate actor/input trước external call có phí; khóa/recheck tài nguyên trước quyết định cuối. Check trước ở controller/preview không chống được race. `exists` rồi insert không thay unique constraint.

Idempotency key có phạm vi actor/use case và nội dung phù hợp, lưu kết quả theo hợp đồng. Callback/HTTP/worker retry không được tạo ledger/payment/ticket trùng. Lock/query nằm ở repository; adapter không tự sở hữu SQL. Chỉ giữ lock/transaction lâu bằng nhu cầu thực tế.

DB transaction không rollback MinIO/Keycloak/provider HTTP. Mỗi integration phải có failure/retry/compensation cụ thể; publish after-commit không tự là durable outbox/exactly-once. Không retry create/charge mù. Payment phải đối chiếu nghĩa vụ, amount/currency/reference/method/state/provider transaction; redirect/UI không là settlement truth. [VNPay return gap](payment-methods-guide.md) là giới hạn hiện hữu, không ghi như đã sửa.

## 23. API và lỗi đặc thù

DTO có kiểu, request records, Bean Validation + domain validation; không nhận audit/owner/tenant trái hợp đồng. Không lộ JPA/lazy properties, secret/provider payload nhạy cảm/private URL ngoài scope. Timestamp tuyệt đối `Instant`, tiền `BigDecimal`, identity UUID theo schema.

Ngoài mục 16: support có 422 khi thiếu customer identity, rate limit 429/Retry-After, security dependency unavailable 503. Callback ACK theo contract provider/implementation; không đổi mọi POST thành 201 nếu contract khác. Không catch rộng rồi trả 200 với dữ liệu giả.

Raw bytes SePay callback là ngoại lệ transport có chủ đích để HMAC; parse thành dữ liệu có kiểu sau xác minh. Không serialize lại body trước signature check và không dùng ngoại lệ này để mở raw Map cho payload nghiệp vụ mới.

## 24. Tích hợp, file và dữ liệu nhạy cảm

Secret ở môi trường/secret store; không đưa vào source/example/log/screenshot/evidence. Log correlation ID, mã lỗi và metadata đã che; không in `.env`/realm export để chẩn đoán. External calls có timeout, bounded retry và error mapping.

Upload qua port/processor, bucket theo loại dữ liệu, presign sau authorization; không nhận arbitrary object key để cấp URL. Xác định cleanup khi DB lỗi và retention khi xóa nghiệp vụ. Knowledge documents không đi qua image processor. Không cache write action/PII/tool result ngoài policy. Fail-open AI cache không áp cho guest rate limit/CAPTCHA.

## 25. Frontend và tiêu chí hoàn thành

Tái dùng API/type/permission/component/workflow hiện hữu. Không rải role checks cho UI. Thiếu permission thì ẩn action và ngừng request phụ; thiếu điều kiện thì giải thích blocker. Backend vẫn kiểm tra trực tiếp.

Acceptance gồm thành công, thiếu quyền/scope, dữ liệu khác chủ, sai state, request lặp/đồng thời, dependency lỗi và refresh/reconnect khi liên quan. Chọn test có ý nghĩa theo phạm vi; không tạo test chép implementation. Markdown/path chỉ cần link/coverage/provenance/checksum; không gọi live payment/AI hoặc chạy full suite không liên quan.

PR nêu trigger→hành vi sau sửa, contract/schema/permission thay đổi, kiểm chứng và giới hạn. Cập nhật guide sở hữu thay vì sinh thêm kế hoạch Markdown dùng một lần. Dọn file tạm task sau kiểm chứng; giữ artifact lịch sử/bằng chứng có mục đích lâu dài.

Thay đổi chức năng mà chatbox hướng dẫn phải cập nhật chính tài liệu nghiệp vụ đang sở hữu luồng đó, nguồn code/permission và bản xuất/manifest khi được phép đổi corpus. Tuân theo [quy trình authoring AI](ai-knowledge/phase-0/authoring/AUTHORING_GUIDE.vi.md#quy-trình-duy-trì-hiện-tại--cập-nhật-06122026): đóng băng cấu hình thực tế trước live, chấm theo nghĩa và gom bằng chứng chiến dịch mới vào `REPORT.vi.md`, `results.jsonl`, `evidence.zip`; không sinh thêm cây tài liệu review theo mỗi lần thay đổi.
