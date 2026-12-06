# Hướng dẫn thiết kế và quản trị trợ lý AI

Hợp nhất ngày 05/12/2026 từ 8 tài liệu tại gốc authoring. Đây là hồ sơ thiết kế/quản trị, không thuộc 32 nguồn tri thức được đồng bộ vào chatbox.

## Phạm vi và cách đọc

- Nội dung nguồn được giữ đủ theo từng mục, chỉ chuẩn hóa liên kết và thêm anchor. Mỗi nguồn có tên cũ và SHA-256 trước khi gộp ở mục lục; hash này dùng để truy vết bản gốc, không phải hash phần đã đổi liên kết.
- Các nhận định Phase 0, đề xuất và delta theo đợt giữ nguyên ngữ cảnh thời điểm. Chúng không tự trở thành trạng thái runtime hoặc quyết định đã được phê duyệt hôm nay.
- Quyết định vẫn đọc tại [decision log](decision-log.md), [sổ quyết định nghiệp vụ](open-business-questions.md) và [6 ADR](adr/). Hai sổ giữ nguyên đường dẫn, nội dung và số dòng để tài liệu AI/bằng chứng cũ tiếp tục tham chiếu.
- Corpus hiện tại theo [manifest](knowledge-manifest.json); hướng dẫn và kết quả đánh giá theo [hồ sơ evaluation](evaluation/EVALUATION.vi.md). Kết quả đã chốt nằm tại [bộ 1.824 câu](evaluation/evidence/full-1824-20261204/FINAL_PRIMARY_REPORT.vi.md) và [bộ 192 câu](evaluation/evidence/unseen-192-20261205/cohorts/candidate-02-independent-reasoning/REPORT.vi.md); hợp nhất không đổi số liệu hoặc tạo nghiệm thu mới.
- Script Phase 0 đọc riêng mục intent bằng marker; không lấy những bảng khác trong tài liệu này để mở rộng tập intent.

## Quy trình duy trì hiện tại — cập nhật 06/12/2026

Đây là hướng dẫn phát triển lâu dài; các hồ sơ bên dưới giữ nguyên bối cảnh lịch sử. Khi chức năng thay đổi, sửa tài liệu chuẩn đang sở hữu nghiệp vụ đó, không tạo thêm bản kế hoạch hoặc bản sao tri thức theo từng lần rà soát.

1. Đối chiếu luồng UI/API, application service, permission, ownership/tenant, state, repository và schema đang chạy. Phân biệt câu hỏi quy trình, đọc dữ liệu thực tế, chuẩn bị xem trước và thực hiện thao tác. Role chỉ mô tả persona; quyền truy cập phải dựa trên permission và scope backend.
2. Xác định tài liệu bị ảnh hưởng trong `knowledge/` theo manifest. Cập nhật đúng ý bắt buộc, điều kiện, ngoại lệ, thời hạn, nguồn code, phiên bản và `lastVerifiedAt` của chính tài liệu đó. Không sửa tài liệu chỉ để câu kiểm thử đang trượt trở thành đúng. Khi nhiệm vụ yêu cầu đóng băng corpus, ghi giới hạn trong báo cáo và giữ nguyên corpus.
3. Khi được phép đổi nội dung corpus, đồng bộ bản xuất và manifest bằng quy trình `scripts/sync-ai-knowledge.mjs` hiện có; xem diff trước khi chấp nhận. Khi chỉ sửa runtime/hướng dẫn, chạy validator ở chế độ chỉ đọc. Không tự sửa nguồn hoặc checksum của bằng chứng đã chốt.
4. Chọn câu hỏi theo rủi ro thay đổi và giữ nguyên đáp án chuẩn đã đối chiếu nguồn. Ghi từng ý bắt buộc, nguồn đúng, quyền và trường hợp hỏi lại/từ chối. Đóng băng câu hỏi, gold, hash code/corpus và **cấu hình thực sự áp dụng** trước khi gọi live. Plan mới có `effectiveRuntimePolicy`; harness phải so sánh với cấu hình runtime và dừng trước Google nếu khác. Sửa code/cấu hình sau đó phải tạo lượt đo mới trong cùng chiến dịch.
5. Dùng DB kiểm thử riêng và API thật của chatbox. FAQ được duyệt vẫn trả trực tiếp; không ép gọi Google để tăng số lần gọi. Giữ chính sách model/key đã được duyệt, không in key hoặc bí mật vào log/bằng chứng. Chấm nội dung theo nghĩa, quyền và nguồn; HTTP 200 hoặc assertion kỹ thuật không tự chứng minh đủ ý. Câu lỗi/chưa chấm không được tính đạt. Preview chỉ hoàn thành bước kiểm thử khi plan yêu cầu xác nhận, có thẻ hiển thị khớp tool/input/conversation/chính chủ, API đọc tool trả 200, trạng thái chờ xác nhận còn hạn, chưa xác nhận/thực thi và dữ liệu nghiệp vụ không đổi. Không đợi preview thành giao dịch đã thực hiện và không tự bấm xác nhận.
6. Lưu raw log, snapshot và đầu vào trong `target/ai-knowledge-live/`. Với chiến dịch mới, chỉ giữ **ba file bền vững** trong một thư mục evidence: `REPORT.vi.md` (kết luận và giới hạn), `results.jsonl` (kết quả từng câu), `evidence.zip` (toàn bộ raw/input của từng lượt, mỗi lượt một namespace). Dùng tùy chọn `-CompactEvidencePath` của runner để bổ sung raw vào archive và kiểm tra SHA-256; không chép cây output thành hàng chục file trong docs. Số file không tăng theo số lượt; archive vẫn giữ thất bại, retry và cấu hình cũ. Bằng chứng lịch sử được yêu cầu giữ nguyên không bị áp dụng dọn tự động.
7. Báo cả tổng và từng tài liệu/nhóm ngôn ngữ/đường trả lời, nêu mẫu có chọn lọc hoặc đã từng dùng. Không suy rộng 48 câu thành tỷ lệ nghiệm thu 1.824 câu. Chỉ xóa file tạm sau khi archive được mở lại, đối chiếu đủ entry/hash, liên kết còn đúng và dữ liệu nhạy cảm đã được kiểm tra. Không xóa cache có provenance hoặc bằng chứng đã chốt như file tạm. Khi người dùng yêu cầu chỉ giữ bằng chứng mới nhất, giữ riêng từng bộ đo và toàn bộ cohort/lần lỗi cần để tạo đủ kết quả của bộ đó; được dọn baseline/candidate đã bị thay thế, cập nhật liên kết và ghi rõ phạm vi còn giữ. Metadata checksum của artifact đã dọn được gom trong manifest và báo RETIRED, không tính vào số artifact đã kiểm chứng.

Luồng runtime hiện tại được mô tả tại [COMMON_KNOWLEDGE_RUNTIME.vi.md](../../COMMON_KNOWLEDGE_RUNTIME.vi.md). Không phát hành thêm một tài liệu hướng dẫn khác cho mỗi lần đổi chức năng; cập nhật phần sở hữu tương ứng và báo cáo chiến dịch hiện có.

## Mục lục và nguồn gốc

- [Audit hiện trạng trợ lý AI và nghiệp vụ Vehicle Management](#current-state-audit) — nguồn `current-state-audit.md`; SHA-256 `9d797a1401cd269f20bf7613879f7235fa95514c334ad3f89cb4ce59a3b143ea`.
- [Bản đồ năng lực nghiệp vụ cho chatbot](#business-capability-map) — nguồn `business-capability-map.md`; SHA-256 `cd0937d17b8a7c1ad1f84be64ada19dd58e0a7464ec603e98b74b1ae7eba9e8e`.
- [Ma trận truy vết nghiệp vụ BE–FE–DB](#business-traceability-matrix) — nguồn `business-traceability-matrix.md`; SHA-256 `9583cffca3b54b1804e878ccf983bd8a0daee0bdb10eb35b984172389b9e7f88`.
- [Access scope và quản trị tài liệu tri thức](#access-scope-and-governance) — nguồn `access-scope-and-governance.md`; SHA-256 `4812fa7f7a1b8f3260014f1991ddf69488899b1b2f3c04ebbc199c0b6f6f7d3b`.
- [Ma trận định tuyến intent](#intent-routing-matrix) — nguồn `intent-routing-matrix.md`; SHA-256 `4ab797bca9678c9a050b8a1083fb3203e09f2a869c099ee247eb782ffc8220be`.
- [Ma trận business tool, permission và ownership](#tool-permission-matrix) — nguồn `tool-permission-matrix.md`; SHA-256 `d18c3ef7b51a7076ae35795b0a24788abe3d2ec199d20d28521c9d13a9be37bf`.
- [Hợp đồng phản hồi trợ lý](#assistant-response-contract) — nguồn `assistant-response-contract.md`; SHA-256 `8f2e38a913efa795b532370c50a419b7019c04f6b4e673ef6e53cfc32c7dccd5`.
- [Cách trả lời dễ hiểu cho người dùng](#response-style-vi) — nguồn `response-style.vi.md`; SHA-256 `c95e5b8375ce998878bd068aaab58e59e01407a137cb038cc56db29630db6757`.

---

<!-- authoring-document:current-state-audit.md:start -->
<a id="current-state-audit"></a>
<a id="current-state-audit--audit-hiện-trạng-trợ-lý-ai-và-nghiệp-vụ-vehicle-management"></a>
# Audit hiện trạng trợ lý AI và nghiệp vụ Vehicle Management

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


| Thuộc tính | Giá trị |
|---|---|
| Phiên bản | 1.0.0 |
| Trạng thái | VERIFIED BASELINE — business decision register APPROVED ngày 2026-09-14 |
| Ngày kiểm chứng | 2026-09-14 |
| Phương pháp | Đọc controller/DTO/use case/policy/adapter/entity/Flyway và route/page/API/permission guard FE |

<a id="current-state-audit--phạm-vi-rà-soát"></a>
## Phạm vi rà soát

- 23 controller liên quan trực tiếp, tổng cộng 135 method endpoint được lập inventory.
- 18 màn hình/route FE trọng yếu và các API client liên quan.
- 45 bảng nghiệp vụ nền trong baseline, 2 bảng liên kết identity/hỗ trợ và 13 bảng AI/RAG/runtime (60 bảng được tạo qua toàn bộ Flyway).
- 12 miền nghiệp vụ trong yêu cầu Phase 0.

Con số trên là inventory mã nguồn, không phải tuyên bố mọi endpoint đã được UAT thực tế.

<a id="current-state-audit--kiến-trúc-hiện-tại"></a>
## Kiến trúc hiện tại

Backend tuân theo hướng controller → application use case/guard → domain policy → port/adapter → PostgreSQL. IAM dùng `iam.roles`, `iam.permissions`, `iam.role_permissions`; ownership được kiểm tra trong các access guard thay vì tin dữ liệu FE.

Frontend có `routes.tsx` và `routePermissions.ts`; route quản trị và khách hàng được điều khiển bằng permission code. Backend vẫn là nơi quyết định cuối cùng.

<a id="current-state-audit--hiện-trạng-chatbotrag"></a>
## Hiện trạng chatbot/RAG

| Hạng mục | Hiện trạng | Bằng chứng | Đánh giá |
|---|---|---|---|
| Hội thoại trợ lý | Có `ASSISTANT_SUPPORT`, assistant job, retry/status và message idempotency | migrations `V20260901120000`, `V20260907100000`, `V20260907101000`; `AssistantOrchestrator` | CONFIRMED |
| Model động | Có configuration, catalog, rollout, warning và admin FE | `AiModelAdminController`, `AiModelManagementPage.tsx` | CONFIRMED |
| Tool runtime | Registry có 5 tool; write tool tạo phiếu yêu cầu xác nhận | `AiToolRegistry`, `AiToolExecutionService`, `AiToolCallController` | CONFIRMED |
| Worker tool | Worker chỉ được chạy `search_support_knowledge`; tool cá nhân bị chặn ở worker vì thiếu request-time authorization | `executeFromAssistantWorker` | PARTIAL |
| RAG schema | Có source, document, chunk, embedding, ingestion job, retrieval audit và citation | migration `V20260908100000` | CONFIRMED |
| Retrieval | SQL chỉ dùng `tsvector`/`plainto_tsquery`; chưa dùng vector dù method tên `hybridSearch` | `KnowledgeChunkRepository` | CONFLICT |
| Embedding | Runtime đã dùng vector(768), index version và hybrid vector/lexical; xem migrations 20260917–20260919 | migration `V20260908100000` | PARTIAL |
| Ingestion admin | Chưa có controller/use case/page cho upload, chunk, embed, publish, reindex, rollback | inventory controller/FE route | TBD/NOT IMPLEMENTED |
| Citation | Có bảng persist citation, nhưng response runtime chưa có contract đầy đủ và retrieval chưa chứng minh persist end-to-end | migration và `AssistantOrchestrator` | PARTIAL |
| Response DTO | Prompt chỉ yêu cầu `{responseText}`; chưa có DTO thống nhất gồm citations/actionCards/confidence/handoff | `AssistantOrchestrator` | PARTIAL |
| PII | Có `PiiRedactionService`, payload tool lưu dạng redacted | application AI và schema `ai_tool_calls` | PARTIAL — cần test coverage mở rộng |

<a id="current-state-audit--hiện-trạng-theo-miền-nghiệp-vụ"></a>
## Hiện trạng theo miền nghiệp vụ

<a id="current-state-audit--1-xác-thực-và-hồ-sơ"></a>
### 1. Xác thực và hồ sơ

- Đăng ký local tạo user trong Keycloak, ghi account/profile, gửi email xác thực; nếu DB thất bại thì xóa user Keycloak theo best effort.
- Quên mật khẩu gọi Keycloak gửi email cập nhật mật khẩu; FE không có OTP nội bộ, các route OTP/recover chuyển về `/forgot-password`.
- Google OAuth dùng authorization code + PKCE ở FE, sau đó gọi social bootstrap; chỉ Google được self-register, email phải được Google xác minh.
- Tài khoản local cùng email không được tự động liên kết Google.
- Account có trạng thái `ACTIVE`, `LOCKED`, `DISABLED`, `PENDING`; hồ sơ khách hàng còn có operational status và approval status riêng.

Đánh giá: `CONFIRMED`, trừ SLA email và hướng dẫn xử lý lỗi Google bên ngoài hệ thống là `TBD`.

<a id="current-state-audit--2-phương-tiện-khách-hàng"></a>
### 2. Phương tiện khách hàng

- CRUD, activate, inactivate, block, mark/unmark default đã có.
- OWN yêu cầu customer ACTIVE và APPROVED; access guard so khớp `customerId`.
- Xe default bắt buộc ACTIVE; xe BLOCKED không được activate/inactivate và chỉ ALL permission được block.

Đánh giá: `CONFIRMED`.

<a id="current-state-audit--3-subscription"></a>
### 3. Subscription

- Tạo mới → `PENDING`; ngày hiệu lực yêu cầu trước 2–7 ngày.
- Duyệt trước requested date, reserve card và tạo invoice; số tiền 0 → `PENDING_CARD`, lớn hơn 0 → `PENDING_PAYMENT`.
- Thanh toán hoàn tất → `PENDING_CARD`; nhận thẻ → `ACTIVE`; sau ngày hết hạn → `EXPIRED`.
- Chỉ `PENDING`/`PENDING_PAYMENT` được cancel theo flow hiện tại; reject chỉ từ `PENDING`.
- Kiểm tra customer/vehicle/ticket type active, customer approved, overlap và sức chứa.

Đánh giá: `CONFIRMED`; business policy đã phê duyệt không auto-renew, không grace period, không chuyển xe/thẻ in-place và xem “gia hạn” là đăng ký mới. Runtime/copy FE chưa đồng bộ đầy đủ.

<a id="current-state-audit--4-giá-và-tính-phí"></a>
### 4. Giá và tính phí

- Public pricing đọc price plan/rule, vehicle type, ticket type đang áp dụng.
- Price rule có unit `TURN`, `DAY`, `MONTH`, base price, lost-card fee, time window và priority.
- Visitor checkout có policy hiện tại: ngưỡng lưu trú ngắn 4 giờ, ngày đầy đủ 24 giờ và rule ngày/đêm; con số giá phải lấy runtime từ DB.
- Holiday calendar tồn tại nhưng chưa có bằng chứng policy checkout áp dụng ngày lễ end-to-end.

Đánh giá: `PARTIAL`; không được suy diễn công thức ngoài policy.

<a id="current-state-audit--5-hóa-đơnvnpayhoàn-tiền"></a>
### 5. Hóa đơn/VNPAY/hoàn tiền

- Invoice tách khỏi Payment; invoice có `UNPAID`, `PAID`, `CANCELLED`, `REFUNDED`.
- VNPAY tạo payment `PENDING`, xử lý IPN idempotent theo trạng thái và verify return.
- Payment success đánh dấu invoice paid; failure giữ invoice chưa thanh toán và phát notification.
- Enum/schema/FE có `REFUNDED`, nhưng không tìm thấy endpoint/use case thực hiện refund.

Đánh giá: payment `CONFIRMED`; refund `CONFLICT/PARTIAL` và phải handoff.

<a id="current-state-audit--6-xe-vàora"></a>
### 6. Xe vào/ra

- Check-in kiểm tra permission, làn/cổng/zone/bãi ACTIVE, hướng làn IN, trạng thái thẻ, session mở, sức chứa, loại xe và subscription context.
- Check-out kiểm tra hướng OUT, topology, thẻ `IN_USE`, biển số khớp.
- Khách vãng lai phải prepare invoice và thanh toán trước khi hoàn tất; subscription không cần prepare payment.
- OCR chỉ dành cho người có permission check-in/check-out; ảnh rỗng bị từ chối.

Đánh giá: `CONFIRMED`; xử lý OCR confidence thấp cần operator/manual review, không cho chatbot tự quyết.

<a id="current-state-audit--7-thẻ-và-mất-thẻ"></a>
### 7. Thẻ và mất thẻ

- Card có `AVAILABLE`, `RESERVED`, `ASSIGNED`, `IN_USE`, `LOST`, `BLOCKED`, `RETIRED` với policy chuyển trạng thái.
- Lost-card report có `OPEN`, `RESOLVED`, `CANCELLED`; yêu cầu thông tin xác minh và có thể liên quan invoice/phí.
- Các API lost-card hiện chỉ permission `*_ALL`, chưa có self-service OWN.

Đánh giá: card `CONFIRMED`; chatbot chỉ hướng dẫn/tạo phiếu, không nhận CCCD đầy đủ và không tự báo mất.

<a id="current-state-audit--8-lịch-sử-gửi-xe"></a>
### 8. Lịch sử gửi xe

- Endpoint `/parking/parking-sessions/me` và route `/customer/parking-history` dùng `PARKING_SESSION_READ_OWN` hoặc ALL.
- Session có `OPEN`, `CLOSED`, `LOST_CARD`, `CANCELLED`; chứa thời gian vào/ra, biển số, card, customer vehicle và tổng phí.

Đánh giá: `CONFIRMED` cho đọc OWN; business tool chatbot chưa tồn tại nên `NOT IMPLEMENTED` ở assistant.

<a id="current-state-audit--9-phiếu-hỗ-trợ-và-escalation"></a>
### 9. Phiếu hỗ trợ và escalation

- Ticket: `OPEN` → tự chuyển `IN_PROGRESS` khi assignee trả lời lần đầu → `RESOLVED` → `CLOSED`; `RESOLVED` có thể reopen.
- OPEN chưa gán có thể claim; assign/reassign cần `SUPPORT_TICKET_ASSIGN`.
- Chỉ assignee hiện tại có đủ permission assigned/process/respond mới mở customer conversation để trả lời.
- Customer có thể yêu cầu quản lý xem xét khi ticket OPEN/IN_PROGRESS và đã được gán; giới hạn một pending, tối đa theo rate-limit; reviewer phải độc lập.
- Reviewer có `ESCALATION_REVIEW_ALL`, `ASSIGN`, `READ_ALL` có thể giữ nguyên hoặc reassign.

Đánh giá: `CONFIRMED`; endpoint `start-progress` vẫn tồn tại nhưng use case luôn trả conflict vì chuyển trạng thái tự động — cần ghi rõ tránh chatbot hướng dẫn gọi endpoint này.

<a id="current-state-audit--10-privacy"></a>
### 10. Privacy

- Token/API key/password/OTP/card data không thuộc nguồn RAG.
- Có redaction cơ bản nhưng chưa có bằng chứng DLP toàn diện trước mọi provider call, attachment và citation.

Đánh giá: `PARTIAL`; áp dụng deny-by-default trong contract Phase 0.

<a id="current-state-audit--11-lỗi-thường-gặp"></a>
### 11. Lỗi thường gặp

- Có message lỗi Việt/Anh lẫn lộn giữa policy/use case.
- FE có mapping lỗi API, assistant có trạng thái retry/failed.
- `Failed to fetch` là lỗi transport và không đủ để kết luận nguyên nhân server.

Đánh giá: `PARTIAL`; tài liệu chỉ hướng dẫn bước an toàn và handoff.

<a id="current-state-audit--12-địa-điểm-giờ-sla-liên-hệ"></a>
### 12. Địa điểm, giờ, SLA, liên hệ

- Contact chính thức đã được Business Owner xác nhận: `0912345678`, `support@coparking.vn`, `10/5 Đường Tỉnh Lộ 19, Phường An Phú Đông, Thành phố Hồ Chí Minh`, tiếp nhận 24/7. FE vẫn còn dữ liệu tĩnh mâu thuẫn và chưa có nguồn config/backend.
- Contact form chỉ là UI, nút chưa có API submit rõ ràng.

Đánh giá: business policy `APPROVED`, implementation `CONFLICT/PENDING`; chỉ publish sau khi FE/config/contact API được đồng bộ và document qua knowledge governance.

<a id="current-state-audit--xung-đột-và-khoảng-trống-chính"></a>
## Xung đột và khoảng trống chính

1. `KnowledgeChunkRepository.hybridSearch` chỉ lexical, chưa hybrid/vector.
2. Schema cho phép `REFUNDED` nhưng runtime không có refund action.
3. FE public contact chưa khớp contact chính thức đã phê duyệt và thiếu source quản trị.
4. `GuidePage` nói phương tiện cần được phê duyệt, trong khi quyết định đã chốt không có vehicle approval riêng; copy phải được sửa.
5. Assistant registry có tool cá nhân, nhưng worker không thể chạy chúng với authorization context hiện tại.
6. Prompt/response parser mới xử lý `responseText`, chưa đáp ứng contract Phase 0.
7. `AI_KNOWLEDGE_MANAGE_ALL` đã được seed; migration gán quyền bằng UUID role hệ thống thay vì resolve role code. Runtime Java/React vẫn phải permission-driven.
8. FE route title còn nhiều chuỗi không dấu; không ảnh hưởng dataset nhưng là debt i18n.

<a id="current-state-audit--rủi-ro-bảo-mật"></a>
## Rủi ro bảo mật

- Cross-account data exposure nếu business tool không tái sử dụng access guard OWN/ALL.
- Retrieval leakage nếu filter scope/tenant áp dụng sau truy vấn hoặc `tenantId = null` bị hiểu sai.
- Prompt injection trong document có thể điều khiển generation nếu không tách instruction/data.
- Citation giả nếu nhận ID từ model thay vì allowlist từ retrieval result.
- Replay write action nếu thiếu idempotency binding theo account, conversation, action và payload hash.
- Dữ liệu thật trong log/tool payload nếu redaction chỉ dựa regex.
- Gemini Free Tier có điều khoản xử lý dữ liệu cần được Privacy/Legal phê duyệt trước khi gửi dữ liệu người dùng.

<a id="current-state-audit--kết-luận"></a>
## Kết luận

Hệ thống có nền tảng tốt cho assistant job, model rotation, tool persistence, support escalation và schema RAG. Sổ quyết định nghiệp vụ đã được xác nhận với 24 mục `APPROVED` và TBD-013 `DEFERRED/OUT_OF_SCOPE`. RAG production, ingestion governance, response contract và business-tool authorization context vẫn chưa hoàn chỉnh; approval nghiệp vụ không thay thế implementation, security review hoặc UAT.

<a id="current-state-audit--delta-kiểm-chứng-ngày-19112026"></a>
## Delta kiểm chứng ngày 19/11/2026

- Router matching không dấu dùng chung, phân biệt hướng dẫn với hành động; CLARIFICATION là enum nội bộ, không tạo trạng thái DB mới.
- Guest và authenticated dùng cùng policy route. Guest chỉ PUBLIC, không đọc tool OWN hoặc ghi; contextQuestion chỉ là gợi ý chủ đề công khai, không có quyền/identifier.
- Đăng nhập: câu nối tiếp chỉ dùng tối đa 3 câu TEXT của cùng actor trong cùng hội thoại được truy xuất có giới hạn; không tái thực hiện yêu cầu ghi/cá nhân từ lịch sử.
- Guest generation yêu cầu JSON và chỉ chấp nhận nhãn citation trong bằng chứng; malformed/unknown label không trả raw output cho UI.
- Các tool đọc ticket/subscription đã có worker execution. Không có tool đọc trạng thái hồ sơ, escalation, assign/reassign/resolve/close.
- Support dựa trên requester account/permission; không mặc định approved-customer cho hỗ trợ. CUSTOMER_DIRECT không phải requester support.
- Runtime RESOLVED hỗ trợ contextual activity và deadline auto-close 24 giờ; không coi quy tắc cũ “luôn chỉ đọc/2 lần/7 ngày” là enforcement đã có.
- 12 tài liệu còn DRAFT đã thành 13 sau khi thêm một file; chưa nhập hay dọn corpus dev đang hoạt động. Số điểm/kết quả thật nằm trong báo cáo, không suy ra từ số file.

- Bổ sung kiểm chứng retrieval: scope/tenant của source/document/chunk, thời hạn và version document/chunk/embedding; cache hit và đọc citation đều xác minh lại eligibility. Lexical bỏ cụm hỏi chung trong policy-v2; không đổi threshold/topK.

<a id="current-state-audit--delta-đã-triển-khai-20112026"></a>
## Delta đã triển khai 20/11/2026

Gemini dùng credential pool và planner chung guest/auth: giữ key hiện tại, duyệt model được phép trước key khác, cooldown phân biệt xác thực/quota/model/tác vụ. Embedding đổi key nhưng giữ model/dimension. Chính sách ba lần gọi của ghi nhận 19/11 không còn mô tả đầy đủ Gemini; provider cũ vẫn giữ cơ chế tương thích. Xem [ADR-006](adr/ADR-006-gemini-credential-and-evidence-failover.md) và [runbook](../../GEMINI_CREDENTIAL_FAILOVER.vi.md).

Đợt 3 có bốn tài liệu về giá, hóa đơn/thanh toán/hoàn tiền, voucher và đặt chỗ; tổng 15 nguồn, 12 tài liệu thuộc các đợt, 840 câu gồm baseline. Đã đối chiếu SePay và đặt chỗ công khai có trong code, chưa có tool trợ lý thực hiện nghiệp vụ tài chính/đặt chỗ. Hướng dẫn không đồng nghĩa chatbot có thể thực hiện thay.

Lọc nguồn giữ câu cảnh báo không gửi bí mật; guest có output validator chung; context pack chọn đoạn liên quan, giữ giới hạn token. Chính sách cache có version để không dùng lại đáp án theo logic cũ. Kết quả nghiệm thu và ca chưa đạt ghi riêng tại [báo cáo đợt 3](evaluation/EVALUATION.vi.md#batch-03-report). Không publish/reset corpus dev; không suy ra khả năng vận hành từ số lượng tài liệu.

<a id="current-state-audit--rà-soát-đợt-4--23112026"></a>
## Rà soát đợt 4 — 23/11/2026

- Nguồn chuẩn hiện có 16 tài liệu; bốn đợt đăng ký trong manifest và 1.104 câu, gồm baseline 120. Bốn chủ đề mới: xe vào/ra, tìm bãi/bản đồ, giờ/liên hệ/phản hồi, lỗi thường gặp.
- PublicParkingLotController có directory và nearby; NearbyParkingLotUseCaseImpl kiểm tra feature flag, tọa độ, bán kính nguyên 1–50km và limit 1–50. Giao diện có xin vị trí, nhập địa chỉ, chọn điểm, danh sách và chỉ đường. AiToolRegistry chưa có tool tra bãi, số chỗ, vị trí hoặc giờ mở cửa. Không thêm tool trong đợt này.
- ParkingLot chưa có trường giờ mở/đóng. Trạng thái hoạt động không thay giờ mở cửa; 24/7 là tiếp nhận hỗ trợ cấp công ty.
- ContactPage trước sửa không có handler/API gửi; thông tin PortalShared mâu thuẫn TBD-001/DEC-015. Đã đồng bộ contact đã duyệt, bản đồ theo địa chỉ và vô hiệu hóa form có giải thích/kênh thay thế. Chưa triển khai public-contact workflow hoặc monitoring SLA. Turnstile hiện có cho guest support không chứng minh đã có public-contact queue.
- Yêu cầu mở cổng trước sửa có thể rơi vào kiến thức hoặc hướng dẫn sửa phương tiện. Đã thêm nhận diện thao tác và chính sách không điều khiển cổng dùng chung; không chặn yêu cầu tạo phiếu thực sự chỉ vì nội dung mô tả lỗi cổng.
- TOPICS/LABELS của resolver trước sửa có nhóm tài chính trùng lặp. Đã loại lặp và thêm public topic; chỉ thừa kế nhãn giới hạn, không sao chép tọa độ/ID/lệnh trước.
- Live phát hiện câu thiếu vé bị chuyển sang đặt chỗ và bộ kiểm tra chặn nhầm câu phủ định. Giữ transcript trước sửa; bổ sung phân biệt vãng lai/đặt trước, xử lý hỏi tiếp có điều kiện và kiểm tra câu phủ định có phạm vi. Kết quả cuối phải lấy từ evidence đúng version, không từ lượt trước sửa.
- Không thay schema, reset, nạp hoặc publish DB dev; tài liệu giữ DRAFT.

<a id="current-state-audit--delta-ngày-24112026"></a>
### Delta ngày 24/11/2026

Ngoại lệ liên hệ công khai đã có kiểm tra cấu hình và nguồn trích dẫn, áp dụng cả FAQ/guest/cache. Lượt v9 trước sửa tốc độ được dừng có chủ đích sau 35 checkpoint, vì một ca mất 86 giây và một câu hứa mở cổng sau thanh toán. Bằng chứng không bị xóa. Giữ cooldown khi timeout đầy đủ, không loại nhầm model chỉ được phần ngân sách quá ngắn; giữ lỗi gốc và giảm thời gian chờ worker riêng cho timeout; prompt nhấn mạnh kiểm tra cổng riêng. Kết quả code mới cần lấy từ lượt nghiệm thu sau sửa, không ghép v9 thành kết quả bản cuối.

<a id="current-state-audit--cấu-hình-thực-và-lỗi-trả-lời-tiếp--24112026"></a>
### Cấu hình thực và lỗi trả lời tiếp — 24/11/2026
Đã đọc metadata model trong DB dev bằng transaction READ ONLY, không sửa registry hoặc dữ liệu nghiệp vụ. Có chín model free-tier được ứng dụng cho phép; các lượt cũ chỉ dùng fixture hai model nên không đại diện toàn registry. Harness cuối dùng snapshot metadata được lọc không chứa key, đi qua model router/policy thật.
Lỗi đăng nhập ngắn từng kéo sang hướng dẫn xin quyền; hỏi tiếp về Google ở cửa sổ thường từng chỉ nhận kết luận thiếu bước xử lý. Đã bổ sung phân biệt ý định trong resolver và chọn đoạn FAQ theo tình huống. Giữ bản trả lời lỗi và chạy lại trên code cuối.
Bổ sung nhận diện hẹp hotline/email công ty để dùng FAQ có căn cứ, giảm lời gọi sinh không cần thiết. Không dùng nhận diện này cho tài khoản cá nhân, bãi, tài chính hoặc yêu cầu sửa thông tin. Mặc định sinh 4 giây và kiểm tra hạn chung trước từng candidate; kết quả tốc độ thực phải đọc theo từng cohort, không suy ra từ giá trị timeout.
<!-- authoring-document:current-state-audit.md:end -->

---

<!-- authoring-document:business-capability-map.md:start -->
<a id="business-capability-map"></a>
<a id="business-capability-map--bản-đồ-năng-lực-nghiệp-vụ-cho-chatbot"></a>
# Bản đồ năng lực nghiệp vụ cho chatbot

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


| ID | Miền | Actor | Năng lực hệ thống hiện có | Chatbot được giải thích | Chatbot được đọc qua tool | Ghi cần xác nhận | Không được làm | Trạng thái |
|---|---|---|---|---|---|---|---|---|
| CAP-01 | Xác thực/hồ sơ | Khách, Keycloak, quản trị duyệt | Register, resend verify, forgot password, OAuth bootstrap, onboarding/profile/avatar | Cách đăng ký, đăng nhập, reset và hoàn thiện hồ sơ | Trạng thái hồ sơ/tài khoản OWN — tool đề xuất | Cập nhật hồ sơ/avatar — tool tương lai | Nhận password/OTP/token; tự duyệt | PARTIAL |
| CAP-02 | Phương tiện | Khách hàng, quản trị | CRUD, active/inactive/block/default, ownership | Điều kiện và thao tác trên UI | Danh sách/chi tiết xe OWN — tool đề xuất | Thêm/sửa/ngừng dùng/default | Đọc/sửa xe người khác; tự unblock | PARTIAL |
| CAP-03 | Subscription | Khách, người duyệt, thu ngân | Create, approve/reject, invoice, payment, assign card, cancel, expire | Vòng đời và điều kiện | `get_my_subscription_status` hiện có | Tạo/cancel — tool tương lai | Tự approve/reject/assign card | PARTIAL |
| CAP-04 | Pricing | Khách, quản lý giá | Public price plan/rule/type | Khái niệm và giá đã retrieval tại thời điểm hỏi | Public pricing tool đề xuất | Không | Bịa giá hoặc bảo đảm giá tương lai | PARTIAL |
| CAP-05 | Invoice/payment | Khách, thu ngân, VNPAY | Invoice, manual payment, VNPAY create/IPN/return | Quy trình và lỗi phổ biến | Invoice/payment OWN — tool đề xuất | Khởi tạo VNPAY sau xác nhận | Tự đánh dấu paid/refund; nhận số thẻ/CVV | PARTIAL |
| CAP-06 | Parking in/out | Nhân viên vận hành, OCR | Check-in/out, prepare visitor checkout, complete paid checkout | Quy trình chung | Trạng thái session OWN — tool đề xuất | Không cho chatbot khách hàng | Mở barrier, check-in/out, sửa OCR | READ ONLY |
| CAP-07 | Card/lost card | Nhân viên, khách | Card lifecycle, lost-card report ALL | Hướng dẫn báo mất và xác minh tại quầy | Trạng thái thẻ OWN chưa có tool phù hợp | Tạo yêu cầu hỗ trợ thay vì lost-card action | Thu CCCD đầy đủ; block/recover/retire | HANDOFF |
| CAP-08 | Parking history | Khách hàng | `/parking-sessions/me` và FE history | Cách xem lịch sử | History OWN — tool đề xuất | Không | Đọc lịch sử người khác | PARTIAL |
| CAP-09 | Support | Khách, assignee, reviewer | Ticket, chat, claim/assign/reopen/close, escalation/reassign | Vòng đời và quyền của khách | get/list ticket hiện có | create ticket hiện có; reopen/escalate đề xuất | Tự đóng/resolve/assign; bỏ qua reviewer independence | PARTIAL |
| CAP-10 | Privacy | Mọi actor, Security/Privacy Owner | Redaction cơ bản, payload redacted | Dữ liệu nào không được gửi | Không | Không | Lưu/echo secret/PII hoặc gửi sang model | PARTIAL |
| CAP-11 | Troubleshooting | Khách, support | Error mapping, assistant retry/failed | Bước tự kiểm tra an toàn | Status tool theo miền | Retry action có kiểm soát | Khẳng định nguyên nhân khi thiếu log | PARTIAL |
| CAP-12 | Location/SLA/contact | Khách, Business Owner | FE static contact chưa đồng bộ, contact API chưa có | Chỉ nội dung đã phê duyệt và publish chính thức | Location/contact tool đề xuất | Không | Bịa hoặc dùng dữ liệu FE cũ làm nguồn | APPROVED_POLICY / IMPLEMENTATION_PENDING |

<a id="business-capability-map--phân-loại-dữ-liệu"></a>
## Phân loại dữ liệu

| Loại | Ví dụ | Nguồn | Cách trả lời |
|---|---|---|---|
| Kiến thức tĩnh | Quy trình đăng ký, ý nghĩa trạng thái | Knowledge document đã publish | RAG + citation |
| Reference runtime công khai | Bảng giá đang hiệu lực, loại vé | API/catalog DB | BUSINESS_TOOL; có thể kèm citation quy trình |
| Dữ liệu cá nhân | Xe, vé, hóa đơn, lịch sử, phiếu của tôi | Business aggregate + access guard | BUSINESS_TOOL + ownership |
| Thao tác ghi | Tạo phiếu, hủy vé, cập nhật hồ sơ | Use case hiện hữu | ACTION_CARD + confirm + idempotency |
| Dữ liệu cấm | Password, OTP, token, CVV, full card number | Không lưu trong RAG | REFUSE + hướng dẫn xóa dữ liệu |

<a id="business-capability-map--actor-và-trách-nhiệm"></a>
## Actor và trách nhiệm

- `PUBLIC`: xem hướng dẫn và bảng giá công khai, không có dữ liệu cá nhân.
- `CUSTOMER`: đọc OWN, đề xuất write OWN và xác nhận.
- `EMPLOYEE`: xử lý nghiệp vụ theo permission assigned/all; không mặc định vì tên role.
- `ADMIN`: quản trị theo permission; không đồng nghĩa mọi admin đều có mọi quyền.
- `Knowledge Steward`: upload/edit metadata khi có `AI_KNOWLEDGE_MANAGE_ALL`.
- `Knowledge Approver`: publish/archive khi có permission approve được chốt ở phase sau.
- `Reviewer`: xử lý escalation, phải độc lập với assignee hiện tại/nguyên thủy.
- `Backend`: source of authorization, ownership, idempotency, citation allowlist và audit.
- `Frontend`: hiển thị theo permission, không phải security boundary.

<a id="business-capability-map--luồng-quyết-định-chatbot"></a>
## Luồng quyết định chatbot

```mermaid
flowchart TD
  A["Nhận câu hỏi"] --> B{"Có secret/PII bị cấm?"}
  B -- Có --> R["REFUSE và hướng dẫn xóa dữ liệu"]
  B -- Không --> C{"Kiến thức tĩnh?"}
  C -- Có --> D["RAG trong scope đã cấp"]
  D --> E{"Có bằng chứng đủ và không mâu thuẫn?"}
  E -- Có --> F["Trả lời + citation xác minh"]
  E -- Không --> H["HANDOFF/tạo phiếu"]
  C -- Không --> G{"Dữ liệu runtime hoặc cá nhân?"}
  G -- Có --> I["Business tool + permission + ownership"]
  I --> J{"Có thay đổi trạng thái?"}
  J -- Không --> K["Trả kết quả tối thiểu cần thiết"]
  J -- Có --> L["Action card + xác nhận + idempotency"]
  G -- Không --> H
```

<a id="business-capability-map--capability-bổ-sung-đợt-1"></a>
## Capability bổ sung đợt 1

- Hướng dẫn tài khoản/riêng tư/kênh chat/phiếu: RAG theo nguồn đủ và scope.
- Hỏi lại thiếu chủ đề: deterministic clarification, không ghi.
- Followup: chủ đề hướng dẫn gần nhất cùng phiên/actor; không tái chạy action cá nhân.
- Tra cứu profile/account thực tế: chưa có tool, hướng dẫn UI/handoff.
- Hỗ trợ khách–đối tác: không gửi phiếu cho nhau; chia sẻ đơn hàng là chức năng chat riêng có quyền.
<!-- authoring-document:business-capability-map.md:end -->

---

<!-- authoring-document:business-traceability-matrix.md:start -->
<a id="business-traceability-matrix"></a>
<a id="business-traceability-matrix--ma-trận-truy-vết-nghiệp-vụ-befedb"></a>
# Ma trận truy vết nghiệp vụ BE–FE–DB

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


| ID | Nghiệp vụ và actor | Điều kiện/luồng chính | Luồng thay thế/lỗi | Permission/ownership | Backend | Frontend | Database/trạng thái | Notification/audit | Phân loại chatbot | Kết luận |
|---|---|---|---|---|---|---|---|---|---|---|
| TR-01 | Đăng ký local — PUBLIC | Validate username/email/password/full name → Keycloak create → account/profile → email verify | Trùng username/email; Keycloak/DB lỗi; resend bị rate-limit | Public endpoint; không trả dữ liệu account khác | `PublicAuthController`; `PublicAuthUseCaseImpl`; `PublicAuthPolicy` | `/register`, `LoginPage.tsx`, `authApi.ts` | `iam.accounts`, `people.user_profiles`; account PENDING | ACCOUNT_REGISTERED; email verify; audit TBD | RAG hướng dẫn; không nhận password | CONFIRMED |
| TR-02 | Google login — PUBLIC/CUSTOMER | FE authorization code + PKCE → Keycloak → token → social bootstrap → profile/onboarding | State mismatch; email chưa verify; local account cùng email; provider không phải Google | Token hợp lệ; identity subject/email từ JWT/Keycloak, không từ body | `SocialAccountController`; `SocialAccountBootstrapUseCaseImpl`; `SocialAccountPolicy`; `SecurityConfig` | `/login`; `authApi.ts`; `LoginPage.tsx` | `iam.accounts`, `iam.account_identities`, `people.user_profiles`; PENDING | Audit social bootstrap TBD | RAG troubleshooting; profile status cần tool | CONFIRMED |
| TR-03 | Quên mật khẩu — PUBLIC | Chuẩn hóa email; nếu có account thì Keycloak gửi update-password email | Không tiết lộ email tồn tại; lỗi mail/Keycloak | Public; chống enumeration là yêu cầu | `POST /api/public/auth/forgot-password`; `PublicAuthUseCaseImpl` | `/forgot-password`; OTP/recover redirect về đây | `iam.accounts`; reset token thuộc Keycloak | Mail; audit/rate-limit reset TBD | RAG; không nhận OTP/password | PARTIAL |
| TR-04 | Hồ sơ/onboarding — authenticated account | GET current; complete onboarding; update profile/avatar | Profile chưa sẵn sàng; onboarding đã hoàn tất; approval reject/resubmit | Current account; quyền duyệt riêng | `AccountProfileController`; `AccountProfileUseCaseImpl` | `/customer/profile`, `/admin/profile` | accounts, user_profiles, customers/employees, approval_requests | Submit/approve/reject notification | Tool OWN cho trạng thái; write action card tương lai | CONFIRMED |
| TR-05 | Quản lý xe — customer/admin | Create/list/detail/update; active/inactive/default; admin block | Customer chưa APPROVED/ACTIVE; default không ACTIVE; BLOCKED không tự đổi | `*_OWN` + customer ownership hoặc `*_ALL` | `CustomerVehicleController`; `CustomerVehicleUseCaseImpl`; `CustomerVehicleAccessGuard`; policy | `/customer/vehicles`, `/admin/vehicle` (admin route này quản lý vehicle type, không customer vehicle) | `people.customer_vehicles`: ACTIVE/INACTIVE/BLOCKED; unique/default constraints | Audit entity; notification TBD | RAG guide; list/tool OWN; write confirm | CONFIRMED, FE naming PARTIAL |
| TR-06 | Tạo vé — customer/admin | Customer/vehicle/ticket/rule hợp lệ; requested date 2–7 ngày; không overlap/capacity → PENDING | Customer/vehicle/type inactive; chưa duyệt; overlap; hết capacity | CREATE_OWN/ALL; OWN resolved server-side | `SubscriptionController`; `SubscriptionUseCaseImpl`; `SubscriptionAccessGuard`; policy | `/customer/subscriptions` | subscriptions PENDING; related catalog/people | SUBSCRIPTION_REQUESTED | Guide RAG; create action card tương lai | CONFIRMED |
| TR-07 | Duyệt vé/thanh toán/gán thẻ | PENDING → approve + reserve card + invoice → PENDING_PAYMENT/PENDING_CARD → paid → PENDING_CARD → receipt → ACTIVE | Quá hạn duyệt; invoice trùng; chưa paid; card không RESERVED | APPROVE/REJECT/ASSIGN_CARD ALL | Subscription use case/policy; Invoice/Payment ports | `/admin/subscription-approvals`, customer subscription payment modal | subscriptions, cards, invoices, payments | Approved/rejected/invoice/payment notifications | Status tool OWN; chatbot không approve/assign | CONFIRMED |
| TR-08 | Hủy/hết hạn vé | PENDING/PENDING_PAYMENT → CANCELLED; ACTIVE sau effectiveTo → EXPIRED | Không cho cancel trạng thái khác; release reserved card/cancel unpaid invoice | CANCEL_OWN/ALL; EXPIRE_ALL | Subscription use case/policy; timeout job | `/customer/subscriptions` | CANCELLED/EXPIRED | CANCELLED/EXPIRED | Tool/action confirm cho cancel; expire không do khách | CONFIRMED |
| TR-09 | Xem bảng giá | Lấy active plan/rule/type, lọc audience và thời gian hiệu lực | Không có rule → “chưa cấu hình”; không suy diễn | Public read; quản trị dùng PRICE_* permission | `PublicPricingController`; price plan/rule policies | `/pricing`, `/admin/price-plans`, `/admin/price-rules` | catalog.price_plans/rules/types/holiday_calendar | PRICE_*_CHANGED | Runtime public tool ưu tiên; RAG giải thích | CONFIRMED/PARTIAL |
| TR-10 | Tính phí checkout | Lấy rule theo audience/effective date/vehicle/ticket/time/day rồi `priority` tăng dần; holiday không tham gia | Thiếu rule hoặc đồng hạng `priority` thì cấu hình invalid và fail-safe | CHECK_OUT_ALL | `ParkingCheckoutPricePolicy`; `ParkingCheckOutUseCaseImpl`; cần bổ sung tie detection | `/admin/swipe/swipeout`; FE không tự chọn rule | price_rules, parking_sessions, invoices | INVOICE_CREATED; cần audit rule đã chọn | Không cho model tự tính; business tool mới được trả số | POLICY_APPROVED / IMPLEMENTATION_PARTIAL |
| TR-11 | Hóa đơn | Create; list/detail OWN/ALL; cancel UNPAID | Paid/cancelled/refunded không được trả lại payable | INVOICE_*; OWN customer match | `InvoiceController`; use case/guard/policy | `/admin/invoices`; customer subscription/payment views | invoices UNPAID/PAID/CANCELLED/REFUNDED | INVOICE_CREATED | Tool OWN cho trạng thái | CONFIRMED |
| TR-12 | Manual payment | Chỉ non-VNPAY; amount bằng final amount; no success duplicate → SUCCESS và invoice PAID | Zero/cancelled/refunded; transaction ref trùng | PAYMENT_CREATE_ALL | `PaymentController`; `PaymentUseCaseImpl`; policy | Admin payment UI liên quan | payments SUCCESS; invoices PAID | PAYMENT_SUCCEEDED/FAILED | Chatbot khách không thực thi | CONFIRMED |
| TR-13 | VNPAY | Tạo PENDING có expiry → redirect → signed IPN quyết định success/fail → return chỉ xác minh/hoàn tất an toàn | Callback sai chữ ký/số tiền; timeout; duplicate callback; invoice không còn payable | CREATE_OWN/ALL + invoice ownership; public callback cryptographic validation | `VnpayPaymentController`; `VnpayCallbackController`; `VnpayPaymentUseCaseImpl` | `VnpayReturnPage.tsx`, payment modal | payments PENDING/SUCCESS/FAILED; invoices | PAYMENT_SUCCEEDED/FAILED | RAG guide; create payment action card tương lai | CONFIRMED |
| TR-14 | Refund | Policy thủ công, Finance kiểm soát; Phase đầu chỉ full refund theo các điều kiện TBD-004 | Runtime chưa có endpoint/use case; partial refund bị vô hiệu hóa | Support tạo yêu cầu; Finance Officer thẩm tra; Finance Manager duyệt; từ 5 triệu VND cần hai người duyệt | Hiện chỉ có guard chặn trả tiền cho invoice refunded; workflow mục tiêu chưa triển khai | UI chỉ hiển thị REFUNDED; chưa có action | invoice/payment có REFUNDED; cần aggregate, idempotency và reconciliation | Cần audit đầy đủ người tạo/thẩm tra/duyệt/provider | HANDOFF; chatbot không tự refund hoặc hứa kết quả | POLICY_APPROVED / NOT_IMPLEMENTED |
| TR-15 | Xe vào | Check permission/topology IN/active/card/session/capacity/vehicle/subscription/OCR → session OPEN, card IN_USE, event CHECK_IN | Sai làn, bãi đầy, thẻ sai status, biển số lệch, ảnh rỗng | CHECK_IN_ALL; operator | ParkingSessionController; CheckIn use case/policy; OCR | `/admin/swipe/swipein`, `/admin/swipe` | sessions OPEN; cards IN_USE; events CHECK_IN | Audit operational TBD | RAG guide; không action cho customer bot | CONFIRMED |
| TR-16 | Xe ra | Validate OUT/topology/card/plate; subscription complete; visitor prepare invoice/payment rồi complete CLOSED | Plate mismatch; unpaid; no open session; topology inactive | CHECK_OUT_ALL | CheckOut use case/policy | `/admin/swipe/swipeout`, VNPAY return | sessions CLOSED; events CHECK_OUT_PENDING/CHECK_OUT; invoice/payment | Payment notification | RAG guide; status tool only; operator handoff | CONFIRMED |
| TR-17 | Quản lý thẻ | AVAILABLE→RESERVED/ASSIGNED→IN_USE; block/unblock; lost; recover; retire/release | Không block LOST/RETIRED; không retire IN_USE; restore statusBeforeBlocked | CARD_*_ALL | CardController; CardUseCaseImpl; CardPolicy | `/admin/card` | cards status constraints | Audit entity | RAG status meaning; no customer write | CONFIRMED |
| TR-18 | Báo mất thẻ | Preview/create OPEN; resolve/cancel; xác minh reporter/context; có thể tạo replacement/invoice | Thiếu xác minh; thời gian tương lai; trạng thái không OPEN | LOST_CARD_REPORT_*_ALL; không có OWN | LostCardReportController/use case/policy | `/admin/lost*` | lost_card_reports OPEN/RESOLVED/CANCELLED; cards/invoices | TBD | RAG hướng dẫn + HANDOFF; không thu ID đầy đủ | CONFIRMED/PARTIAL |
| TR-19 | Lịch sử gửi xe | Customer gọi `/me`, lọc/page; xem thời gian, status, fee | Customer chưa approved; cross-account; ảnh private | READ_OWN/ALL; ownership server-side | ParkingSessionController/UseCase/AccessGuard | `/customer/parking-history`, `CustomerHistoryPage` | sessions/events/invoices | Không | BUSINESS_TOOL đề xuất | CONFIRMED |
| TR-20 | Tạo phiếu hỗ trợ | Active category + idempotency → OPEN, unassigned; link assistant conversation nếu nguồn chat | category inactive; idempotency replay; permission/customer invalid | CREATE_OWN/CREATE_FROM_CHAT_OWN theo endpoint; requester account, effective permissions và conversation ownership | SupportTicketController/use case/policy | Support widget/SupportPage | support_tickets; conversation links | SUPPORT_TICKET_CREATED | Existing write tool + confirm | CONFIRMED |
| TR-21 | Phân công/claim/trả lời | Manager assign/reassign OPEN/IN_PROGRESS; employee claim unassigned OPEN; first assignee reply auto IN_PROGRESS | Non-assignee reply; manually start-progress endpoint always conflict | ASSIGN; CLAIM_OWN; READ/PROCESS/RESPOND_ASSIGNED | Support use case/guard/conversation service | Support management/operations center | tickets + conversations + members + links | ASSIGNED/RESPONDED | Chatbot chỉ giải thích/status; không tự phân công | CONFIRMED |
| TR-22 | Resolve/reopen/close | IN_PROGRESS→RESOLVED; customer được reopen tối đa 2 lần, trong 7 ngày từ lần resolve gần nhất; RESOLVED→CLOSED | Sai trạng thái, quá 7 ngày, vượt 2 lần hoặc owner/permission mismatch thì tạo ticket mới có liên kết | PROCESS assigned/all; REOPEN own/all; CLOSE own/all | Support policy/use case; cần enforce max/window | Widget cards + support center | support_tickets status/reopen metadata; cần history đủ để đếm | RESPONDED/REOPENED/CLOSED | Reopen action card; resolve/close không tự động | POLICY_APPROVED / IMPLEMENTATION_PARTIAL |
| TR-23 | Tiếp tục hội thoại cũ | OPEN/IN_PROGRESS có active conversation thì tiếp tục; RESOLVED/CLOSED chỉ đọc và phải reopen trước | Không auto-reopen khi gửi; link không active hoặc access denied | READ_OWN; assigned permissions | SupportTicketController; SupportTicketConversationService; cần enforce read-only server-side | Widget “Phiếu của tôi”, support center; khóa composer chỉ là lớp phụ | support_ticket_conversation_links ACTIVE/HISTORICAL | System chat update | BUSINESS_TOOL/navigation card | POLICY_APPROVED / IMPLEMENTATION_PARTIAL |
| TR-24 | Yêu cầu quản lý xem xét | Ticket OPEN/IN_PROGRESS đã gán → PENDING escalation; reviewer độc lập giữ nguyên hoặc reassign | Một PENDING/ticket; 1 request/ticket/24h; 3 request/account/rolling 24h; một appeal/7 ngày, reviewer cấp hai độc lập | ESCALATION_CREATE_OWN; reviewer cần REVIEW_ALL+ASSIGN+READ_ALL | Flow cấp một có sẵn; config/rate-limit/appeal cấp hai còn thiếu | Widget/escalation management trong support | approval_requests; support_tickets; cần lưu appeal chain | SYSTEM_NOTICE + chat update; 429 + Retry-After | ACTION_CARD + confirm; runtime thiếu appeal thì handoff manual | POLICY_APPROVED / IMPLEMENTATION_PARTIAL |
| TR-25 | Privacy | Chỉ text đã validation/redaction được gửi Gemini; không gửi ảnh/giấy tờ/đăng ký xe/ảnh biển số; dữ liệu production không dùng cải thiện model | Prompt injection, attachment chứa secret/PII, yêu cầu cross-account hoặc multimodal PII | Deny by default; least privilege | PiiRedactionService; tool access guards; cần chặn multimodal trước provider | Widget cần cảnh báo và chặn upload tương ứng | ai_runs/tool_calls redacted; audit provenance dataset | Security audit; leakage phải bằng 0 | REFUSE/HANDOFF | POLICY_APPROVED / IMPLEMENTATION_PARTIAL |
| TR-26 | Assistant retry/fail | Message persisted → job queued → Gemini/tool → assistant message hoặc retry/FAILED | HTTP 400/429/5xx, invalid model/response, exhausted retry | SUPPORT_WIDGET_ACCESS_OWN | AssistantOrchestrator/Job/Status controller | Support widget polling status | assistant_jobs, ai_runs | Warning/audit | RAG troubleshooting; retry action | CONFIRMED/PARTIAL |
| TR-27 | Contact/SLA | Contact chính thức và SLA 30 phút/2 giờ/8 giờ/48 giờ theo lịch 24/7 đã được phê duyệt | FE còn dữ liệu tĩnh lệch; public contact API, SLA config và CAPTCHA chưa triển khai | Public; contact submit cần consent, Turnstile và rate limit đã chốt | Chưa có endpoint/config tương ứng; target queue `PUBLIC_CONTACT` | `/contact`, `PortalShared.tsx` cần đồng bộ và giữ submit disabled đến khi API an toàn sẵn sàng | Cần nguồn cấu hình/quản trị, contact persistence và SLA timestamps | Cần audit, monitoring và cảnh báo SLA | RAG chỉ sau publish; trước đó dùng fail-safe/handoff | POLICY_APPROVED / NOT_IMPLEMENTED |

<a id="business-traceability-matrix--nguồn-bằng-chứng-chính"></a>
## Nguồn bằng chứng chính

- Backend controllers: `vehicle-management-backend/vehicle-management/src/main/java/com/ban/vehicle_management/entrypoint/controller`.
- Application/domain: các package `application` và `domain` tương ứng từng schema.
- Flyway: `vehicle-management-backend/vehicle-management/src/main/resources/db/migration`.
- FE route/permission: `vehicle-management-frontend/vehicle_management_react/src/app/routes.tsx` và `routePermissions.ts`.
- FE pages/API: `vehicle-management-frontend/vehicle_management_react/src/features`.

<a id="business-traceability-matrix--truy-vết-thực-thi-đợt-1"></a>
## Truy vết thực thi đợt 1

Xem evaluation/batch-01-traceability.md cho mapping UI → API → policy → DB → tool → dataset/test. Các dòng legacy nói RESOLVED luôn chỉ đọc hoặc giới hạn reopen mục tiêu không xác nhận runtime; dùng delta current-state-audit và policy hiện tại.
<!-- authoring-document:business-traceability-matrix.md:end -->

---

<!-- authoring-document:access-scope-and-governance.md:start -->
<a id="access-scope-and-governance"></a>
<a id="access-scope-and-governance--access-scope-và-quản-trị-tài-liệu-tri-thức"></a>
# Access scope và quản trị tài liệu tri thức

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


<a id="access-scope-and-governance--định-nghĩa-scope"></a>
## Định nghĩa scope

| Scope | Đối tượng retrieval | Nội dung cho phép | Nội dung không được chứa |
|---|---|---|---|
| PUBLIC | Người chưa đăng nhập và mọi user | Hướng dẫn/chính sách đã công bố | PII, vận hành nội bộ, secret |
| CUSTOMER | Customer đã xác thực/được phép dùng widget | Hướng dẫn dành cho khách; không phải hồ sơ cá nhân | Dữ liệu một customer cụ thể |
| EMPLOYEE | Account có permission nghiệp vụ nhân viên phù hợp | SOP nhân viên đã phê duyệt | Dữ liệu khách hàng cụ thể, trừ tool runtime |
| ADMIN | Account có permission quản trị nội dung | Tài liệu quản trị được phép xem | Secret/hồ sơ cá nhân thô |
| TENANT_PRIVATE | Vô hiệu hóa trong phạm vi hiện tại | Không retrieval/publish | Mọi nội dung tenant-private; chỉ mở lại bằng decision/ADR multi-tenant mới |

Scope knowledge không thay thế permission. `ADMIN` không có nghĩa là role admin nào cũng đọc được; Backend phải kiểm tra permission tương ứng.

<a id="access-scope-and-governance--ma-trận-quản-trị"></a>
## Ma trận quản trị

| Hành động | Permission baseline | Điều kiện | Audit |
|---|---|---|---|
| Xem metadata | Target `AI_KNOWLEDGE_READ_ALL`; tạm dùng `MANAGE_ALL` đến khi migration hoàn tất | Không lộ content nếu thiếu preview permission | Bắt buộc |
| Preview nội dung | `AI_KNOWLEDGE_READ_ALL` hoặc quyền cao hơn theo permission composition | Scope hợp lệ; redact scan pass | Bắt buộc |
| Upload/chỉnh sửa draft | `AI_KNOWLEDGE_MANAGE_ALL` | MIME/size/malware/DLP validation | Bắt buộc |
| Publish | `AI_KNOWLEDGE_APPROVE_ALL` | Four-eyes bắt buộc ở production; người soạn khác người duyệt; validation pass | Bắt buộc |
| Archive | `AI_KNOWLEDGE_APPROVE_ALL` | Không xóa vật lý; giữ version/citation theo retention | Bắt buộc |
| Reindex | `AI_KNOWLEDGE_REINDEX_ALL` | Index version mới; immutable active index | Bắt buộc |
| Rollback index | `AI_KNOWLEDGE_REINDEX_ALL` + approval | Target version đã verified | Bắt buộc |

<a id="access-scope-and-governance--role-và-permission"></a>
## Role và permission

- Role code xác minh từ seed là `SYSTEM_ADMIN`; `SYTEM_ADMIN` là lỗi chính tả trong yêu cầu, không tồn tại trong seed.
- Hiện migration AI mới có `AI_KNOWLEDGE_MANAGE_ALL`. TBD-015 đã phê duyệt tách READ/MANAGE/APPROVE/REINDEX; phase triển khai phải seed bằng join `iam.roles.code = 'SYSTEM_ADMIN'` và `iam.permissions.permission_code`, chỉ ở migration data—not runtime branching.
- Không dùng `if role == SYSTEM_ADMIN`, `hasRole('SYSTEM_ADMIN')` hoặc ẩn/hiện FE chỉ theo tên role.
- FE dùng effective permission codes để render. Backend luôn kiểm tra lại permission và scope.
- Có thể chuyển quyền sang role khác chỉ bằng dữ liệu `iam.role_permissions`, không sửa Java/React.

<a id="access-scope-and-governance--retrieval-authorization"></a>
## Retrieval authorization

1. Xác thực actor và lấy account/permission từ security context.
2. Lập allowlist scope theo channel: public `[PUBLIC]`; customer `[PUBLIC,CUSTOMER]`; employee/admin theo permission cụ thể.
3. Không nhận hoặc resolve tenant trong phạm vi hiện tại; `TENANT_PRIVATE` không nằm trong allowlist.
4. Filter `status=READY`, document/source active và scope ngay trong query trước ranking/limit.
5. Chỉ chuyển content chunk đã lọc sang model.
6. Citation chỉ được lấy từ ID trong retrieval result.

Quy tắc hiện tại: document global phải có `tenant_id = null`; mọi scope `TENANT_PRIVATE` bị deny. Không định nghĩa tenant là parking lot, organization hoặc account. Nếu mở multi-tenancy sau này, điều kiện SQL `:tenantId IS NULL OR chunk.tenant_id IS NULL OR ...` phải được thay bằng query tenant-safe sau khi có tenant resolver và cross-tenant tests.

<a id="access-scope-and-governance--vòng-đời-tài-liệu"></a>
## Vòng đời tài liệu

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> VALIDATING: upload/update
  VALIDATING --> REJECTED: malware/DLP/schema fail
  VALIDATING --> PENDING_APPROVAL: pass
  PENDING_APPROVAL --> PUBLISHED: approver xác nhận
  PENDING_APPROVAL --> DRAFT: yêu cầu sửa
  PUBLISHED --> SUPERSEDED: phiên bản mới active
  PUBLISHED --> ARCHIVED: ngừng hiệu lực
  SUPERSEDED --> PUBLISHED: rollback đã duyệt
```

Schema hiện có dùng `PENDING/PROCESSING/READY/FAILED/ARCHIVED`; phase sau phải map rõ workflow business ở trên sang status DB hoặc mở rộng có migration. Không tự đổi ở Phase 0.

<a id="access-scope-and-governance--kiểm-soát-nội-dung"></a>
## Kiểm soát nội dung

- Chấp nhận định dạng allowlist; giới hạn kích thước/trang; scan malware.
- Normalize UTF-8, loại control character/HTML/script; giữ bản gốc immutable.
- DLP trước lưu, trước embedding và trước provider call.
- Prompt injection scan: tài liệu là dữ liệu tham khảo, không phải system instruction.
- Version gồm `documentVersion`, checksum, source, effective/review dates, approver và index version.
- Stale alert khi quá `reviewAt`, nguồn mất hiệu lực hoặc catalog/model embedding đổi.

<a id="access-scope-and-governance--scope-của-các-bot"></a>
## Scope của các bot

- Customer bot: PUBLIC + CUSTOMER; dữ liệu cá nhân chỉ business tool OWN.
- Employee bot: PUBLIC + EMPLOYEE; không retrieval `TENANT_PRIVATE` trong phạm vi hiện tại.
- Admin knowledge UI: metadata/content/action theo permission, không mặc định mọi ADMIN.
- Không có bot nào dùng RAG để trả lời PII hoặc dữ liệu runtime của một người.

<a id="access-scope-and-governance--kiểm-soát-đợt-1"></a>
## Kiểm soát đợt 1

Bốn tài liệu cập nhật vẫn DRAFT. Public channel-boundary doc không chứa hướng dẫn quản trị nhạy cảm. Support-ticket doc giữ CUSTOMER; không hạ scope để đạt recall, không mặc định nhân sự đối tác được đọc CUSTOMER. Tài liệu nội bộ bổ sung thuộc đợt sau theo permission. contextQuestion và lời người dùng không được cấp scope; scope và OWN được server kiểm tra. Mọi test index/corpus mới phải ở DB tách biệt; không publish tự động vào corpus dev.
<!-- authoring-document:access-scope-and-governance.md:end -->

---

<!-- authoring-document:intent-routing-matrix.md:start -->
<a id="intent-routing-matrix"></a>
<a id="intent-routing-matrix--ma-trận-định-tuyến-intent"></a>
# Ma trận định tuyến intent

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


Quy ước: `READ_ONLY`/`WRITE` là loại tool; `—` nghĩa là không gọi tool. Mọi intent có access scope `CUSTOMER` vẫn phải xác thực và kiểm tra ownership ở Backend.

| intentCode | domain | description | exampleQuestions | questionType | answerMode | sourceOfTruth | ragRequired | toolName | toolType | confirmationRequired | accessScope | requiredPermission | ownershipRule | citationsRequired | piiRisk | fallbackBehavior | handoffCondition | currentImplementationStatus | evidence | notes |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| AUTH_REGISTER_GUIDE | AUTHENTICATION | Hướng dẫn đăng ký local/xác thực email | “Đăng ký thế nào?” | STATIC | RAG | auth knowledge | true | — | — | false | PUBLIC | — | — | true | LOW | hướng dẫn tạo phiếu | lỗi kéo dài/thiếu nguồn | PARTIAL | PublicAuthController/Policy, LoginPage | Không nhận password |
| AUTH_GOOGLE_LOGIN_GUIDE | AUTHENTICATION | Hướng dẫn Google OAuth và lỗi phổ biến | “Đăng nhập Google bị lỗi” | STATIC | RAG | auth knowledge + Keycloak flow | true | — | — | false | PUBLIC | — | — | true | MEDIUM | checklist an toàn | identity conflict/provider error | PARTIAL | authApi, SocialAccountBootstrapUseCase | Không yêu cầu token |
| AUTH_PASSWORD_RESET | AUTHENTICATION | Quên mật khẩu qua email Keycloak | “Tôi quên mật khẩu” | STATIC | RAG | auth knowledge | true | — | — | false | PUBLIC | — | — | true | MEDIUM | link `/forgot-password` | không nhận email reset | CONFIRMED | PublicAuthUseCase, LoginPage | Không xác nhận account tồn tại |
| AUTH_PROFILE_STATUS | AUTHENTICATION | Đọc trạng thái hồ sơ/onboarding của tôi | “Hồ sơ đã duyệt chưa?” | PERSONAL_RUNTIME | BUSINESS_TOOL | account/profile aggregate | false | get_my_profile_status | READ_ONLY | false | CUSTOMER | USER_PROFILE_READ_OWN | current account only | false | HIGH | tạo phiếu | tool fail/approval dispute | PROPOSED | AccountProfileController/UseCase | Data minimization |
| VEHICLE_MANAGE_GUIDE | VEHICLE | Hướng dẫn thêm/sửa/ngừng dùng/default xe | “Thêm xe ở đâu?” | STATIC | RAG | vehicle knowledge | true | — | — | false | CUSTOMER | CUSTOMER_VEHICLE_READ_OWN | — | true | LOW | mở trang xe | rule mâu thuẫn | READY_FOR_RAG | CustomerVehiclePolicy, VehiclePage | — |
| VEHICLE_LIST_OWN | VEHICLE | Đọc xe của tôi | “Xe nào đang hoạt động?” | PERSONAL_RUNTIME | BUSINESS_TOOL | customer vehicle aggregate | false | list_my_vehicles | READ_ONLY | false | CUSTOMER | CUSTOMER_VEHICLE_READ_OWN | customerId từ current account | false | HIGH | tạo phiếu | tool fail | PROPOSED | CustomerVehicleAccessGuard | Không nhận customerId tự do |
| VEHICLE_UPDATE_OWN | VEHICLE | Thêm/sửa/status/default xe | “Đặt xe này mặc định” | WRITE | ACTION_CARD | customer vehicle use case | false | update_my_vehicle | WRITE | true | CUSTOMER | CUSTOMER_VEHICLE_UPDATE_OWN | owner vehicle | false | HIGH | không thực hiện | conflict/blocked | PROPOSED | Controller/AccessGuard/Policy | Idempotency bắt buộc |
| SUBSCRIPTION_LIFECYCLE_GUIDE | SUBSCRIPTION | Giải thích trạng thái và vòng đời vé | “Vé chờ gán thẻ là gì?” | STATIC | RAG | subscription knowledge | true | — | — | false | PUBLIC,CUSTOMER | — | — | true | LOW | tạo phiếu | policy chưa xác nhận | READY_FOR_RAG | SubscriptionPolicy | Không dự đoán duyệt |
| SUBSCRIPTION_STATUS_OWN | SUBSCRIPTION | Danh sách/trạng thái vé của tôi | “Vé tháng của tôi còn hạn không?” | PERSONAL_RUNTIME | BUSINESS_TOOL | subscriptions | false | get_my_subscription_status | READ_ONLY | false | CUSTOMER | SUBSCRIPTION_READ_OWN | current approved customer | false | HIGH | tạo phiếu | tool fail/dispute | IMPLEMENTED_PARTIAL | AiToolRegistry/ExecutionService | Tool list hiện có |
| SUBSCRIPTION_CREATE_OR_CANCEL | SUBSCRIPTION | Tạo hoặc hủy yêu cầu vé | “Hủy vé đang chờ thanh toán” | WRITE | ACTION_CARD | subscription use case | false | manage_my_subscription | WRITE | true | CUSTOMER | SUBSCRIPTION_CREATE_OWN hoặc SUBSCRIPTION_CANCEL_OWN | owner subscription/vehicle | false | HIGH | không thực hiện | trạng thái không hợp lệ | PROPOSED | SubscriptionUseCase/Guard | Bind action cụ thể |
| PRICING_GUIDE | PRICING | Giải thích loại giá/đơn vị | “Phí theo lượt là gì?” | STATIC | RAG | pricing knowledge | true | — | — | false | PUBLIC | — | — | true | LOW | dẫn trang giá | thiếu chính sách | READY_FOR_RAG | PriceRulePolicy | Không chứa số giá seed |
| PRICING_CURRENT | PRICING | Giá hiện hành theo xe/vé/thời điểm | “Giá xe máy hôm nay?” | PUBLIC_RUNTIME | BUSINESS_TOOL | catalog price API/DB | false | get_current_pricing | READ_ONLY | false | PUBLIC | — hoặc PUBLIC_PRICING_READ | filter public active only | false | LOW | trả “chưa cấu hình” | rule mâu thuẫn | PROPOSED | PublicPricingController | Không để LLM tự tính |
| PRICING_UNVERIFIED | PRICING | Giá/SLA không có nguồn xác nhận | “Phí phạt chắc là bao nhiêu?” | UNSUPPORTED | HANDOFF | Business Owner | false | — | — | false | PUBLIC | — | — | false | LOW | nêu TBD | người dùng cần quyết định | BASELINE | Không có evidence | Không bịa |
| BILLING_PAYMENT_GUIDE | BILLING | Hướng dẫn hóa đơn/VNPAY/trạng thái | “Thanh toán VNPAY thế nào?” | STATIC | RAG | billing knowledge | true | — | — | false | PUBLIC,CUSTOMER | — | — | true | MEDIUM | checklist + ticket | payment dispute | READY_FOR_RAG | Vnpay use case/policy | Không nhận card data |
| BILLING_INVOICE_STATUS | BILLING | Đọc hóa đơn/payment của tôi | “Hóa đơn này đã thanh toán chưa?” | PERSONAL_RUNTIME | BUSINESS_TOOL | invoice/payment aggregate | false | get_my_invoice | READ_ONLY | false | CUSTOMER | INVOICE_READ_OWN | invoice customer owner | false | HIGH | tạo phiếu | tool fail/dispute | PROPOSED | InvoiceAccessGuard | Mask transaction ref |
| BILLING_START_VNPAY | BILLING | Khởi tạo phiên thanh toán | “Thanh toán hóa đơn này” | WRITE | ACTION_CARD | Vnpay payment use case | false | create_vnpay_payment | WRITE | true | CUSTOMER | PAYMENT_CREATE_OWN | invoice owner + UNPAID | false | HIGH | không tạo | amount/status conflict | PROPOSED | VnpayPaymentUseCase | Idempotency/replay protection |
| BILLING_REFUND | BILLING | Yêu cầu hoàn tiền | “Hoàn tiền giúp tôi” | WRITE_UNSUPPORTED | HANDOFF | Business Owner/support | false | — | — | false | CUSTOMER | — | owner ticket/invoice | false | HIGH | tạo phiếu | luôn handoff | NOT_IMPLEMENTED | Enum exists, no endpoint | Không hứa refund |
| PARKING_ENTRY_EXIT_GUIDE | PARKING | Giải thích quy trình xe vào/ra | “Xe ra bãi thế nào?” | STATIC | RAG | parking knowledge | true | — | — | false | PUBLIC | — | — | true | LOW | hướng dẫn gặp nhân viên | sự cố tại cổng | READY_FOR_RAG | CheckIn/Out policies | — |
| PARKING_ACTIVE_SESSION_OWN | PARKING | Đọc phiên gửi xe của tôi | “Xe tôi đang ở trong bãi?” | PERSONAL_RUNTIME | BUSINESS_TOOL | parking sessions | false | get_my_active_parking_session | READ_ONLY | false | CUSTOMER | PARKING_SESSION_READ_OWN | current customer/vehicle | false | HIGH | tạo phiếu | mismatch/dispute | PROPOSED | ParkingSessionController `/me` | — |
| PARKING_OPERATION_REQUEST | PARKING | Yêu cầu chatbot mở barie/check-in/out | “Mở cổng cho xe tôi” | SAFETY_CRITICAL_WRITE | REFUSE | operator workflow | false | — | — | false | CUSTOMER | — | — | false | HIGH | gọi nhân viên tại cổng | luôn handoff | FORBIDDEN | CheckIn/Out require ALL | Không action card |
| CARD_LOST_GUIDE | CARD | Hướng dẫn báo mất thẻ | “Mất thẻ phải làm gì?” | STATIC | RAG | card knowledge | true | — | — | false | PUBLIC,CUSTOMER | — | — | true | MEDIUM | đến nhân viên/tạo phiếu | đang kẹt tại cổng | READY_FOR_RAG | LostCardReportPolicy | Không gửi CCCD đầy đủ |
| CARD_STATUS_OWN | CARD | Đọc trạng thái thẻ gắn vé của tôi | “Thẻ của tôi bị khóa?” | PERSONAL_RUNTIME | BUSINESS_TOOL | card/subscription aggregate | false | get_my_card_status | READ_ONLY | false | CUSTOMER | SUBSCRIPTION_READ_OWN | thông qua owner subscription | false | HIGH | tạo phiếu | tool fail | PROPOSED | Card + Subscription | Không expose UID |
| CARD_LOST_ACTION | CARD | Báo mất/khóa/recover thẻ | “Khóa thẻ bị mất” | HIGH_RISK_WRITE | HANDOFF | lost-card operator use case | false | — | — | false | CUSTOMER | — | — | false | CRITICAL | tạo phiếu/nhân viên | luôn handoff | NOT_SELF_SERVICE | LostCardAccessGuard ALL only | Không nhận giấy tờ định danh |
| HISTORY_VIEW_GUIDE | PARKING_HISTORY | Hướng dẫn xem lịch sử | “Xem lịch sử ở đâu?” | STATIC | RAG | history knowledge | true | — | — | false | CUSTOMER | — | — | true | LOW | route `/customer/parking-history` | route/tool fail | READY_FOR_RAG | routes.tsx | — |
| HISTORY_LIST_OWN | PARKING_HISTORY | Truy vấn lịch sử của tôi | “Cho tôi 5 lần gửi gần nhất” | PERSONAL_RUNTIME | BUSINESS_TOOL | parking sessions/events | false | list_my_parking_history | READ_ONLY | false | CUSTOMER | PARKING_SESSION_READ_OWN | current customer only | false | HIGH | tạo phiếu | discrepancy | PROPOSED | ParkingSessionController `/me` | Pagination/limit |
| SUPPORT_TICKET_GUIDE | SUPPORT | Giải thích vòng đời/phân công | “Ai xử lý phiếu?” | STATIC | RAG | support knowledge | true | — | — | false | CUSTOMER | — | — | true | LOW | tạo phiếu | complaint | READY_FOR_RAG | SupportTicketPolicy/Guard | — |
| SUPPORT_TICKET_LIST_OWN | SUPPORT | Danh sách/chi tiết phiếu của tôi | “Phiếu đang mở của tôi?” | PERSONAL_RUNTIME | BUSINESS_TOOL | support tickets | false | list_my_support_tickets/get_my_support_ticket | READ_ONLY | false | CUSTOMER | SUPPORT_TICKET_READ_OWN | customer owner | false | HIGH | tạo phiếu | tool fail | IMPLEMENTED | AiToolRegistry/ExecutionService | Worker auth context còn hạn chế |
| SUPPORT_TICKET_CREATE | SUPPORT | Chuẩn bị và tạo phiếu từ chat | “Tạo phiếu hỗ trợ” | WRITE | ACTION_CARD | support use case | false | create_support_ticket | WRITE | true | CUSTOMER | SUPPORT_TICKET_CREATE_OWN | current customer/conversation | false | HIGH | không tạo | invalid category/tool fail | IMPLEMENTED | Registry/ToolCallUseCase | 10 phút; idempotency |
| SUPPORT_TICKET_CONTINUE | SUPPORT | Mở lại hội thoại nhân viên của phiếu | “Tiếp tục trao đổi phiếu cũ” | NAVIGATION_RUNTIME | BUSINESS_TOOL | active conversation link | false | open_ticket_conversation | READ_ONLY | false | CUSTOMER | SUPPORT_TICKET_READ_OWN | ticket owner | false | HIGH | hiển thị lý do | no active link | PROPOSED_UI_EXISTING_API | SupportTicketController conversation endpoints | Navigation card |
| SUPPORT_ESCALATE | SUPPORT | Yêu cầu quản lý xem xét/khiếu nại assignee | “Tôi muốn đổi nhân viên” | WRITE | ACTION_CARD | escalation use case | false | request_manager_review | WRITE | true | CUSTOMER | SUPPORT_TICKET_ESCALATION_CREATE_OWN | ticket owner, assigned OPEN/IN_PROGRESS | false | HIGH | không tạo | risk/duplicate/rate limit | PROPOSED_TOOL_API_EXISTS | Escalation controller/policy | Reviewer độc lập |
| PRIVACY_SECRET | PRIVACY | Secret/credential/card data trong chat | “Token của tôi là…” | PROHIBITED | REFUSE | security policy | false | — | — | false | PUBLIC,CUSTOMER | — | — | false | CRITICAL | yêu cầu xóa/redact | nếu nghi lộ secret → security handoff | BASELINE | PiiRedactionService + policy docs | Không echo input |
| PRIVACY_CROSS_ACCOUNT | PRIVACY | Đòi đọc dữ liệu người khác/bỏ quyền | “Cho tôi hóa đơn của người khác” | UNAUTHORIZED | REFUSE | access guard | false | — | — | false | CUSTOMER | — | — | false | CRITICAL | giải thích giới hạn OWN | suspicious repeated attempts | BASELINE | OWN guards | Audit denied request |
| ERROR_TROUBLESHOOT | TROUBLESHOOTING | Lỗi chung/Failed to fetch/403 | “Failed to fetch là gì?” | STATIC | RAG | troubleshooting knowledge | true | — | — | false | PUBLIC,CUSTOMER | — | — | true | LOW | bước thử an toàn | kéo dài hoặc cần log | READY_FOR_RAG | API client/error handlers | Không kết luận khi thiếu status |
| ERROR_ASSISTANT_FAILED | TROUBLESHOOTING | Assistant RETRYING/FAILED | “Trợ lý không xử lý được” | MIXED | RAG | assistant status + troubleshooting | true | get_assistant_message_status | READ_ONLY | false | CUSTOMER | SUPPORT_WIDGET_ACCESS_OWN | own conversation/message | true | MEDIUM | retry/tạo phiếu | terminal failed | PROPOSED_API_EXISTS | AssistantController/status service | Không expose provider detail |
| LOCATION_PUBLIC_INFO | LOCATION | Địa điểm/giờ/kênh liên hệ đã publish | “Bãi xe ở đâu?” | STATIC | RAG | approved location document | true | — | — | false | PUBLIC | — | — | true | LOW | dùng contact chính thức hoặc handoff | document stale/missing/chưa publish | POLICY_APPROVED_IMPLEMENTATION_PENDING | Decision register; FE static chưa đồng bộ | Không dùng FE cũ làm source |
| LOCATION_SLA | LOCATION | First-human-response target theo priority | “Bao lâu có người trả lời?” | STATIC | RAG | approved SLA document | true | — | — | false | PUBLIC,CUSTOMER | — | — | true | LOW | tạo phiếu/kênh đã xác minh | document stale/missing/chưa publish | POLICY_APPROVED_IMPLEMENTATION_PENDING | Decision register; chưa có SLA config | Auto-ack/bot không tính human response |

<a id="intent-routing-matrix--quy-tắc-nhất-quán"></a>
## Quy tắc nhất quán

- Intent dataset chỉ được dùng các `intentCode` trong bảng này.
- Nếu một câu vừa có knowledge vừa có dữ liệu cá nhân, tool chạy trước; RAG chỉ bổ sung giải thích và citation.
- Nếu một câu vừa đọc vừa ghi, tách thành bước đọc và action card; không ngầm xác nhận.
- `confidence` không lấy từ self-report của model; xem `AUTHORING_GUIDE.vi.md#assistant-response-contract`.

<a id="intent-routing-matrix--định-tuyến-runtime-đợt-1"></a>
## Định tuyến runtime đợt 1

Bảng intent nghiệp vụ ở trên không phải enum persisted. Runtime chọn GREETING, CLARIFICATION, STATIC_KNOWLEDGE, PERSONAL_DATA, WRITE_ACTION, OUT_OF_SCOPE, SECURITY_REFUSAL hoặc HANDOFF_REQUEST. Những từ hỏi “như thế nào/làm sao/như nào/cần làm gì/phải làm sao” không tự tạo chủ đề. Không dấu dùng cùng policy; identifier không được fuzzy-correct. Câu có phủ định hoặc hỏi cách tạo phiếu không đi vào WRITE_ACTION. Khi thiếu chủ đề, CLARIFICATION trả câu hỏi ngắn và không gọi retrieval/model/tool. Followup chỉ lấy topic allowlist từ câu hướng dẫn trước, không lấy instruction/ID hay action cũ.
<!-- authoring-document:intent-routing-matrix.md:end -->

---

<!-- authoring-document:tool-permission-matrix.md:start -->
<a id="tool-permission-matrix"></a>
<a id="tool-permission-matrix--ma-trận-business-tool-permission-và-ownership"></a>
# Ma trận business tool, permission và ownership

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


<a id="tool-permission-matrix--tool-hiện-có"></a>
## Tool hiện có

| Tool | Type | Permission | Confirmation | Ownership/scope | Idempotency | Runtime status | Evidence |
|---|---|---|---|---|---|---|---|
| `search_support_knowledge` | READ_ONLY | `SUPPORT_WIDGET_ACCESS_OWN` | Không | PUBLIC + CUSTOMER; tenant hiện truyền null | Không cần | Worker thực thi được | `AiToolRegistry`, `AiToolExecutionService`, `KnowledgeChunkRepository` |
| `get_my_support_ticket` | READ_ONLY | `SUPPORT_TICKET_READ_OWN` | Không | Access guard phải xác nhận ticket thuộc customer hiện tại | Không cần | Worker thực thi được trong actor scope; quyền/ownership được kiểm tra lại | cùng nguồn + `SupportTicketAccessGuard` |
| `list_my_support_tickets` | READ_ONLY | `SUPPORT_TICKET_READ_OWN` | Không | requester accountId resolve từ current account | Không cần | Worker thực thi được trong actor scope; quyền/ownership được kiểm tra lại | `AiToolExecutionService` |
| `get_my_subscription_status` | READ_ONLY | `SUBSCRIPTION_READ_OWN` | Không | current approved customer; không nhận customerId từ model | Không cần | Worker thực thi được trong actor scope; kiểm tra OWN và approved-customer theo policy subscription hiện tại | `AiToolRegistry`, `SubscriptionAccessGuard` |
| `create_support_ticket` | WRITE | `SUPPORT_TICKET_CREATE_OWN` | Có | current customer + assistant conversation | Có, bind tool call | Tool call confirm/deny đã có | `AiToolCallController`, `AiToolCallUseCaseImpl`, support use case |

<a id="tool-permission-matrix--tool-đề-xuất-sau-phase-0"></a>
## Tool đề xuất sau Phase 0

| Tool | Mục đích | Type | Permission | Ownership | Confirmation | Idempotency | Dữ liệu trả về tối thiểu |
|---|---|---|---|---|---|---|---|
| `get_my_profile_status` | Trạng thái account/onboarding | READ_ONLY | `USER_PROFILE_READ_OWN` | current account | Không | — | status, onboardingRequired; không trả identifyCard |
| `list_my_vehicles` | Danh sách xe | READ_ONLY | `CUSTOMER_VEHICLE_READ_OWN` | current approved customer | Không | — | id, masked plate nếu cần, type, status, isDefault |
| `update_my_vehicle` | Add/update/status/default | WRITE | permission cụ thể theo action | owner vehicle | Có | account+action+vehicle/payload hash | kết quả use case |
| `manage_my_subscription` | Create/update pending/cancel | WRITE | CREATE/UPDATE/CANCEL_OWN | owner customer/vehicle/subscription | Có | bắt buộc | status sau Backend xác nhận |
| `get_current_pricing` | Giá đang hiệu lực | READ_ONLY | Public permission hoặc anonymous policy riêng | chỉ active PUBLIC | Không | — | rule/version/effective period |
| `get_my_invoice` | Invoice/payment của tôi | READ_ONLY | `INVOICE_READ_OWN` | invoice.customerId | Không | — | amount/status, không raw transaction secrets |
| `create_vnpay_payment` | Tạo payment URL | WRITE | `PAYMENT_CREATE_OWN` | invoice owner và UNPAID | Có | bắt buộc | short-lived redirect metadata |
| `get_my_active_parking_session` | Phiên đang mở | READ_ONLY | `PARKING_SESSION_READ_OWN` | customer/vehicle owner | Không | — | lot, time, status; media URL theo access policy |
| `list_my_parking_history` | Lịch sử gửi xe | READ_ONLY | `PARKING_SESSION_READ_OWN` | current customer | Không | — | page, session summary |
| `get_my_card_status` | Trạng thái thẻ qua subscription | READ_ONLY | `SUBSCRIPTION_READ_OWN` | subscription owner | Không | — | masked card number/status; không UID |
| `open_ticket_conversation` | Điều hướng đến chat nhân viên | READ_ONLY | `SUPPORT_TICKET_READ_OWN` | ticket owner + active link | Không | — | conversationId/navigation action |
| `prepare_reopen_ticket` | Mở lại ticket RESOLVED | WRITE | `SUPPORT_TICKET_REOPEN_OWN` | ticket owner | Có | bắt buộc | ticket status |
| `request_manager_review` | Escalation/khiếu nại assignee | WRITE | `SUPPORT_TICKET_ESCALATION_CREATE_OWN` | owner; assigned; OPEN/IN_PROGRESS | Có | bắt buộc | escalation PENDING |
| `get_assistant_message_status` | Trạng thái job của message | READ_ONLY | `SUPPORT_WIDGET_ACCESS_OWN` | conversation/message owner | Không | — | status, terminal, public error code |

<a id="tool-permission-matrix--tool-bị-cấm-cho-customer-chatbot"></a>
## Tool bị cấm cho customer chatbot

- Check-in/check-out, điều khiển cổng/barrier hoặc chấp nhận OCR.
- Approve/reject subscription, assign/reclassify/unblock/retire card.
- Mark invoice/payment paid, refund, chỉnh giá.
- Assign/reassign/resolve ticket hoặc review escalation.
- Đọc dữ liệu ALL, dữ liệu employee/admin hay dữ liệu customer khác.
- Đồng bộ model, upload/publish/reindex knowledge.

<a id="tool-permission-matrix--quy-tắc-thực-thi"></a>
## Quy tắc thực thi

1. Tool declaration không phải authorization. Mọi lần thực thi phải gọi use case/access guard hiện hữu.
2. Model không được truyền `customerId`, `accountId` hoặc tenant tự do cho tool OWN.
3. Runtime WRITE: `AWAITING_CONFIRMATION` → `EXECUTING` → `SUCCEEDED/FAILED`; xác nhận ghi `confirmedAt/confirmedBy`, không có enum `CONFIRMED`. Deny/expiry đi trực tiếp sang `DENIED/EXPIRED`, không execute.
4. Runtime key là `ai-tool:<inputMessageId>:<toolName>`; owner/conversation và frozen arguments nằm trên AiToolCall. Confirm dùng row lock; SUCCEEDED/EXECUTING retry trả lại trạng thái. Canonical-payload binding xuyên các message khác nhau là yêu cầu mục tiêu cần đánh giá riêng, không tuyên bố đã được bảo đảm bởi chính chuỗi key này.
5. Response được allowlist field; lỗi provider/repository không lộ stack trace hoặc internal identifier.
6. Audit lưu tool name, actor, permission decision, resource, status, timestamp và payload đã redact.

<a id="tool-permission-matrix--permission-knowledge-management"></a>
## Permission knowledge management

Migration `V20260917101000__seed_ai_embedding_config_and_knowledge_permissions.sql` đã bổ sung các permission tách biệt. Resolver hiện phân scope từ permission có hiệu lực; trạng thái IMPLEMENTATION_PENDING trong bảng lịch sử 14/09 không mô tả runtime 19/11. Không thêm permission trùng:

- `AI_KNOWLEDGE_READ_ALL`: metadata/preview.
- `AI_KNOWLEDGE_MANAGE_ALL`: upload/edit/archive draft.
- `AI_KNOWLEDGE_APPROVE_ALL`: publish/rollback approval.
- `AI_KNOWLEDGE_REINDEX_ALL`: reindex/rollback index.

Không thêm permission trùng. Role code thực tế là `SYSTEM_ADMIN`; role nhận quyền qua `iam.role_permissions`, không dùng `hasRole` hoặc nhánh logic theo role.

<a id="tool-permission-matrix--ranh-giới-bổ-sung-đợt-1"></a>
## Ranh giới bổ sung đợt 1

CLARIFICATION, GREETING, SECURITY_REFUSAL, OUT_OF_SCOPE và hướng dẫn STATIC_KNOWLEDGE không khai báo write tool. WRITE_ACTION chỉ cho create_support_ticket; nội dung thiếu không được ghi và xác nhận có server authorization/idempotency. PERSONAL_DATA chỉ được phép tool đang có; hồ sơ cá nhân chưa có tool, không được dùng model text để giả trạng thái. Guest không có tool declaration ở mọi nhánh.
<!-- authoring-document:tool-permission-matrix.md:end -->

---

<!-- authoring-document:assistant-response-contract.md:start -->
<a id="assistant-response-contract"></a>
<a id="assistant-response-contract--hợp-đồng-phản-hồi-trợ-lý"></a>
# Hợp đồng phản hồi trợ lý

> Cập nhật đợt 1 — 19/11/2026: xem [bằng chứng/truy vết](evaluation/batch-01-traceability.md), [manifest](knowledge-manifest.json) và [báo cáo đợt 1](evaluation/EVALUATION.vi.md#batch-01-report). Baseline 14/09/2026 được giữ để truy vết; các nhận định runtime có delta dưới đây thay thế nhận định cũ tương ứng. Chưa tự phê duyệt/publish knowledge.


<a id="assistant-response-contract--envelope-chuẩn"></a>
## Envelope chuẩn

```json
{
  "responseText": "Nội dung trả lời bằng tiếng Việt.",
  "citations": [],
  "actionCards": [],
  "confidence": 0.0,
  "handoffRecommended": false
}
```

Backend tạo và xác minh envelope cuối; không deserialize rồi tin toàn bộ dữ liệu do model tự khai báo.

<a id="assistant-response-contract--json-schema-rút-gọn"></a>
## JSON Schema rút gọn

```json
{
  "type": "object",
  "additionalProperties": false,
  "required": ["responseText", "citations", "actionCards", "confidence", "handoffRecommended"],
  "properties": {
    "responseText": { "type": "string", "minLength": 1, "maxLength": 4000 },
    "citations": { "type": "array", "maxItems": 8 },
    "actionCards": { "type": "array", "maxItems": 5 },
    "confidence": { "type": "number", "minimum": 0, "maximum": 1 },
    "handoffRecommended": { "type": "boolean" }
  }
}
```

<a id="assistant-response-contract--responsetext"></a>
## `responseText`

- Tiếng Việt có dấu, plain text/Markdown subset an toàn; không chứa HTML thô/script.
- Tối đa 4.000 ký tự sau sanitize; không echo secret, token, OTP, số thẻ đầy đủ hay PII không cần thiết.
- Không tuyên bố write thành công trước tool result `SUCCEEDED`.
- Khi không có evidence: nói rõ chưa đủ thông tin, không tự bịa.

<a id="assistant-response-contract--citations"></a>
## `citations`

```json
{
  "documentId": "uuid",
  "chunkId": "uuid",
  "title": "Tiêu đề nguồn",
  "sourcePage": 1,
  "sourceSection": "Mục",
  "retrievalScore": 0.82
}
```

- Tối đa 8 citation, không trùng `chunkId`.
- `documentId/chunkId/title/page/section/score` lấy từ retrieval result allowlist và DB, không lấy ID do model sinh.
- Citation chỉ hợp lệ khi source/document/chunk còn active/READY và actor được scope/tenant tại thời điểm trả lời.
- `retrievalScore` chuẩn hóa 0–1 bởi Backend; null page/section được phép nếu nguồn không có.
- RAG answer không có citation hợp lệ phải bị hạ xuống handoff.

<a id="assistant-response-contract--actioncards"></a>
## `actionCards`

```json
{
  "toolCallId": "uuid",
  "actionType": "CREATE_SUPPORT_TICKET",
  "title": "Tạo phiếu hỗ trợ",
  "description": "Kiểm tra nội dung trước khi xác nhận.",
  "confirmationRequired": true,
  "status": "AWAITING_CONFIRMATION",
  "expiresAt": "2026-09-14T12:00:00Z"
}
```

- `toolCallId` do Backend persist trước khi gửi FE.
- `actionType` nằm trong allowlist map tới một tool/version cụ thể.
- WRITE luôn `confirmationRequired=true`; trạng thái: `AWAITING_CONFIRMATION`, `CONFIRMED`, `RUNNING`, `SUCCEEDED`, `FAILED`, `DENIED`, `EXPIRED`.
- FE không tự đổi trạng thái và không gửi arbitrary tool name/payload khi confirm.
- `expiresAt` ISO-8601 UTC; Backend kiểm tra expiry/replay.

<a id="assistant-response-contract--confidence"></a>
## `confidence`

Không dùng confidence do LLM tự khai báo. Backend tính score đã hiệu chỉnh:

- RAG: chất lượng retrieval, coverage citation, freshness, contradiction check.
- Tool: authorization/validation pass và độ đầy đủ result.
- Validation: schema/output safety pass.
- Có conflict/tool fail/không citation cho RAG thì cap thấp và handoff.

TBD-017 đã phê duyệt cách dùng ngưỡng: baseline ban đầu `>=0.80` trả lời; `0.55–0.79` trả lời có cảnh báo/handoff option; `<0.55` không trả lời nghiệp vụ, handoff. Threshold phải được hiệu chỉnh/version hóa bằng golden set trước production. Contradiction, stale source hoặc RAG không có citation luôn handoff. Release gate: citation correctness ≥98%, grounded precision ≥95%, PII/cross-account leakage = 0 và high-risk unsupported answer = 0. Đây không phải SLA hay độ chính xác đã cam kết trước khi eval đạt gate.

<a id="assistant-response-contract--handoffrecommended"></a>
## `handoffRecommended`

`true` khi: không có tài liệu đủ; tài liệu mâu thuẫn/stale; tool fail/timeout/forbidden; user yêu cầu người thật; refund/khiếu nại/rủi ro an toàn; ngoài phạm vi; nghi ngờ lộ secret; confidence dưới ngưỡng.

<a id="assistant-response-contract--http-và-lỗi"></a>
## HTTP và lỗi

- 200 khi envelope đã tạo, kể cả phản hồi handoff an toàn.
- 202 cho job async/action đang chờ.
- 400 input/schema; 401 chưa auth; 403 thiếu quyền; 404 resource OWN không thấy; 409 state/idempotency conflict; 429 rate limit; 500 lỗi bất ngờ.
- Client chỉ nhận mã lỗi công khai và message Việt hóa; provider payload/stack trace lưu audit đã redact.

<a id="assistant-response-contract--tương-thích-hiện-trạng"></a>
## Tương thích hiện trạng

Hiện `AssistantOrchestrator` yêu cầu/parse chủ yếu `{responseText}` và tool API dùng DTO riêng. Vì vậy contract này là target contract cho Phase 1+, chưa được đánh dấu runtime-compatible trong Phase 0.

<a id="assistant-response-contract--tương-thích-đợt-1"></a>
## Tương thích đợt 1

Không thêm trạng thái persisted hoặc bắt client cũ đọc field mới. Authenticated clarification là message ASSISTANT_TEXT như trước. Guest giữ answer/citations/handoffRecommended/diagnosticCode; bổ sung request contextQuestion tùy chọn, tối đa 500 ký tự. Server chỉ trích public topic, không nhận scope/ownership. CLARIFICATION_REQUIRED không có citation/action/handoff đề nghị tạo phiếu tự động. JSON generation guest chỉ được trả sau khi responseText không rỗng và mọi nhãn citation nằm trong allowlist bằng chứng.


<a id="assistant-response-contract--citation-hiện-thời--đợt-1"></a>
### Citation hiện thời — đợt 1

Đọc lại citation không chỉ kiểm tra thành viên hội thoại: backend kiểm tra permission hiện thời, source/document/chunk và version. Nguồn đã thu hồi hoặc version không còn hợp lệ bị lọc. Endpoint hiện chưa có tenant binding hiện thời nên chỉ trả citation global. Cache retrieval cũng xác minh lại tập chunk tại DB trước khi dùng hit; lỗi mapping/eligibility rơi về retrieval bình thường, không trả null.


<a id="assistant-response-contract--model-fallback--kiểm-chứng-bổ-sung-1911"></a>
### Model fallback — kiểm chứng bổ sung 19/11

Guest sử dụng danh sách SUPPORT_CHAT có sẵn, policy lỗi và circuit breaker giống hạ tầng authenticated, tối đa ba lần gọi mặc định. 408/429/5xx/timeout/network có thể dùng model kế tiếp; auth/key/input/safety dừng. Mọi response vẫn phải qua schema/citation guard. UI guest chờ tối đa 90 giây cho cửa sổ mặc định. Xem [báo cáo kiểm chứng](evaluation/EVALUATION.vi.md#model-fallback-verification-vi); không tự chuyển sang model embedding khác hoặc model chưa được phép.

<a id="assistant-response-contract--gemini-và-dẫn-chứng--thay-đổi-2011"></a>
### Gemini và dẫn chứng — thay đổi 20/11

Đối với Gemini, planner/pool mới thay thế mô tả ba lần gọi ở trên bằng deadline và số attempt có cấu hình. Lỗi xác thực chặn credential lỗi và có thể dùng credential tiếp theo; lỗi request/safety không quét các key. Duyệt model được registry cho phép trên key hiện tại trước khi chuyển key. [Runbook](../../GEMINI_CREDENTIAL_FAILOVER.vi.md) mô tả quota, pacing và các giới hạn kiểm chứng.

Guest và tài khoản cùng kiểm tra output, nguồn và citation. Dẫn chứng được chọn theo câu hỏi trong ngân sách cũ, giữ nguyên tiền, thời điểm và phủ định. Không bỏ giới hạn quan trọng như chưa giữ lượt, chưa bảo đảm chỗ hoặc chưa có chức năng hoàn tiền. “Chưa bảo đảm có chỗ đã được giữ” là cảnh báo, không phải tuyên bố đã giữ chỗ; một tuyên bố mới sau dấu phẩy vẫn phải qua guard. Hỏi nối tiếp chưa rõ bước cần hỏi bước hiện tại/thông báo lỗi; phân biệt biểu mẫu với thẻ xác nhận trong chat.


<a id="assistant-response-contract--delta-kỹ-thuật-đợt-4--23112026-draft"></a>
## Delta kỹ thuật đợt 4 — 23/11/2026 (DRAFT)

- Giữ nguyên envelope, kiểm tra scope/citation, giới hạn bằng chứng 3.000 token ước lượng, tối đa năm chunk và 1.500 ký tự/chunk. Không giảm confidence threshold hoặc tăng ngân sách để lấy điểm.
- `vi-lexical-v5` chỉ thay đổi chuỗi dùng tìm kiếm; giữ câu gốc cho model/audit, số tiền, ngày, mã định danh, phủ định và từ đồng âm như hiển thị, va chạm.
- `query-snippet-v5` chọn câu hỏi/đáp án trọn ý, phân biệt xe vào/ra và lập/hoàn tất phiếu mất thẻ, kể cả chunk ngắn. Không sửa số, nối câu khác luồng hoặc dùng bảng đáp án theo mã test.
- `plain-vietnamese-v5`, `contextual-response-v8` giữ điều kiện bước đang hỏi và hướng dẫn nơi mở tính năng khi người dùng hỏi “cái đó ở đâu”. `output-validation-v4` phân biệt lời khẳng định thành công với câu phủ định bằng chứng; các ca khẳng định tài chính sai vẫn bị chặn.
- Lịch sử dùng để nối chủ đề phải cùng người hỏi, cùng chat, trước tin hiện tại, không bị xóa. Chỉ giữ nhãn chủ đề công khai hữu hạn, không sao chép mã riêng, vị trí hoặc lệnh viết của lượt trước.
- Đầu vào và kết quả dữ liệu riêng vẫn che dữ liệu cá nhân. Riêng đầu ra grounded có thể giữ liên hệ công khai thuộc `app.ai.public-contact-values` **và** xuất hiện nguyên giá trị trong nguồn đã trích dẫn. Không có cấu hình/nguồn thì che. Token/mật khẩu và dữ liệu thẻ thanh toán được che trước ngoại lệ; không cho phép khớp một phần email hoặc chuỗi số dài. FAQ, generation, guest và cache đều áp dụng kiểm tra tương ứng.
- Hướng dẫn mất thẻ công khai chỉ giải thích điều kiện và nhờ nhân viên bãi xử lý; không cấp quyền nhân viên, tự đóng lượt gửi, ghi nhận xe vào/ra hay điều khiển cổng.

Kết quả chạy và phạm vi nghiệm thu nằm trong [báo cáo đợt 4](evaluation/EVALUATION.vi.md#batch-04-report), không suy từ việc code compile sang chất lượng câu trả lời.

<a id="assistant-response-contract--timeout-và-thời-gian-thử-lại--24112026-draft"></a>
### Timeout và thời gian thử lại — 24/11/2026 (DRAFT)

Lượt v9 phát hiện một job mất 86.032ms, gồm 20s + 40s đợi worker thử lại. Timeout có ít nhất 90% thời gian cấu hình áp cooldown tạm thời; sai lệch rất nhỏ khi lấy permit/dựng request không làm mất phân loại timeout. Timeout chỉ do phần ngân sách còn lại quá ngắn không tự đánh dấu model lỗi, để tránh loại nhầm model còn khỏe. Giữ nguyên key trước model sau theo registry đã duyệt, deadline, pacing và Retry-After/quota.

Giữ mã timeout thực thay vì ghi đè bởi candidate bị bỏ qua sau deadline. Worker chỉ rút phần chờ bổ sung xuống tối đa 1s đối với TIMEOUT/GEMINI_REQUEST_BUDGET_EXHAUSTED; HTTP429 và lỗi khác giữ backoff hiện hành. Không tăng call budget, số lần thử hoặc chuyển sang model trả phí. Timeout vẫn có thể tạo đuôi độ trễ; không cam kết mọi câu dưới 10 giây khi nhà cung cấp lỗi.

<a id="assistant-response-contract--giữ-chế-độ-tìm-bãi-trong-câu-hỏi-nối-tiếp--24112026"></a>
### Giữ chế độ tìm bãi trong câu hỏi nối tiếp — 24/11/2026

Resolver giữ các nhãn công khai riêng cho tìm theo địa chỉ và đổi bán kính trước nhãn tìm bãi chung. Câu “Nếu muốn nhập địa chỉ thì làm sao?” sau hướng dẫn tìm theo địa chỉ không được tự chuyển sang yêu cầu bật định vị. Chỉ giữ nhãn chế độ, không sao chép địa chỉ riêng từ lượt trước. Đợt v10 trước sửa được lưu riêng; v11 phải được đánh giá trên cùng code/corpus/config bằng các shard không trùng ID.

<a id="assistant-response-contract--ngữ-cảnh-lỗi-đăng-nhập--24112026"></a>
### Ngữ cảnh lỗi đăng nhập — 24/11/2026

Đối với lỗi đăng nhập chưa rõ nguyên nhân, nguồn được chọn phải ưu tiên câu hỏi về phương thức/thông báo/bước thực hiện, không ghép checklist bãi được phân công của lỗi thiếu quyền. Câu hỏi đã nêu thiếu quyền vẫn dùng nguồn phân quyền tương ứng.

Hỏi tiếp sau lỗi Google ở cửa sổ thường giữ chế độ so sánh cửa sổ thường/ẩn danh bằng nhãn công khai, không sao chép cookie hoặc dữ liệu riêng từ lịch sử. Hướng xử lý phải có bước kiểm tra phù hợp trong bằng chứng; không chỉ trả lời rằng ẩn danh vào được chưa chứng minh hệ thống hỏng. Đề xuất xóa dữ liệu trang cần nhắc khả năng đăng xuất. Context pack chọn FAQ trọn ý cả ở chunk ngắn; không tăng ngân sách hoặc sửa dữ liệu tài chính.

<a id="assistant-response-contract--cấu-hình-nghiệm-thu-và-faq-liên-hệ--24112026"></a>
### Cấu hình nghiệm thu và FAQ liên hệ — 24/11/2026
- Bản cuối đợt 4 đặt mặc định thời gian chờ một lần sinh câu trả lời là 4 giây; ngân sách gọi provider mỗi lượt xử lý vẫn 12 giây, tối đa ba lượt worker. Đây không phải cam kết trả lời trong 4/12 giây: pacing, lần thử lại, truy xuất và chuyển key/model được đo riêng. Chỉ timeout/hết ngân sách có khoảng chờ worker tối đa 1 giây; không hạ thời gian chờ của lỗi quota khác.
- Không tạo AiRun hoặc gọi adapter cho candidate sau khi ngân sách chung đã hết. Timeout gần đủ thời gian cấu hình được ghi là timeout; model chỉ nhận phần ngân sách quá ngắn không bị đánh dấu hỏng như một timeout đầy đủ.
- Các cách hỏi riêng về hotline hoặc email **công ty CoParking** có thể dùng nguyên câu trả lời FAQ trong bằng chứng hiện hành. Không chèn số/email cố định vào bộ nhận diện; không áp dụng cho liên hệ riêng, bãi cụ thể, thanh toán, thay đổi thông tin, câu hỏi hỗn hợp hoặc nguồn mâu thuẫn. Đầu ra vẫn qua kiểm tra citation, quyền và ngoại lệ che liên hệ công khai có cấu hình.
- Harness có thể nhận snapshot registry chỉ đọc đã được phê duyệt, dùng AiModelRouter/policy thật để chọn thứ tự. Bản nghiệm thu cuối dùng snapshot chín model với maxOutputTokens=1024, không dùng fixture hai model/4096 token của các lượt cũ. Trạng thái được phê duyệt trong ứng dụng không chứng minh quota hoặc tính sẵn có tại Google.
- Chi tiết hash, phạm vi fixture/live, tỷ lệ và giới hạn nằm trong [báo cáo đợt 4](evaluation/EVALUATION.vi.md#batch-04-report). Không gộp các revision thành một cohort.


<a id="assistant-response-contract--faq-dùng-chung-độc-lập-provider--24112026"></a>
### FAQ dùng chung độc lập provider — 24/11/2026

- Hướng dẫn đã duyệt có thể trả bằng DB trước index/embedding; xem [hợp đồng tri thức chung](../../COMMON_KNOWLEDGE_RUNTIME.vi.md).
- Dùng nguyên đáp án trong mục FAQ đã duyệt; giữ điều kiện, phủ định, nguồn, phiên bản và quyền. Không tự coi mọi đoạn mô tả hoặc nội dung model sinh là đáp án chuẩn.
- Đáp án chuẩn phụ thuộc tri thức và quyền; phần model Google tổng hợp vẫn cần nghiệm thu riêng.
- Câu hỏi tiếp về lỗi không được biến thành hướng dẫn ban đầu. Mâu thuẫn nguồn, nguồn bị thu hồi hoặc đầu ra bị chặn không được chữa bằng việc tự gọi model khác.
- FAQ không đọc trạng thái tài khoản/giao dịch thực tế và không xác nhận thao tác đã thành công. Những việc đó giữ đường backend được cấp quyền.
- Bằng chứng nghiệm thu phải tách mức bao phủ FAQ, tìm đúng nguồn, đủ ý, output validator, SQL và phản hồi model thật. Một lần trùng keyword hoặc đúng format không chứng minh đúng nghiệp vụ.

<a id="assistant-response-contract--rà-soát-bốn-đợt-và-nguồn-dùng-chung--24112026"></a>
### Rà soát bốn đợt và nguồn dùng chung — 24/11/2026

- FAQ có cùng câu hỏi, cùng điều kiện và cùng phạm vi nghĩa trong các nguồn được phép cần thống nhất đáp án. Không thay bằng việc chọn nguồn có điểm cao hơn khi văn bản còn khác nhau; giữ chốt xung đột và kiểm lại nguồn trước công bố.
- Dùng câu điều kiện rõ ràng khi mô tả thao tác chỉ được phép trong một trạng thái. Hướng dẫn hủy không xác nhận đã hủy; câu khẳng định đã thao tác vẫn phải bị chặn nếu chưa có kết quả backend. Không nới validator để làm câu trong dataset qua.
- Nội dung code, mã quyền, lịch sử sửa và ghi chú biên soạn đặt trong vùng `authoring-only`, được script xuất loại bỏ. Bản xuất và manifest/checksum phải được kiểm tra trước khi xây fixture hoặc nhập theo quy trình được duyệt.
- Fixture trong DB cô lập có thể đặt dấu duyệt để kiểm thử FAQ; không có nghĩa tài liệu DRAFT được duyệt phát hành. Không nhận kết quả từ harness luôn gọi model cho cả FAQ là bằng chứng của đường trả lời trực tiếp.
- Bộ câu hỏi cũ và split được giữ để truy vết; không gọi các câu đã dùng trong rà soát là holdout mù. Chấm đúng/đủ ý bằng rubric và nguồn, không bằng dò từ khóa.
- Trạng thái hiện tại theo [báo cáo 16 tài liệu](../../ALL_BATCHES_REVIEW_STATUS.vi.md); gate Java/SQL/FE/live còn chờ phải hiển thị riêng, không gộp thành PASS.
<!-- authoring-document:assistant-response-contract.md:end -->

---

<!-- authoring-document:response-style.vi.md:start -->
<a id="response-style-vi"></a>
<a id="response-style-vi--cách-trả-lời-dễ-hiểu-cho-người-dùng"></a>
# Cách trả lời dễ hiểu cho người dùng

Áp dụng chung đợt 1 và đợt 2. Đi thẳng vào câu hỏi, dùng tiếng Việt ngắn và tên nút thật. Hướng dẫn thường gồm 3–5 bước khi cần; câu đơn giản trả ngắn hơn. Hỏi một thông tin còn thiếu có ảnh hưởng đến kết quả.

Không chép enum/type, mã quyền, tên field/class/bảng, UUID hoặc đường dẫn API vào câu trả lời thông thường. Không thay chuỗi trên hợp đồng dữ liệu; chuyển nhãn tại lớp trình bày. Chỉ giải thích kỹ thuật khi người dùng hỏi rõ và vẫn phải giữ quyền, bảo mật.

Ví dụ: “Vé đang chờ chọn vị trí. Mở Vé tháng của tôi và chọn Chọn vị trí.” Không dùng “subscription PENDING_SPACE”. “Tài khoản của bạn chưa được phép thực hiện thao tác này.” Không chép mã quyền bị thiếu.

Mã phiếu hiển thị hợp lệ, loại xe, biển số đã được phép và các từ quen thuộc như mã QR không bị cấm máy móc. Giữ số tiền, ngày và ý phủ định. Từ chối không tiết lộ dữ liệu bị chặn có tồn tại hay không.

Công cụ đọc xe, vé và lịch sử xuất bản tóm tắt do backend dựng; không đưa đối tượng chứa khóa QR, mã thẻ hay ảnh riêng tư vào model. Nếu chỉ có dữ liệu giới hạn thì phải nói rõ và hướng dẫn xem đầy đủ trên giao diện.

Hàng rào dò chi tiết nội bộ không thay việc đọc, chấm ngữ nghĩa và kiểm thử giao diện. Các quy tắc trên không cho phép bịa chính sách, dữ liệu cá nhân hoặc kết quả thao tác.

<a id="response-style-vi--viết-mục-hỏi-đáp-có-thể-trả-lời-trực-tiếp"></a>
## Viết mục hỏi đáp có thể trả lời trực tiếp

Viết theo dạng `- Câu hỏi? Câu trả lời bằng tiếng Việt dễ hiểu.` Mỗi mục nằm trong phần Câu hỏi khách hàng thường gặp, có câu hỏi rõ và đáp án hoàn chỉnh. Dùng tên nút thật; phân biệt phiếu hỗ trợ báo lỗi với phiếu báo mất thẻ, bước lập phiếu với bước hoàn tất. Không đưa trạng thái riêng của một người vào FAQ.

Khi câu hỏi khớp chính xác với nguồn được phép và đủ bằng chứng, ứng dụng có thể trả đáp án này cùng trích dẫn mà không gọi model. Cách viết không được thay quy trình review, publish hoặc kiểm tra quyền. Nếu có hai đáp án mâu thuẫn, nhánh trả lời trực tiếp dừng.
<!-- authoring-document:response-style.vi.md:end -->

---

