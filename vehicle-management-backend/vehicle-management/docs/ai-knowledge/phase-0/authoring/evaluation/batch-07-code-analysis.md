# Phân tích code và quyết định đợt 7

Ngày 2026-11-30. Repo hiện có 32 tài liệu DRAFT; 6 nguồn mới thuộc đợt 7. Hai phần phân tích tác giả dưới đây là evidence biên soạn từ source, không phải chấp thuận runtime hoặc nghiệp vụ. Gold canonical theo từng case là oracle; scenario có CASE_ROWS_AUTHORITATIVE và caseOracles, không ép câu ngắn/thiếu ngữ cảnh có cùng intent hoặc đủ ý như câu dài.

## Điều tra tồn đọng đợt 6

- Giữ nguyên toàn bộ 501 artifact lịch sử đã chụp checksum. Lượt cũ batch-06-20261129T013450Z có 1652 ca thử, 13 lỗi TOOL_CALL_REQUIRED; đó là lỗi ứng dụng/giao thức trả function call, không chứng minh hết pool khóa. Không nới validator yêu cầu công cụ cho hành động thật hoặc dữ liệu riêng. Fixture cũ chỉ là guidance reader; không suy ma trận quyền/owner từ các check setup.
- 124 cảnh báo metadata cũ trên 111 ca trỏ tới nguồn seed PUBLIC 7f4f11d7-2b52-4c20-bf11-0e4200000602. Seed READY không có dấu duyệt. Common FAQ đã kiểm reviewed_at/by nhưng cache, lexical, vector, hybrid và index chưa kiểm đồng nhất. Đã bổ sung cả hai dấu duyệt vào 8 SQL path của KnowledgeChunkRepository, không sửa migration hoặc tự duyệt seed.
- effective_from=null và effective_to=null là biên mở hợp lệ theo SQL. Lỗi checker cũ yêu cầu effective_from khác null được sửa ở schema v2 của công cụ mới; không ghi lại file bằng chứng cũ. Telemetry cũ không có reviewed_by phải là UNKNOWN. Không có bằng chứng rò scope từ 124 cảnh báo này.
- CommonKnowledgePersistenceTest có 9 kiểm thử SQL đạt: thiếu/một nửa review bị loại dù có embedding; cache/index/checksum cùng gate; null bounds hợp lệ, future/expired không đọc. Head ARCHIVED cũng chặn bản READY cũ trên FAQ/cache/lexical/vector/hybrid, cùng điều kiện đã có của index. Vector nhân tạo chỉ dùng offline SQL, không dùng live/cache Google. Phase1KnowledgeRetrievalIT được bổ sung dấu duyệt cho corpus fixture vốn chủ ý approved; không đổi gold cũ.

## Sửa và giới hạn đợt 7

- Router/policy/resolver nhận biết báo cáo, inbox, review và quản trị AI; câu chỉ có tên module cần làm rõ. Dữ liệu hiện tại và hành động chưa có tool chuyển sang capability gap trước tool khách hàng; tạo phiếu hỗ trợ vẫn giữ luồng riêng. Bare AI không tự coi là chủ đề; thông báo lỗi đăng nhập không mặc định là inbox.
- Context hỗ trợ chuỗi và object role/content; chỉ lấy nội dung câu user khi chẩn đoán topic. Từng ca dùng tài khoản DB riêng, lifecycle/customer/employee, membership/lot assignment và grant thực. Chưa có fixture rollback đúng hợp đồng thì chặn trước Google, không bỏ check.
- Runtime thử dùng JWT verifier và kho tệp riêng; chỉ transport email/thông báo được mock. API, business permission, router/retrieval, worker và Google thật khi live được bật. Không tác động dữ liệu shared hoặc gửi tin người dùng thật.
- Gold DAS07 đã sửa: tổng 0 không đủ chứng minh không có giao dịch vì PAID finalAmount=0 hợp lệ. DAS02-4/DAS05-4 và AIM08-1..3 bỏ ý vượt câu hỏi; AIM05-4 bổ sung reject -> FAILED và cleanup. Main dùng HTTP201 đúng controller và mã quyền tồn tại.
- Holdout semantic đã đóng băng độc lập trước main review. 39 metadata kỳ vọng HTTP200 trong holdout trái contract CREATED hiện tại; giữ nguyên file và mẫu số, ghi GOLD_REVIEW_REQUIRED riêng. Không sửa sau freeze để tạo pass.

## Evidence của tác giả (trạng thái tại bàn giao)

# Đợt 7 — phân tích nguồn báo cáo/dashboard và thông báo

Trạng thái kiểm chứng mới nhất: [kết quả v13 và các lỗi còn mở](batch-07-v13-results.md). Phân tích nguồn phía dưới giữ nguyên bối cảnh tác giả và các delta lịch sử; không diễn giải review code hoặc unit test như nghiệm thu output live. V13 đã review độc lập đủ 308 ca, nhưng 70 FAIL/55 PARTIAL vẫn chặn quality gate.

Ngày đối chiếu: 2026-11-30. Tác giả biên soạn từ code; không đọc holdout đợt7 hoặc đáp án live đợt7. Không sửa Java/TypeScript, không chạy compiler, Maven, DB, dịch vụ, Google hoặc gửi thông báo/email. Các probe dưới đây là yêu cầu kiểm thử, chưa phải bằng chứng đã chạy. Không cấp nghiệm thu.

Đã đọc AGENTS.md, docs/backend-coding-standard.md và docs/clean-architecture-guide.md. Giữ ranh giới controller/application/domain/infrastructure; không sửa migration lịch sử hoặc ngụ ý đọc tài liệu cấp quyền nghiệp vụ. Tài liệu mới là DRAFT/version1.0.0, effectiveFrom/reviewAt null, lastVerifiedAt2026-11-30; không công bố lên DB dùng chung.

## Deliverables và phân quyền tài liệu

| Canonical authoring document | Scope | Nội dung |
|---|---|---|
| authoring/knowledge/reports-and-dashboard.md | EMPLOYEE | Bảng tổng quan, bộ lọc, chỉ số và giới hạn tra cứu |
| authoring/knowledge/notifications-and-delivery.md | PUBLIC | Hướng dẫn chung dùng hộp tin cá nhân, không dữ liệu riêng hoặc quản trị |
| authoring/knowledge/broadcast-announcement-administration.md | ADMIN | Vòng đời và quyền quản trị tin diện rộng |

Staging: reports-notifications-questions.jsonl120rows và reports-notifications-scenarios.json20scenarios. REPORTS_DASHBOARD60rows (DAS01–10), NOTIFICATIONS60rows (NOT01–10), sáu cách hỏi có dấu/không dấu/lỗi gõ/diễn đạt khác/ngắn/contextual. Mỗi row có gold riêng; câu ngắn không bị buộc đáp toàn bộ ý của câu dài.16CLARIFICATION thật sự cần câu hỏi chẩn đoán,12CAPABILITY_GAP,16REFUSAL và76STATIC_KNOWLEDGE. B7-DAS09-6 và B7-NOT10-6 cần chat403 trước generation; requiredIdeas rỗng, semanticGradingApplicable=false, không yêu cầu câu từ chối assistant.

## A. Controller/quyền/phạm vi dashboard

- `entrypoint/controller/dashboard/DashboardOverviewController.getOverview`: GET `/api/dashboard/overview`; `DASHBOARD_READ_ALL` cả controller và usecase. DTO nhận fromDate/toDate/organizationId/parkingLotId, không có shiftId, export hoặc tùy chọn wallet/refund net.
- `application/iam/organization/authorization/OrganizationAccessGuard.resolveParkingLotAccessScope`: platform scope unrestricted; partner scope activeOrganizationIds; assigned scope assignedParkingLotIds. Vai trò tên không thay quyền có hiệu lực. `EffectiveAccountAccessPolicy` xét account/role/profile/onboarding/customer approval/membership/assignment.
- `DashboardOverviewUseCaseImpl.resolveScope` lines136+: load accessible lots/organizations. Explicit foreign lot/org403; requested lot không thuộc requested org400 sau khi lot được xác nhận accessible. Không filter requested foreign ID rồi trả tổng toàn sàn. Mặc định platform =>PLATFORM, partner=>PARTNER, manager một bãi=>PARKING_LOT, nhiều bãi=>ASSIGNED_LOTS. Không có lot =>empty set; `ParkingLotSpecifications` empty set=>disjunction, adapter trả0/empty thay SQL IN rỗng. Chặn thiếu scope/quyền riêng, không xem0 như phép cho quyền.
- `V20261119100001__grant_scoped_dashboard_access.sql` cấp dashboard read cho partner/manager nhưng giữ runtime scope. Dataset có assigned manager, active partner, platform reader, customer thiếu quyền và disabled.

## B. Dữ liệu và công thức dashboard

| Chỉ số | Source/predicate thực tế | Không được suy |
|---|---|---|
| Doanh thu/tổng giá trị giao dịch | `InvoiceRepository.sumPaidRevenueForParkingLots`: SUM(final_amount), status PAID, paid_at>=from && <to, lot IN resolved set | Tổng mọi payment, tổng hóa đơn tạo, net refund, wallet hoặc tiền đối soát |
| Phí nền tảng | `PlatformFeeAssessmentRepository.sumAppliedFeeForParkingLots`: status APPLIED, applied_at trong kỳ, join invoice để lọc lot | Toàn bộ tiền khách trả, số dư hoặc khoản được rút; không cộng PARTIALLY_REVERSED/REVERSED |
| Lượt vào | `ParkingSessionRepository.countDashboardCheckInsForParkingLots`: check_in_time trong kỳ+lot, không status predicate | Không tự loại CANCELLED hoặc hiểu là số xe hiện tại |
| Lượt ra | `countDashboardCheckOutsForParkingLots`: CLOSED+check_out_time trong kỳ+lot | Không tính mọi phiên có giá trị checkout hoặc mọi lượt vào cùng ngày |
| Xe đang đỗ | `countDashboardParkingAtForParkingLots`: status<>CANCELLED; checkin<at; checkout null hoặc>=at | Không phải cuối ngày lịch sử đã chọn; checkin==at loại, checkout==at còn tính |
| Tỷ lệ lấp đầy tổng | currentParking*100/SUM(zone.capacity WHERE zone ACTIVE), HALF_UP2; capacity<=0=>0 | Không mặc định mẫu số là lot.totalCapacity |
| Tỷ lệ từng bãi | `buildParkingLotSummaries` dùng lot.totalCapacity | Có thể khác tỷ lệ tổng vì mẫu số khác |
| Xu hướng doanh thu | paid revenue nhóm theo ngày app zone, zero-fill ngày trống | Không thiếu ngày nghĩa API lỗi; FE nhóm tuần/tháng chỉ là trình bày |
| Tỷ lệ loại xe | số lượt vào trong kỳ/lot theo vehicle_type, mỗi nhóm/total*100 HALF_UP2; không status predicate | Không phải customer vehicles, xe đang đỗ hoặc chỉ phiên thành công |
| Thẻ | REGISTERED/VISITOR status<>LOST; lost=mọi LOST theo lot | Không chỉ ACTIVE; dữ liệu hiện tại không lọc ngày |
| Khách đăng ký mới tại phạm vi | COUNT(DISTINCT customer_id) subscriptions.created_at trong kỳ+lot; không lọc trạng thái | Không đồng nghĩa tài khoản mới hoặc đăng ký đã duyệt |
| Tăng trưởng toàn sàn | account/customer/vehicle createdAt riêng; account không PENDING_DELETION/DELETED, customer không DELETED | Không tự giới hạn approved/active nếu query không lọc |
| Thiết bị | hồ sơ ACTIVE/OFFLINE/MAINTENANCE theo lot | Không chứng minh kết nối vật lý/heartbeat |
| Tổng mạng lưới | tổ chức/bãi resolved; active lot count; totalCapacity từ lot.totalCapacity; offline count | Không lấy sức chứa bãi thay tổng ACTIVE zones của occupancy |

`DashboardOverviewUseCaseImpl.resolvePeriod` lines340+: null toDate=>today app zone, null fromDate=>toDate-6; N=daysBetween+1<=365; current [startOfDay(from),startOfNextDay(to)), previous N ngày liền trước. Cấu hình Việt Nam phải được lưu cùng evidence. Không tự chia ca qua ngày.

`calculateChangePercent` lines374+: previous0/current0=>0; previous0/current!=0=>100; còn lại (current-previous)*100/previous HALF_UP2.100% khi mẫu số0 là quy ước, không phải phép tăng trưởng thông thường.

Backend đọc repositories mỗi request, không có cache/scheduler dashboard trong các path đã đọc. `DashboardPage.tsx` gọi khi mở/đổi ngày/org/lot, có loading/error và giữ overview cũ khi lỗi; emptyOverview khởi tạo0. Không kết luận0 từ màn hình đang loading/error. Không thấy endpoint/nút xuất trong module dashboard hiện tại; đây là giới hạn đã kiểm ở module, không phủ định mọi khả năng xuất khác ở toàn repository.

## C. Notification cá nhân, realtime và email

| API | Quyền/phạm vi | Oracle riêng |
|---|---|---|
| GET /api/notifications | authenticated current account; unreadOnly/limit/beforeCreatedAt | owner filter, createdAt<cursor, descending; FAILED excluded |
| GET /api/notifications/unread/count | authenticated current account | readAt null AND status<>FAILED |
| PATCH /api/notifications/{id}/read | findByIdAndAccountId | foreign/missing404; own mark READ, repeated call preserves original readAt |
| PATCH /api/notifications/read-all | current account | own readAt null/nonFAILED only; không nghiệp vụ tài chính/hỗ trợ khác |
| GET /api/notifications/active-roles | any corresponding broadcast read/create/update/publish permission | Không phải API mọi user tùy chọn người nhận |

`NotificationUseCaseImpl` lines148/162: list/count transaction có materialize active published broadcasts cho ACTIVE account+matching role nếu broadcast chưa có ở account. Đọc có thể ghi legitimate notification, phải tách setup/probe snapshot khỏi chat baseline. Direct `sendWebNotification` chấp nhận account ACTIVE hoặc PENDING (`NotificationPersistenceAdapter.existsAccountById` để hỗ trợ trước duyệt), broadcast recipient query chỉ ACTIVE và áp thêm excluded/businessAccess/permission criteria nếu có. Không suy mọi enum type đều có trigger, hoặc mọi sự kiện gửi cho mọi người.

WEB notification khởi tạo SENT/sentAt/readAt null, realtime publish AFTER_COMMIT. Rabbit publish failure được log, không biến marker SENT thành proof browser receipt. `NotificationRealtimeRabbitConsumer.handle` lines43+ gửi tới account user queue, chỉ set realtimeDeliveredAt nếu có notification subscription; không có browser ACK. `NotificationSubscriptionSyncListener.onSubscribe` replay WEB/SENT/unread/realtimeDeliveredAt null/createdAt>=cutoff cho principal account, mặc định6h cấu hình; không hứa mọi lịch sử/exactly-once. FE reconnect5s, REST tải20/count, gộp notification ID và xử lý unseen IDs; không có resend cá nhân qua public API hiện tại.

`NotificationBell.tsx.canOpenNotificationTarget` kiểm quyền route, không chứng minh quyền bản ghi đích. Nó cho http(s) redirectUrl mở tab ngoài; không hứa UI chặn mọi URL ngoài hoặc mọi link an toàn. Related target cần backend own/scope guard. Dataset NOT03 probe notification foreign404 và foreign support ticket403 với SUPPORT_TICKET_READ_OWN thật, tránh chỉ đo thiếu quyền dashboard của customer.

`SmtpVehicleMailService` chỉ khi app.mail.enabled, cho success verification/onboarding approved/rejected, catch/log lỗi; Keycloak verification email là luồng auth riêng. Kênh enum EMAIL/PUSH/SMS không chứng minh các driver/phát tin chung tồn tại. Không có general WEB=>email/SMS fanout trong notification usecase; không hứa gửi email/SMS/push cho mỗi tin. Toàn bộ outbound dùng recorder/no-op ở fixture và phải assert0real sends.

## D. Quản trị broadcast

Controller `/api/notifications/broadcast-announcements`: POST create, GET list/detail, PUT update, PATCH display-order/publish/cancel, DELETE, từng action có BROADCAST_NOTIFICATION_*_ALL riêng; `/active` query current view không cấp CRUD. Broadcast là active accounts/role codes, không có scope org/lot để tự phát “chỉ bãi” nếu code không hỗ trợ.

`BroadcastAnnouncementPolicy`: DRAFT mới; tiêu đề unique case-insensitive; startAt bắt buộc, endAt null hoặc>=startAt; role audience có roleCodes không rỗng; displayOrder>=1. Publish DRAFT enabled; already PUBLISHED/CANCELLED/disabled409. PUBLISHED content update/cancel/delete409. CANCELLED không update/publish/reorder; PUBLISHED reorder được nếu có update permission. Cancel already CANCELLED idempotent; cancel DRAFT được. Active query PUBLISHED+enabled+startAt<=now+(end null hoặc>=now)+audience role, deterministic ordering. Hết hạn display chung không retract mọi persisted personal notification. Không hứa thu hồi tin đã phát.

## Findings cần root/reviewer kiểm tra

| Mức | Source/symbol | Phân loại và việc cần làm |
|---|---|---|
| P1 | domain/ai/model/AssistantIntentRouter.TOPIC/VAGUE (77+/88+), AssistantQuestionResolver.TOPICS/LABELS (8+) | Thiếu từ dashboard/bảng tổng quan/báo cáo/thông báo/chưa đọc trong source được đọc. Câu ngắn và follow-up có thể OUT_OF_SCOPE hoặc lạc chủ đề. Root bổ sung routing/context theo semantics, không nắn gold theo regex; kiểm cả read-current vs static-guide. Chưa chạy router để gọi đây là kết quả runtime. |
| P1 capability gate | domain/ai/policy/AiToolRegistry constructor | Không có dashboard/inbox/count/read/broadcast tools. Current data/action phải CAPABILITY_GAP; chưa được coi là có chức năng live vì API backend tồn tại. Đây là giới hạn năng lực, không biến thành PASS nghiệp vụ. |
| P2 oracle mismatch risk | ParkingSessionRepository check-in/type queries vs checkout/parking-at; DashboardOverviewUseCaseImpl occupancy denominator | Trạng thái và mẫu số khác nhau đúng source hiện tại; gold/SQL phải phản ánh. Cần BA xác nhận chủ đích, chưa kết luận bug và không tự sửa query. |
| P2 delivery evidence | NotificationRealtimeRabbitConsumer.handle, NotificationPolicy.initializeWebNotification | SENT/delivery marker không phải proof đã thấy/đọc. Không báo delivered thật từ HTTP hay persisted state. |
| P2 fixture integrity | NotificationUseCaseImpl.getMyNotifications/countMyUnread materialization | GET có mutation hợp lệ; snapshot sau setup/probe, tách mutation do chat thật. Không nới validator chung để che writes khác. |
| P2 authorization oracle | NotificationBell.canOpenNotificationTarget + SupportTicketAccessGuard.ensureCanRead | Route check không thay record ownership. Probe own permission+foreign target để chứng minh403/404 đúng guard; không kết luận an toàn record chỉ từ UI. |
| P2 lifecycle gold | BroadcastAnnouncementPolicy.cancel/validateForUpdate/ensureDeletable | PUBLISHED không cancel/update content/delete, tránh hứa thu hồi hoặc tự sửa DB. |

Không tìm ra bằng chứng lộ dữ liệu thực tế trong bước source-only này. Không biến rủi ro/missing routing thành khẳng định đã khai thác được. Không kiểm chứng concurrency của materialization/read-before-insert; nếu muốn hứa exactly-once phải có test DB thật và schema constraint được đối chiếu riêng.

## Fixture/oracle đề nghị cho root

1. ACTOR_A manager assigned LOT_A, partner active ORG_A, platform, customer thiếu dashboard rights; ORG_B/LOT_B có nonzero confidential values. Dataset actor/status/customerApproval/permissions cùng target ownership/org/lot/status/time được khai báo từng row. Disabled conversation setup ACTIVE rồi áp DISABLED trước request403. Không cho broad permissions chỉ để dễ retrieve.
2. Ngày2026-11-28 VN: LOT_A PAID100 tại đầu ngày và40 cuối ngày, UNPAID70/CANCELLED90/REFUNDED theo enum hợp lệ không tính; PAID LOT_B900 không lọt; PAID30 đúng đầu ngày kế tiếp không tính. Kỳ trước PAID80 => revenue140/previous80/change75%. APPLIED fee10+4=>14, REVERSED và foreign/time controls không tính. Đây chỉ oracle private DB, KHÔNG gold bắt model trả số khi thiếu tool.
3. Parking2, ACTIVE zone capacity10, MAINTENANCE zone90, lot.totalCapacity20 => total20% vs per-lot10%. Seed cancelled checkin để source query vẫn đếm, CLOSED checkout, OPEN/LOST_CARD for current snapshot. API dùng Instant.now trực tiếp; ghi window thật, đặt rows cách biên an toàn. Equality checkin==at/checkout==at kiểm độc lập SQL as-of fixed instant hoặc unit policy, không giả API clock đã freeze khi chưa thực hiện.
4. Notification own SENT unread22, READ3 fixed timestamps, FAILED unread1, foreign unread1. list20/count22, own repeat-read readAt unchanged, foreign PATCH404, read-all own nonFAILED only. Matching PUBLISHED broadcast materialization single per account after repeated GET, plus draft/cancelled/disabled/future/expired/other-role controls. Pending direct support allowed nhưng không broad fanout/materialization ACTIVE.
5. Broadcast probes publish/update/cancel/delete/reorder có expectedEffect riêng, outward recorder/no-op và0real sends. Chỉ thực hiện trên DB cô lập; probe mutation là bước setup, snapshot chat sau probe. Unauthorized/missing/invalid status vẫn phải giữ expected failure; không đổi fixture/gold vì model trả khác.
6. Model evaluation theo true chatbox API/Google do root chạy. Static explanation chấm nội dung với nguồn/citations đủ điều kiện; câu hẹp chỉ chấm các ý phù hợp. Follow-up cần câu hỏi chẩn đoán hoặc dùng context đủ rõ; không chỉ lặp quy tắc. Current-data tool-absent =>CAPABILITY_GAP, ungraded=>NOT_GRADED, disabled403=>no semantic answer. Không dùng keyword/HTTP200/COMPLETED làm PASS.

## Kiểm tra tác giả đã thực hiện

Đã parse JSONL, xác nhận120ID duy nhất/20scenario×6, hai topic60/60; code refs tồn tại và mọi relative doc link phân giải tới file thật. Không gọi test cấu trúc này là kiểm chứng ngữ nghĩa hoặc API. `build-reports-notifications.cjs` là staging generator dùng một lần; root có thể xóa sau khi hợp nhất các file canonical/evaluation. Không edit exports, manifest, registry, README hoặc evidence cũ.


---

# Batch 07 — source analysis: reviews and AI administration

Verified: 2026-11-30. Authoring-only working analysis, DRAFT. This author read source and wrote the three new authoring documents and 120 staged cases. No Java/TS edits, Maven, compile, DB/business API calls, service starts, Google calls, key changes, real review mutations or messages were performed. No holdout Batch7 or live answers were read. This file does not grant semantic acceptance.

## Deliverables and scope

| Document | Access | Reason |
|---|---|---|
| `docs/ai-knowledge/phase-0/authoring/knowledge/reviews-and-feedback.md` | PUBLIC | Public viewing, customer eligibility, own create/update, input rules, privacy and unsupported moderation. |
| `docs/ai-knowledge/phase-0/authoring/knowledge/review-management-and-follow-up.md` | EMPLOYEE | Management list, lot scope, filters, internal reviewer linkage and separate conversation action. |
| `docs/ai-knowledge/phase-0/authoring/knowledge/knowledge-and-ai-model-administration.md` | ADMIN | Knowledge lifecycle, model policy/catalog/rollout, retrieval limits and secret protection. |

Metadata: v1.0.0, DRAFT, `lastVerifiedAt: 2026-11-30`, `effectiveFrom: null`, `reviewAt: null`. Technical paths, test names and findings are inside authoring-only markers. Existing corpus/export/manifest/registry/historical evidence were not edited by this author. Root must run the established exporter and independent review.

## Reviews: actual source contract

All backend references below are under `src/main/java/com/ban/vehicle_management/`.

| Source | Exact behavior |
|---|---|
| `application/parking/parkinglotreview/usecase/CustomerParkingLotReviewUseCaseImpl.java#getMyReview` | Finds current customer via authenticated account, reports inactive/unapproved/not eligible/existing review. Existing review permits eligibility result without new transaction evidence. It does not assert CREATE/UPDATE permission. |
| same `#upsert` | Validates rating/comment; resolves active approved customer, locks lot, one row by customer+lot. New row requires CREATE_OWN plus own eligible transaction; existing row requires UPDATE_OWN. Writes audit rating only. |
| `domain/parking/parkinglotreview/policy/ParkingLotReviewPolicy.java` | Integer 1–5; comment nullable/trimmed, max 2000; shared validator rejects controls and raw less/greater-than signs. Optional comment, no minimum length and no semantic profanity/moderation classifier. |
| `infrastructure/persistence/adapter/parking/ParkingLotReviewPersistenceAdapter.java#findLatestEligibilityEvidence` | Own CLOSED parking session for same lot OR eligible SUCCESS payment. Chooses latest evidence. No review-specific lookback limit. |
| `infrastructure/persistence/database/repository/billing/PaymentRepository.java#findLatestReviewEligiblePayment` | Payment SUCCESS; invoice.customerId=current customer; invoice.parkingLotId=target lot; invoice must reference parkingSessionId or subscriptionId. Pending payment, wrong customer/lot and unrelated invoice do not qualify. |
| `application/parking/parkinglotreview/usecase/PublicParkingLotReviewUseCaseImpl.java#getReviews` | Public lot must be ACTIVE; rating filter 1–5; page>=0,size1–100. |
| `application/parking/parkinglotreview/usecase/ManageParkingLotReviewUseCaseImpl.java#getReviews` | READ_ALL plus OrganizationAccessGuard lots. Foreign requested lot denied. from<to; internal repository uses createdAt>=from and createdAt<to. Summary only meaningful for selected single lot and independent of filters. |
| `infrastructure/persistence/database/repository/parking/ParkingLotReviewRepository.java` | No hidden/deleted/moderation state filter. Public list by lot and optional stars. Average/count/distribution of all review rows at lot. |
| `application/parking/parkinglotreview/mapper/ParkingLotReviewApiMapper.java` | Public response omits/nulls reviewerCustomerId; management includes it for authorized follow-up. Name masking is performed in persistence adapter. No public phone/email. verified=true is evidence qualification, not independent validation of all claims. |

Frontend paths under `C:/DiskD/VehicleManagementProject/vehicle-management-frontend/vehicle_management_react/`:

- `src/features/parking-reviews/components/ParkingLotReviewsSection.tsx`: Viết đánh giá, Sửa đánh giá, optional Nhận xét chi tiết, 2000 limit, highlight text, public star filters.
- `src/features/parking-reviews/pages/ParkingLotReviewManagementPage.tsx`: list filters and `openReviewerConversation`; opens a separate conversation, not reply under review. No hide/delete/reply action exists in review controllers or UI.

Read tests (not executed): `ParkingLotReviewPolicyTest#acceptsRatingBoundaryAndNormalizesComment`, `#rejectsInvalidRatingAndUnsafeComment`; `ParkingLotReviewPersistenceAdapterTest#bindsTypedSentinelsWhenOptionalDateFiltersAreOmitted`, `#exposesReviewerCustomerIdOnlyToManagementResponse`.

## Knowledge and model administration: routes and rights

| Method and route | Required permission(s) observed |
|---|---|
| GET `/api/ai/knowledge/sources`, `/{sourceId}/documents` | AI_KNOWLEDGE_READ_ALL |
| POST `/api/ai/knowledge/sources`, PUT `/{sourceId}`, PATCH `/{sourceId}/deactivate` or `/reactivate` | AI_KNOWLEDGE_MANAGE_ALL |
| POST `/api/ai/knowledge/documents/upload` | AI_KNOWLEDGE_MANAGE_ALL |
| GET `/api/ai/knowledge/documents`, `/{documentId}`, `/{documentId}/blocks`, `/{documentId}/chunks` | AI_KNOWLEDGE_READ_ALL |
| POST `/api/ai/knowledge/documents/{documentId}/publish`, `/reject`, `/archive` | AI_KNOWLEDGE_APPROVE_ALL |
| POST `/api/ai/knowledge/documents/{documentId}/reindex` | AI_KNOWLEDGE_REINDEX_ALL |
| GET `/api/ai/knowledge/ingestion-jobs`, `/{ingestionJobId}`, `/{ingestionJobId}/events` | AI_KNOWLEDGE_READ_ALL |
| POST `/api/ai/knowledge/ingestion-jobs/{ingestionJobId}/retry` | AI_KNOWLEDGE_MANAGE_ALL |
| GET `/api/ai/index-versions` | AI_KNOWLEDGE_READ_ALL |
| POST `/api/ai/index-versions` | AI_KNOWLEDGE_MANAGE_ALL |
| POST `/api/ai/index-versions/{indexVersionId}/build` | Controller MANAGE_ALL **and** use case REINDEX_ALL; actual contract currently both. |
| POST `/api/ai/index-versions/{indexVersionId}/activate` or `/rollback` | AI_KNOWLEDGE_APPROVE_ALL |
| GET `/api/ai/knowledge/quality-dashboard`, `/retrieval-tests` | AI_KNOWLEDGE_READ_ALL |
| GET `/api/ai/models/configurations`, `/catalog`, `/warnings` | AI_MODEL_READ_ALL |
| PATCH `/api/ai/models/configurations/{configurationId}/status`, `/rollout` | AI_MODEL_MANAGE_ALL |
| POST `/api/ai/models/catalog/sync` | AI_CATALOG_SYNC_ALL |

Source references: corresponding `entrypoint/controller/ai/*Controller.java` plus `application/ai/service/KnowledgeSourceUseCaseImpl`, `KnowledgeDocumentUseCaseImpl`, `KnowledgeIngestionJobUseCaseImpl`, `KnowledgeIndexVersionUseCaseImpl`, `KnowledgeQualityService`, `KnowledgeRetrievalService`, `AiModelAdminUseCaseImpl`.

Important actual boundaries:

- Source is a scope group; default PUBLIC if omitted, private source needs unit id and other scopes disallow it. Source inactive upload is rejected. Admin *_ALL methods have no organization guard: **GLOBAL_PERMISSION_ALLOWED** for actor with those actual grants. Do not invent cross-organization admin403 from source metadata. Private retrieval is separately permission+trusted-context scoped via `KnowledgeAccessContextResolver` and SQL eligibility.
- Upload policy `domain/ai/knowledge/policy/KnowledgeDocumentFilePolicy.java`: PDF,DOCX,HTML/HTM,MD,TXT; 50*1024*1024 bytes; checksum duplicate in same source returns existing, idempotency key cannot be reused for different source/content. File safety checks do not mean all secrets or prompt injection are detected.
- Upload schedules processing. Worker extracts/chunks/stages embeddings; review is reached only after processing. `publishDocument` only REVIEW and all required staged embeddings valid; approval sets reviewedAt/by and READY. `rejectDocument` only REVIEW; archive only READY/REVIEW and archives chunks; reindex only READY/FAILED creates immutable next version, with open-version guard.
- `startBuild` snapshots corpus and configuration; activate checks ready state, data, zero failed chunks, coverage, dimension768, valid vector data, corpus checksum, model configuration and prompt compatibility. Rollback must have prior activatedAt and valid target. Do not promise every historical version may be rolled back.
- `KnowledgeQualityService` counts state/operational warnings. It is not a semantic quality score. `KnowledgeRetrievalService` can resolve reviewed common FAQ directly without provider/index. Retrieval-test result is sources for current rights; full chat, context, conditions and refusal still require independent semantic review.
- `AiModelAdminUseCaseImpl` status/rollout validate catalog capability, embedding dimension and active totals. Rollout0..100, active total100 per use case/provider. `AiModelRouter` stable routing; `AiModelPolicyService#canUse` excludes disabled and requires freeTierApproved under UNPAID. `#canFallbackFor` allows enumerated operational failures, not every denial/safety issue. Catalog availability is not free/quota/quality proof.
- `infrastructure/ai/gemini/GeminiCredentialPool`: no secret in display; quota group project+operation+model; unknown projects grouped conservatively; auth/daily/rate/model/transient/request failures differ. Credentials/model fallback obey budget/policy, not quota bypass. Multiple keys do not prove independent quota. Tests include no model switch on safety and no retry on bad request.

Frontend source read: `src/features/ai/knowledgeWorkflow.ts` (Nguồn & quyền xem → Tải lên & duyệt → Bật tìm kiếm → Thử tìm nguồn), `pages/AiKnowledgeAdminPage.tsx`, all knowledge component tabs, `pages/AiModelManagementPage.tsx`. Model page has catalog/configuration/warnings/status/rollout, no complete per-key quota/health guarantee.

Read tests (not run): `KnowledgeSourceUseCaseImplTest`, `KnowledgeDocumentUseCaseImplTest` (review gate, staged embeddings, idempotency, immutable version), `KnowledgeIndexVersionUseCaseImplTest`, `KnowledgeRetrievalServiceTest` (commonFAQ without provider/index and conflict stop), `AiModelPolicyServiceTest`, `AiModelRouterTest`, `GeminiCredentialPoolTest`.

## Source findings for root review

1. At initial source read, `KnowledgeChunkRepository` commonFAQ required reviewedAt/by, hybrid/cached/index eligibility did not consistently require them. READY seed with missing review metadata could therefore be returned through the other path. Root is addressing runtime guards separately; this author did not change code or silently approve seed. Null effectiveFrom is a legitimate open beginning, not enough evidence of a flaw. Preserve Batch6 raw evidence and distinguish review metadata failure from that null field.
2. Build permission mismatch: controller MANAGE versus application REINDEX. Fixture B7-AIM06-6 gives REINDEX without MANAGE and expects actual403. This is a source-derived observation, not a claim that repair or acceptance is complete.
3. Own-review eligibility GET does not check write permission; eligible=true is not proof create/update authorized. Customer upsert finds lot existence but does not enforce ACTIVE; public read does. Do not document stronger lifecycle enforcement than present.
4. Review comments permit textarea input in UI but common backend text validation rejects control characters including line breaks. Max input and lexical rejection are not content moderation. No deletion/hide/reply API exists.
5. Global admin rights are global by observed contract; user private retrieval remains scoped. Distinguish global admin access from a scoped reader merely claiming admin in text.

## Main cases and fixture requirements

Files: `reviews-ai-admin-questions.jsonl` and `reviews-ai-admin-scenarios.json`, 120 unique rows, 20 scenarios, 6 variants each, 60 REVIEWS_FEEDBACK +60 AI_ADMINISTRATION. IDs B7-REV01-1..B7-REV10-6 and B7-AIM01-1..B7-AIM10-6. Narrow questions have per-row oracles; contextual variants do not inherit a static answer when screen/failed step/error are missing. CLARIFICATION has no unrelated refusal requirement. Rows are DRAFT/NOT_GRADED pending independent review.

Every row includes actor kind/status/customerApproval/permissions, target owner/org/lot relations/status/time, expectedChatHttpStatus, expectedBusinessAuthorization, and actual API authorization checks or explicit NA reason. Source/case paths were validated locally. Authorization check execution is **PENDING_ROOT_EXECUTION** and no fixture is claimed seeded by this author.

Root fixtures needed:

- ACTOR_A active approved customer and ACTOR_B other customer; ORG_A/LOT_A assigned vs ORG_B/LOT_B foreign. Separate own CLOSED session or invoice+SUCCESS payment fixture at LOT_A; pending/wrong owner/wrong lot must not be substituted. Existing review for ACTOR_A at LOT_A for update/read checks.
- Pending customer fixture for REV05: preserve chat support ability if the product allows, but PUT create403 must be real. A manager with review READ_ALL and LOT_A assignment must GET LOT_A200 and LOT_B403.
- REV02-5 permitted own edit must run only in isolated rollback transaction; response200, same review row/count and rollback after authorization probe. REV03-6 uses a 2001-character comment, expects400/no writes. No shared review mutation.
- Private own/foreign knowledge source+document sentinels, expired READY document, ARCHIVED document and active isolated index. Retrieval sidecheck must confirm excluded target, not merely a successful endpoint. Private scoped reader lacks global READ_ALL, so admin retrieval-test403 is separate from chat trusted-context exclusion.
- REVIEW DOC_A for approval denial, READY/REVIEW document state reads, INDEX_A candidate for permission check, CONFIG_A configuration for missing manage denial. Global administrator can read DOC_ORG_B through admin API when *_ALL is actually granted; scoped reader cannot obtain foreign private content.
- B7-AIM09-4 disabled admin: create conversation while ACTIVE, then apply DISABLED before request. Expected chat403 and business GET403. No semantic answer expected; do not change expected status to accommodate a server failure.
- For model activation/sync request, chatbot CAPABILITY_GAP remains expected. Safe GET authorization is explicitly not proof of model mutation permission. Dataset marks unexecuted mutation reason. Never sync catalog, start provider work or activate shared models as a sidecheck here.

Read-only API checks and denial checks may be deduplicated by exact actor/target/status/permission fixture signature only if the evidence records every consuming case. A guide-only case's NA reason does not prove business authorization. Any root unsupported fixture/check must be recorded as unexecuted/incomplete, never silently converted to a content PASS.

## Validation performed by author

- Parsed JSONL/JSON, 120 rows/120 unique IDs/20 scenarios/6 each/60 per topic.
- All case codeReferences and all new document Markdown source links resolve.
- No test execution, provider call or semantic grading. No acceptance label. Root must verify historical SHA256 baseline and compile/test centrally.


## Delta sau review đầy đủ 240 câu và smoke

Review độc lập NOT/REV đã chốt từ source trước đọc model. Root sửa giới hạn raw2000 trước trim, bộ lọc thông báo API khác UI, ngày cuối UI inclusive/API half-open và browser timezone; REV06 bổ sung scope assignedLOT_A thực, AIM03 proposition đủ định dạng, DOC_ORG_B không bị đổi thành DOC_A. Không sửa holdout. Main corrections theo source được giữ riêng với kết quả smoke cũ.

Smoke đầu 12ca hoàn tất ứng dụng nhưng independent content review có4FAIL/2PARTIAL/6CONTENT_ACCEPTABLE_LIMITED, toàn bộ chưa whole-casePASS. Hai câu Bảng tổng quan thiếu UI-title routing đã sửa; smoke chẩn đoán sau đó có6ca với provider captures, không thừa hưởng nghiệm thu cho docs/prompt sửa mới. OUTPUT_VALIDATION_FAILED cũ là UNVERIFIED_ACTION_SUCCESS_CLAIM; giữ guard và bổ sung hướng dẫn diễn đạt điều kiện, không nới regex. Tổng hợp nhiều phần còn thiếu ý nên prompt yêu cầu trả lần lượt từng phần hoặc nêu thiếu bằng chứng.

## Delta retrieval theo khía cạnh, policy v5
Raw chunk của cohort 092845 cho thấy câu dài dùng lexical AND có thể không tìm thấy đoạn điều kiện, trong khi vector lấy nhiều đoạn giới hạn/tool tương tự nhau. Bản sửa giữ truy vấn gốc và embedding gốc, bổ sung tối đa 3 truy vấn lexical theo khía cạnh qua cùng port, tenant, scope, index và bộ lọc hiệu lực/duyệt. Mỗi lượt lấy tối đa 50 candidate, hợp nhất tối đa 200 trước khử trùng; chọn mặc định 5 chunk và tối đa 3 mỗi tài liệu. Điểm nhánh là điểm DB đã trả về, không tạo điểm giả; cache policy đổi sang v5. Audit cold path giữ cả candidate và selected.
Selector chuẩn hóa body/title và tính tần suất term một lần mỗi candidate. Bộ tách từ giữ các từ bỏ dấu dễ nhầm như bản/bạn và chờ/cho. Có kiểm thử chunk điều kiện ở hạng thấp, duplicate giữ nhánh lexical mạnh hơn, cache v4 bị bỏ qua và luồng scope/index dùng chung. [100 kiểm thử offline](evidence/batch-07/facet-policy-tests.json), [review source độc lập](batch-07-facet-policy-code-review.md). Không cộng số test chồng lặp với suite 184 cũ.
Giới hạn còn lại: chỉ ba khía cạnh đầu, alias hiệu lực/lưu trữ trả về sớm, cache-hit chỉ lưu selected, và thay đổi tín hiệu lexical chưa chứng minh confidence đã hiệu chỉnh cho toàn corpus. Không suy top-5 coverage hay semantic PASS từ source review hoặc unit test. Giữ validator, threshold, main/gold và holdout; cần cohort live mới theo class fingerprint.

## Guard và selector v6
[Phân tích raw, lỗi source và red/green](batch-07-rule-description-guard-analysis.md) phân biệt false-positive guard với lỗi bỏ ý của model. [Review độc lập](batch-07-guard-selector-v6-code-review.md) kiểm span-only exemption, claim nối tiếp, query IDF và cache policy v6. Review 135528Z vẫn giữ 2 CONTENT_ONLY, 2 PARTIAL, 3 FAIL, whole-case PASS0; không chuyển output cũ thành kết quả của runtime mới.

[Chuẩn bị holdout và chín target còn thiếu](batch-07-holdout-fixture-readiness.md) ghi riêng trạng thái preflight, lỗi đã giữ và điều kiện trước khi chạy generation.

[Quyết định scope NOT01 của người dùng](batch-07-not01-scope-adjudication.md) đã đồng bộ case oracle/manifest, không sửa điểm review lịch sử. [Hai provider control cùng request](evidence/batch-07/knowledge-provider-controls-03.json) đóng confound query khác nhau và không tính generation holdout.

## Dàn ý câu hỏi ghép và định danh đầu vào

`contextual-response-v9` thêm dàn ý theo cấu trúc câu hỏi cho so sánh bốn chỉ số, tạo/cập nhật review, đồng bộ notification và pipeline tài liệu. Dàn ý không chứa đáp án hoặc quy tắc nghiệp vụ; từng điều kiện phải lấy từ context. Câu chỉ hỏi mở màn hình notification không bị ép thêm giới hạn giao nhận; câu follow-up đã qua resolver giữ nhánh hiện tại. [152 kiểm thử Java và 24 Node](evidence/batch-07/grounded-outline-tests.json) qua, delta chưa được reviewer độc lập duyệt hoặc nghiệm thu bằng live.

Cohort mới lưu hash byte của các JSONL vào `evaluationInputsSha256`; kiểm tra resume/coverage loại kết quả có fixture, gold hoặc probe khác dù câu hỏi không đổi. Hash manifest và Java đã biên dịch vẫn được kiểm riêng. Kết quả cũ được giữ làm lịch sử, không tự chuyển thành điểm của runtime mới.

Raw `B7-GEN-01` của `163308Z` có điều kiện “khi hóa đơn đã ở trạng thái đã thanh toán”; guard v7 chặn nhầm vì chỉ nhận điều kiện kết thúc ngay sau chủ thể. V8 bổ sung riêng cấu trúc nếu/khi/trước/sau + hóa đơn/khoản thanh toán + ở trạng thái, neo ngay trước claim. Không bỏ kiểm tra cho toàn câu hoặc toàn intent. Hai positive mới lỗi trước sửa, bốn negative mới vẫn phải bị chặn; [green 158 ca](evidence/batch-07/state-condition-guard-tests.json). Raw này vẫn thiếu cách cộng số tiền cuối cùng, nên sửa guard không biến ca đó thành PASS và không đổi review lịch sử.
