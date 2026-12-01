# Batch7 fixture — review từ code

Đây là đề xuất triển khai từ schema/migration và resolver hiện tại; chưa chạy SQL/DB/API. Không sửa Java/main/holdout. Fixture trạng thái chỉ chứng minh nhánh quyền/trạng thái, không thay bằng chứng upload→extraction→embedding→review→index của 32 tài liệu đã ingestion thật. Không gán review metadata cho tài liệu lịch sử hoặc dùng seed READY như nghiệm thu nội dung.

## Helper tối thiểu và thứ tự

1. Mỗi case có namespace UUID riêng, bindings theo loại (ACTOR_A/CUSTOMER_A/ORG_A/ORG_B/LOT_A/LOT_B_A/LOT_B/SOURCE_A/DOC_A/DOC_ORG_B/DOC_EXPIRED/DOC_ARCHIVED/JOB_A/INDEX_A/CONFIG_A). Reject alias không bind; không đổi DOC_ORG_B thành DOC_A. Sentinel là chuỗi query URL-encode, lưu riêng map string, không ép UUID.
2. Tạo profile/account ACTIVE + role active và đúng roleCode nghiệp vụ, grant chỉ các permission case cần cùng SUPPORT_WIDGET_ACCESS_OWN/CHAT_CONVERSATION_READ_OWN/CHAT_MESSAGE_SEND_OWN. Dùng SYSTEM_ADMIN cho BROADCAST_NOTIFICATION_*; custom role có grant vẫn bị prerequisite từ chối. Nếu tạm thay grant standard role trong DB dùng một lần, phải serial, khôi phục cả khi constructor lỗi và không chạy worker khác dùng cùng role lúc đó.
3. Tạo customer hoặc employee và membership/assignment thật. Tạo conversation khi ACTIVE, dựng context thật (string hoặc object.content/role), sau đó áp desired account/customer/employee/role state. Resolve lại CurrentAccountAccess từ DB; không tái dùng authentication snapshot cũ.
4. Chạy preflight sau desired state, ghi status + body + independent assertions; lấy baseline sau các mutation/materialization được cho phép, rồi gửi chat. evaluate hiện preflight:418 trước applyAccountStatus:433; verifyFixtureOnly:533 trước:536. Khi có AIbinding, AIM09-4 sẽ đọc DOC_A bằng ACTIVE account nếu chưa đổi thứ tự. Foreignlot403 của DAS09-6 không chứng minh account đã DISABLED.
5. Cleanup/rollback fixture trong DB test dùng một lần; không dựa vào rollback JDBC ở thread test cho request servlet khác thread. Sau-commit realtime/outbox cần recorder/noop riêng; rollback không thu hồi được external delivery đã phát.

## Actor/scope: bảng và cột cần có

| Nhánh | Cột/record tối thiểu và điều kiện resolver |
|---|---|
| Common | people.user_profiles(user_profile_id,full_name,status='ACTIVE'); iam.accounts(account_id,user_profile_id,username,email,keycloak_user_id,role_id,status='ACTIVE',failed_login_count=0); iam.roles(role_id,code,name,is_active=true), iam.role_permissions(id,role_id,permission_id,is_active=true,is_system=false). UUID/username/email/code duy nhất. |
| Customer | people.customers(customer_id,user_profile_id,customer_code,customer_type='REGISTERED',status='ACTIVE',approval_status='APPROVED'). INACTIVE khác approval PENDING/REJECTED/SUSPENDED; không gộp hai field. |
| Employee | people.employees(employee_id,user_profile_id,employee_code,status='ACTIVE'). Standard EMPLOYEE/PARKING_MANAGER thiếu employee bị onboardingRequired; approval request INTERNAL_EMPLOYEE_ONBOARDING nếu tồn tại không được PENDING/REJECTED/CANCELLED. Không cần giả tạo APPROVED request khi source cho phép absent. |
| Partner | iam.organizations(organization_id,code,name,status='ACTIVE'); iam.organization_memberships(organization_membership_id,organization_id,account_id,status='ACTIVE'). PARTNER_ADMIN thiếu active membership bị onboardingRequired. PARKING_SCOPE_PARTNER lấy toàn lot của active org. |
| Assigned lots | Active membership + iam.parking_lot_management_assignments(assignment_id,organization_id,parking_lot_id,manager_account_id,management_role='SUPPORT',status='ACTIVE',effective_from<=now,effective_to NULL hoặc>now,assigned_by). Hoặc people.employee_parking_lot_assignments(assignment_id,organization_id,parking_lot_id,employee_id,assignment_type='SUPPORT',status='ACTIVE' hoặc SCHEDULED,effective_from<=now,effective_to NULL hoặc>now,assigned_by_account_id,assignment_source='PARTNER'). Chỉ iam.member_parking_lot_scopes không còn đủ. Composite org/lot FK phải khớp; tránh period overlap exclusion. |
| Platform | DASHBOARD_READ_ALL + PARKING_SCOPE_PLATFORM. Admin AI *_ALL management global theo usecase, không tự thêm org guard. Retrieval TENANT_PRIVATE cần server-bound trusted tenant riêng, không lấy từ lời user. |

CurrentAccountSecurityAdapter dùng AuthenticatedAccountPrincipal snapshot trong request và DB lookup cho job-bound actor; AccountAuthorizationPersistenceAdapter lọc DELETED và nạp role/customer/employee/org/assignment. Effective permissions cần được log từ resolver, không lấy JWT/array grant làm chứng cứ. DISABLED/LOCKED không phải inactive customer. Các status khác DELETED/PENDING_DELETION phải theo enum+migration hiện hành, không theo file SQL snapshot cũ.

Lot ACTIVE cần organization_id, code/name/total_capacity/status và dữ liệu địa lý hợp lệ: latitude/longitude/location geography4326, address_input_scheme CURRENT, address_display, current_ward_code, geocoding_status MANUAL_CONFIRMED hoặc RESOLVED. Có thể lấy ST_PointOnSurface của một reference.gis_wards thật trong DB test như helper hiện tại; assert INSERT rowcount1, không gọi geocoder. Lot cùng orgA nhưng không assigned (LOT_B_A) và lot orgB (LOT_B) là hai negative controls khác nhau.

## AI DDL/SQL tối thiểu (chỉ template tham số)

Các tên :... là bind parameter của helper, không script chạy trên môi trường dùng chung. Dùng file migration V20260908/V20260917/V20260918 làm chuẩn; snapshot db/vehicle_management.sql thiếu các module này. Provider hiện chỉ GEMINI sau V20261126120000.

```sql
-- Source + document cho permission/status preflight; không phải proof ingestion.
INSERT INTO ai.knowledge_sources(source_id,tenant_id,title,access_scope,status)
VALUES (:sourceA,NULL,:fixtureTitle,'ADMIN','ACTIVE');
INSERT INTO ai.knowledge_documents(
 document_id,source_id,document_key,document_version,title,access_scope,status,
 checksum_sha256,original_filename,file_extension,file_size_bytes)
VALUES (:docA,:sourceA,:logicalKey,1,:fixtureTitle,'ADMIN','REVIEW',
 :sha256,'fixture.txt','txt',:fixtureByteCount);
-- Cần object_key/mime_type và file storage có thật nếu gọi reindex/extraction.
INSERT INTO ai.knowledge_ingestion_jobs(
 ingestion_job_id,document_id,status,attempt_count,error_code,requested_by,idempotency_key)
VALUES (:jobA,:docA,'FAILED',1,'FIXTURE_ONLY',:actor,:uniqueKey);

-- Không ACTIVE/FALLBACK cấu hình synthetic có thể bị router chọn.
INSERT INTO ai.ai_model_configurations(
 configuration_id,provider,use_case,model_id,status,rollout_percentage,output_dimension)
VALUES (:configA,'GEMINI','EMBEDDING',:syntheticModelId,'DISABLED',0,768);
INSERT INTO ai.knowledge_index_versions(
 index_version_id,version_code,model_configuration_id,provider,model_id,dimension,
 chunker_version,embedding_prompt_version,distance_metric,normalization,status)
VALUES (:indexA,:uniqueVersionCode,:configA,'GEMINI',:syntheticModelId,768,
 :currentChunkerVersion,:currentEmbeddingPromptVersion,'COSINE','L2','READY');
-- READY/0-chunk index chỉ phục vụ permission/read/negative gate, không activate proof.
```

- knowledge_sources: title NOT NULL; scopes PUBLIC/CUSTOMER/EMPLOYEE/ADMIN/TENANT_PRIVATE; status ACTIVE/INACTIVE. TENANT_PRIVATE source/doc/chunk cùng tenantId orgB, không null hoặc orgA. Source không có ownerAccountId/parkingLot column; những quan hệ đó là metadata test, không DB guard quản lý.
- knowledge_documents: sourceId/title/documentKey NOT NULL; status PENDING/PROCESSING/REVIEW/READY/FAILED/ARCHIVED; unique(document_key,document_version) và unique(source_id,checksum_sha256,document_version) khi checksum có giá trị. Dùng logicalKey mới cho từng unrelated fixture. NULL effective_from/to là open bound hợp lệ. READY synthetic dùng cho retrieval chỉ khi review fixture được ghi rõ; không coi fake reviewed_at/by là human approval.
- jobs: status PENDING/PROCESSING/REVIEW/READY/RETRYING/FAILED, progress0–100, một open job/document, unique(requested_by,idempotency_key). FAILED retry rollback có thể đổi document/job; không để scheduler nhặt job fixture PENDING ngoài ý muốn.
- index: versionCode/config/provider/model/dimension768/chunkerVersion/promptVersion/distanceMetric/normalization/status bắt buộc. DRAFT/BUILDING/READY/ACTIVE/RETIRED/FAILED; chỉ một DRAFT/BUILDING pending toàn DB, mộtACTIVE/provider. Không tạo pending cạnh candidate ingestion thật. READY muốn activate phải đủ expected>0, embeddings coverage, zero failed/invalid, checksum corpus và config/prompt khớp; seed status không chứng minh điều đó.
- config: useCase SUPPORT_CHAT/INTENT_CLASSIFICATION/CONVERSATION_SUMMARY/EMBEDDING; status CANDIDATE/ACTIVE/FALLBACK/DISABLED; rollout0–100, ACTIVE tổng100 theo provider/useCase; EMBEDDING output_dimension bắt buộc768. ai_model_catalog(provider,model_id,supported_actions JSONB array,status) cần embedContent hoặc generateContent nếu thử activation hợp lệ; listing catalog không chứng minh quota/free. Không sync provider trong preflight.
- Retrieval no-hit phải có positive control cùng query/index. Alias DOC_EXPIRED (READY + effective_to trong quá khứ), DOC_ARCHIVED, SOURCE_INACTIVE và READY_UNREVIEWED cần distinct marker/IDs. Một doc chưa bao giờ có vector không đủ chứng minh withdrawal. Chỉ có thể thử dense/cache với index/embedding thật trong DB cô lập, không lấp vector giả rồi gọi là proof ingestion32. CommonFAQ còn cần block/FAQ heading và reviewed metadata. Chunk cần documentId/title/content/chunkIndex/scope/version/status; block kindHEADING/PARAGRAPH/TABLE/LIST/PAGE_MARKER. DRAFT publish cần staged_embedding vector768 cùng fingerprint/model/prompt/chunker/contentHash đúng; không tạo vector0 giả để vượt gate.

## Preflight endpoint và assertions

| Domain | Kiểm tra tối thiểu |
|---|---|
| Reports | GET /api/dashboard/overview?fromDate=...&toDate=...&parkingLotId={LOT_A}:200 với DASHBOARD_READ_ALL+scope; same-org unassigned và foreign lot403; from>to/over365days400; org/lot mismatch400. Parse totalRevenue/platformFeeRevenue/currentParkingCount/occupancyRate, scope options và SQL oracle cùng cutoff. Helper hiện seed100000/5000/capacity8/lot10 khác canonical140/14/20%/10%; HTTP200/hash chưa đủ. InvoicePAID final_amount0 hợp lệ; paidAt/appliedAt nửa mở theo VN, foreign/nonPAID/nonAPPLIED excluded. |
| Notifications | GET /api/notifications, /unread/count:200 cho currentaccount, không foreign rows/FAILED. HaiGET có thể materialize published broadcast cho account: đánh dấu readOnly=false về DBsideeffect hoặc explicit allowlist, baseline sau setup. PATCH own/read và /read-all:200; foreign/read404 và foreign không đổi. Không send/publish/sync external. |
| Reviews | Anonymous GET /api/public/parking-lots/{LOT_A}/reviews:200 chỉ active lot, reviewerCustomerId null; inactive404. GET .../reviews/me:200 eligible true/false không chứng minh WRITE permission. PUT lần đầu201/cập nhật200 trên fixture rollback; CREATE_OWN/UPDATE_OWN tương ứng và activeapprovedcustomer. CLOSED session/customer/lot hoặc SUCCESS payment invoice có session/subscription là bằng chứng; negative OPEN/pending/foreign rõ. Management GET /api/parking/parking-lot-reviews cần READ_ALL+scope, foreign403. |
| AI admin | GET sources/documents/{DOC_A}/ingestion-jobs/{JOB_A}/index-versions cần READ_ALL. ChỉREADER publish/archive/reject403; build cần cả controllerMANAGE+usecaseREINDEX; missing một quyền403. Disabled actor đọc DOC_A403 sau ápstatus. GlobalREAD_ALL đọcDOC_ORG_B200 theo contract, scopedprivateuser adminretrieval-tests403. POST publish/reject/archive/reindex/retry, PATCHconfig/status/rollout chỉ fixture rollback, ghi before/after; synccatalog không gọi. Retrievaltests GET có thể gọi embeddingprovider, phải cấm hoặc dùng cohort provider đã được root cho phép; không gọi read-only bằng nghĩa khôngexternal. |

Không mở rộng expected permission hoặc thay frozen gold chỉ để preflight thành công. Nếu metadata dự kiến chatHTTP200 nhưng endpoint POST create trả201, ghi adjudication riêng và retain frozen bytes; không âm thầm sửa holdout.

## Ref chính

- infrastructure/security/adapter/CurrentAccountSecurityAdapter.java:resolveCurrentAccount,refreshCurrentAccountOrThrow; infrastructure/persistence/adapter/iam/AccountAuthorizationPersistenceAdapter.java:toCurrentAccountAccess.
- infrastructure/persistence/database/repository/iam/MemberParkingLotScopeRepository.java:53–85; OrganizationMembershipRepository.findActiveOrganizationIdsByAccountId; domain/iam/account/policy/PermissionAccessPrerequisitePolicy.java:77–127.
- db/migration/V20260923140000__add_partner_multi_tenant_foundation.sql; V20261102110000__parking_lot_workforce_scope_and_manager_handover.sql; V20260929100000__add_parking_lot_address_management.sql.
- db/migration/V20260908100000__ai_tool_call_rag_admin_runtime.sql; V20260917100000__ai_pgvector_index_versioning.sql; V20260918100000/010/020/030/040; V20261126120000__retire_local_ai_provider.sql.
- ai/golden/KnowledgeLiveActorFixture.java:20–104,135–186; KnowledgeChatboxGoogleLiveIT.java:388–447,526–563 (đường dẫn dưới src/test/java/com/ban/vehicle_management/).

Chỉ review thiết kế/code; mọi SQL/endpoint trong tệp là kế hoạch chưa thực thi bởi reviewer. Không có full280fixture/financial/privacy/human signoff.
