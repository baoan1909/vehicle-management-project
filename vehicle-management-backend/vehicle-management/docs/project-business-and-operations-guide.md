# Nghiệp vụ, phát triển và vận hành Vehicle Management

Cập nhật **06/12/2026** theo repository. Đây là tài liệu tổng hợp các phần còn lại của `docs`, dùng cùng tám hướng dẫn chuyên đề. Các kế hoạch/review lịch sử đã tách khỏi quy tắc hiện hành; trạng thái trong code/cấu hình quyết định tính năng đã có. Một hướng dẫn mới không phải bằng chứng một môi trường đã được deploy hoặc kiểm thử live.

## 1. Bộ tài liệu chuẩn và thứ tự đọc

| Tài liệu | Phạm vi |
| --- | --- |
| [Clean Architecture](clean-architecture-guide.md) | Boundary, dependency, domain và transaction |
| [Backend coding standard](backend-coding-standard.md) | Naming, controller, mapper, entity/query, validation/test |
| [Package, role và permission](package-structure.md) | Nơi đặt code, sáu role hiện tại, action/scope/lifecycle |
| [MinIO](minio-guide.md) | Bucket, ảnh/file, private access, cleanup/backup |
| [YOLO/OCR](yolo-ocr-license-plate-guide.md) | Contract nhận diện, review, giới hạn và rollout |
| [Keycloak](keycloak-guide.md) | Identity, JWT, provisioning, theme, secrets |
| [Thanh toán](payment-methods-guide.md) | SePay/VNPay/ví/tiền mặt, giới hạn và ZaloPay chưa triển khai |
| [PostgreSQL 17 + pgvector + PostGIS](postgresql17-pgvector-postgis-guide.md) | Schema, Flyway, index, spatial/vector, reference/time |
| Tài liệu này | Business flows, support/realtime, AI ops, map/cache/time, QA và quản trị tài liệu |

Nhận task mới: xác định actor, permission, scope, trạng thái đầu/cuối, dữ liệu sở hữu, nguồn sự thật và failure path; tìm use case/policy/mapper có thể tái dùng; chỉ sau đó mới thiết kế code. Không dùng kế hoạch cũ trong archive làm yêu cầu đã duyệt cho một tính năng mới.

<a id="partner"></a>
## 2. SaaS đa bãi, organization và onboarding

Cấu trúc sở hữu: platform → organization đối tác → bãi → zone/space/lane/device. Account tham gia organization qua membership; phân công bãi và ca tạo phạm vi vận hành, không chuyển ownership dữ liệu. Mọi ID client gửi phải được authorize lại theo organization và resource.

Partner registration và tạo organization phải giữ tính nhất quán account/organization/membership, approval và catalog seed. Có account không tự có bãi; có bãi không tự được activate. Dùng effective permission thay kiểm tra tên role cho hành động mới. Phạm vi quản lý target account tại [Keycloak](keycloak-guide.md#provisioning).

Hồ sơ khách hàng bắt buộc có họ tên, số điện thoại, ngày sinh, giới tính, CMND/CCCD và địa chỉ liên hệ đầy đủ (tỉnh/thành, phường/xã, địa chỉ cụ thể; danh mục địa giới vẫn theo `VietnamAddressPolicy`). Ảnh đại diện và chữ ký không phải điều kiện gửi hoặc duyệt hồ sơ. Quy tắc được kiểm tra ở gửi mới, cập nhật, gửi duyệt lại và phê duyệt; hồ sơ cũ còn thiếu cần được bổ sung, không tự điền dữ liệu giả. Form `/customer/profile` đánh dấu `*`, có hai nút Hoàn tác và Gửi hồ sơ/Cập nhật hồ sơ/Gửi duyệt lại căn giữa cuối phần nhập liệu. Lỗi nhập liệu có thông báo nổi, lỗi theo trường và focus trường đầu tiên; kết quả gửi/cập nhật cũng hiển thị nổi. Quy trình duyệt, revision chống ghi đè, moderation ảnh và các quyền dịch vụ được giữ riêng.

Khách hàng chưa hoàn tất onboarding vẫn dùng giao diện client để tìm bãi, xem bảng giá, hướng dẫn và hỗ trợ theo quyền hiện có. `current-access.customerContext` xác định giao diện hồ sơ từ projection khách hoặc các permission nghiệp vụ khách được gán, kể cả khi chưa có bản ghi customer; đây không phải quyền thực hiện giao dịch. Đăng nhập không ép khách vào hồ sơ quản trị. Đăng ký dịch vụ, ví và phương tiện cá nhân vẫn qua effective permission và điều kiện hồ sơ/phê duyệt ở backend; client hiển thị liên kết hoàn tất/xem hồ sơ. Yêu thích bãi được lưu cục bộ cho đến khi customer có trạng thái `ACTIVE/APPROVED`; chỉ khi đó mới đồng bộ API yêu thích.

Ngữ cảnh cổng quản trị có ưu tiên khi actor có phạm vi `PARKING_SCOPE_PLATFORM`: đăng nhập chọn route `/admin` được cấp quyền (thông thường `/admin/dashboard`), kể cả khi role được gán thêm quyền nghiệp vụ khách hoặc đã có projection customer. Không suy ra đây là khách hàng chỉ vì bộ quyền rộng có các quyền khách; `customerContext` không cấp thêm quyền và frontend vẫn kiểm tra effective permission cho từng route. Quy tắc áp dụng tương tự cho role tùy chỉnh có cùng phạm vi, không kiểm tra tên role.

### Catalog nháp và kích hoạt bãi

Luồng seed hiện có claim `organizations.catalog_seeded_at` một lần, copy loại xe, loại vé và price plan thành **DRAFT**; price rule được khởi tạo riêng theo bãi từ plan đang hiệu lực, UUID độc lập, nối dependency bằng source UUID và giữ `source_catalog_id`. Tạo thủ công cũng là DRAFT theo use case, không tin trạng thái active client gửi. Lỗi transaction rollback cả marker/catalog; thêm membership/account vào organization có sẵn không reset catalog.

Partner sửa nháp và công bố theo dependency: loại xe/vé → plan có thời gian hiệu lực → rule. Chưa có publish cả bộ nguyên tử. Trạng thái vé `DRAFT/ACTIVE/INACTIVE`; loại xe/plan/rule có `lifecycle_status` và `is_active` tương thích được DB bảo vệ. UPCOMING/EXPIRED là hiệu lực theo ngày, không thay lifecycle publication.

Công bố catalog organization không tự bật dịch vụ ở bãi. Từng bãi cần chọn cặp xe/vé phục vụ, topology/layout hợp lệ và giá active có hiệu lực cho các cặp đã bật. Visitor cần coverage giá đủ ngày; không bắt bãi cung cấp vé tháng nếu không chọn dịch vụ đó. Readiness API và use case activate kiểm tra dữ liệu thật, không chỉ kiểm tra đã tồn tại một price rule.

Luồng giá COP-45 dùng phương án B: Partner có `PARKING_SCOPE_PARTNER` và action permission tạo/xuất bản kế hoạch; chỉ kế hoạch đang hiệu lực mới được dùng để lập hoặc khởi tạo quy tắc nháp cho bãi. Chỉ actor có `PARKING_SCOPE_ASSIGNED` và quyền cập nhật, không có `PARKING_SCOPE_PARTNER`, được gửi duyệt; Partner dùng xuất bản trực tiếp hoặc duyệt yêu cầu đang chờ. Manager có scope bãi và quyền tạo/cập nhật được lập nháp rồi `POST /api/catalog/price-rules/{id}/submit`. Yêu cầu `PRICE_RULE_PUBLICATION` lưu tại `operations.approval_requests`; quy tắc giữ `DRAFT` trong thời gian chờ. Nội dung đang chờ duyệt được sửa với quyền cập nhật, nhưng không được bỏ bản nháp. Mỗi lần lưu thay thế yêu cầu đang chờ bằng một yêu cầu mới trong cùng transaction; yêu cầu cũ chuyển CANCELLED và người gửi ban đầu được giữ nguyên. Partner cùng tổ chức có quyền cập nhật duyệt và xuất bản qua `/{id}/approve`, hoặc từ chối qua `/{id}/reject` với lý do bắt buộc. Cả hai thao tác gửi `approvalRequestId` đang xem; backend từ chối với 409 nếu nội dung đã được chỉnh sửa hoặc gửi lại sau khi mở bản đang xem. Frontend tải mã yêu cầu trước nội dung quy tắc để không ghép nội dung cũ với mã duyệt mới; lỗi phiên bản yêu cầu xem lại bản mới, không tự thử duyệt lại. Manager sửa nháp bị từ chối rồi gửi lại; không được gọi activate trực tiếp hoặc sửa quy tắc đã xuất bản. Quy tắc đang áp dụng bị khóa chỉnh sửa cho mọi actor, kể cả có quyền xuất bản và chưa phát sinh sử dụng; muốn đổi giá cần tạo bản nháp mới. Cả sửa từng mục và hàng loạt đều tuân theo giới hạn này. Quyết định duyệt và việc xuất bản nằm trong cùng transaction; khóa quy tắc bảo vệ gửi/duyệt đồng thời. API `GET /api/catalog/price-rules/approvals?parkingLotId=...` chỉ trả yêu cầu cho các quy tắc trong phạm vi đọc của actor. Partner vẫn có thể xuất bản nháp tự lập khi không có yêu cầu đang chờ; nháp đang chờ phải qua thao tác duyệt.

Cấu hình đang áp dụng không được sửa nội dung qua API hoặc sửa hàng loạt: kế hoạch/quy tắc giá, loại phương tiện đã công bố, loại vé ACTIVE, loại thẻ đang bật và voucher ACTIVE. Giữ kiểm tra action permission và phạm vi trước khi thay đổi; các catalog thuộc Partner xác định organization bằng truy vấn scalar, khóa organization rồi đọc/khóa lại bản ghi để kiểm tra lifecycle hiện tại. Trạng thái bật/tắt dịch vụ tại từng bãi không làm cấu hình gốc đã công bố trở thành bản nháp có thể sửa. Các thao tác kích hoạt, ngừng/tạm dừng và áp dụng tại bãi dùng endpoint, quyền và điều kiện riêng. Loại phí sàn và phiên bản tỷ lệ chỉ sửa khi DRAFT theo policy hiện có; không mở quyền sửa bằng cách kiểm tra tên role.


`GET /api/parking/parking-lots/{id}/activation-readiness` trả từng điều kiện topology, sơ đồ, danh mục/giá, vị trí và danh sách thiếu. Hai cờ `vehicleTypesReady` và `ticketTypesReady` kiểm tra riêng ít nhất một loại đang hoạt động, cùng tổ chức và được bật tại bãi theo enrollment/exclusion hiện có (giữ quy tắc mặc định cho bãi legacy). UI hiển thị hai hạng mục riêng, tính vào phần trăm hoàn thiện; API kích hoạt cũng yêu cầu cả hai. Giao diện tổng quan dùng kết quả này cho checklist và nút kích hoạt; API activate/request-activation luôn kiểm tra lại dữ liệu thật. Phân công manager không chuyển ownership hoặc tự thu hồi quyền quản lý/kích hoạt của Partner cùng tổ chức. Người có `PARKING_TOPOLOGY_CONFIGURE_ALL` và `PARKING_SCOPE_ASSIGNED` được kích hoạt trực tiếp bãi SETUP nằm trong danh sách phân công khi đã hoàn tất toàn bộ điều kiện, không gửi yêu cầu Partner duyệt. Không cấp thêm PARKING_LOT_UPDATE_ALL cho Manager; quyền sửa/xóa/bảo trì và kích hoạt lại vẫn giữ phạm vi hiện có. Partner cùng tổ chức dùng PARKING_LOT_UPDATE_ALL + PARKING_SCOPE_PARTNER. API activate đọc/khóa lại bãi còn hiển thị nghiệp vụ rồi kiểm tra permission, scope, trạng thái và readiness trong transaction; chặn bãi đã đóng, tổ chức đóng/đang đóng và vận hành bị đình chỉ. Endpoint activation-request cũ tương thích bằng cách thực hiện cùng luồng kích hoạt trực tiếp; không tạo yêu cầu chờ mới. Kích hoạt thành công xóa cờ yêu cầu cũ.

Thao tác “Kích hoạt” loại xe/vé trên UI công bố catalog rồi áp dụng tại bãi đang chọn; hai bước vẫn dùng API hiện hữu, không phải transaction nguyên tử cả bộ. Nếu áp dụng tại bãi lỗi, UI báo rõ phần đã công bố, tải lại availability và cho thử lại; không báo kích hoạt thành công. Chọn nhiều/chọn tất cả trong trang áp dụng cho danh mục xe/vé và plan/rule; thao tác hàng loạt kiểm tra từng mục, giữ kết quả lỗi từng mục, không công bố là toàn bộ thành công khi có lỗi.

Metadata `PRICE_RULE_SETUP` trong seed cũ có `DRAFT` dù phiên bản hiện hành đã có `published_at`. Migration hiệu chỉnh chỉ đổi parent đang mâu thuẫn sang `PUBLISHED`, giữ nguyên phiên bản/nội dung/audience/progress và trạng thái `INACTIVE/ARCHIVED`. Chỉ sửa badge frontend không sửa được dữ liệu API; sửa migration cũ gây lệch checksum. Kiểm chứng bằng Flyway trên PostgreSQL kiểm thử và đối chiếu trạng thái hướng dẫn với phiên bản hiện hành.

API public giá không có parkingLotId thì trả rỗng theo hợp đồng, không fallback catalog nội bộ. Public chỉ trả catalog/giá được phép hiển thị, DTO không lộ organization/actor/audit nội bộ. Lookup loại xe không chọn bãi có bộ phân loại canonical riêng; không gộp hai nghĩa này.

Sửa/publish catalog có organization lock sau authorization để kiểm soát overlap đồng thời. Sửa trường loại xe qua bãi hiện vẫn có thể ghi record dùng chung organization nếu actor đủ guard/action/scope; không tự đổi thành override riêng từng bãi từ task UI. Muốn đổi ranh giới này phải chốt nghiệp vụ và migration riêng.

### Hồ sơ organization

Đã có contract `/api/iam/organizations/my-profile` và profile update requests: đề xuất giữ trong approval, chỉ approve mới cập nhật organization; reject có lý do; mỗi organization một request pending và review có lock. Tuy nhiên ba profile permissions chưa gán default seed roles, không được mô tả mọi partner đã có sẵn flow UI. Quyền registration review ban đầu và profile-update review là hai năng lực khác nhau.

## 3. Nhân sự, phân công và ca

Partner phân công/điều chuyển manager/employee giữa bãi cùng đơn vị. Manager quản lý employee đã nằm trong các bãi thuộc phạm vi và xếp ca; không tự gán employee vào một bãi mới chỉ vì có quyền tạo account. Đã duyệt nhưng chưa có phân công có thể trả `ORGANIZATION_ACCESS_REQUIRED`.

Mỗi bãi có các mẫu ca độc lập theo tên và khung giờ, hỗ trợ qua đêm. Mẫu đang hoạt động và ca thực tế trong cùng bãi không được chồng giờ; hai ca tiếp giáp được phép. Kiểm tra theo thời điểm thực tế, gồm ranh giới ngày/tuần. Bãi khác có lịch riêng.

Sinh lịch tuần chỉ tạo ca DRAFT còn thiếu từ mẫu đang hoạt động, không tự phân công hoặc sửa/gỡ phân công đã có. Thay đổi mẫu áp dụng cho ca sinh mới; chạy lại không cập nhật thời gian ca đã tồn tại. Quy tắc roster cũ không còn được dùng; endpoint tự xếp người và CRUD roster đã được gỡ, dữ liệu lịch sử vẫn được giữ.

Người có quyền chọn nhân viên thủ công cho từng ca. Danh sách khả dụng do backend lọc: nhân viên hoạt động có vai trò vận hành, được phân công vào bãi trong toàn bộ thời gian ca, chưa có trong ca và không trùng ca khác của bãi. Kiểm tra lại khi lưu dưới khóa ca. Phân công mới không có cổng trực. Nhân sự tối thiểu mỗi ca là tổng `ceil(số làn hoạt động / 2)` tại từng cổng thuộc khu/cổng hoạt động; cho thêm người vượt mức này. Thiếu người là cảnh báo có thể xác nhận khi duyệt, không phải yêu cầu tự tạo người hoặc tự lấp chỗ.

Ca DRAFT phải được duyệt thành SCHEDULED trước khi mở. `SHIFT_OPEN_OWN` cho nhân viên được phân công mở và đóng ca của mình; người có `SHIFT_UPDATE_ALL` được thao tác trong phạm vi bãi được phép. Mở ca chỉ trong khung giờ và khi không có ca khác OPEN tại bãi. Ca trước phải được đóng rõ ràng; không tự đóng khi hết giờ. Biểu mẫu mở/đóng ghi tiền đầu/cuối ca không âm, ghi chú, người và thời điểm thực hiện. Ca CLOSED không tiếp tục cấp phạm vi vận hành theo ca dù phân công lịch sử vẫn được lưu.

Phân công ca không tự cấp permission check-in/thanh toán. Actor có scope shift cần ca hợp lệ khi thực hiện nghiệp vụ, không chỉ lúc login. Thống kê và doanh thu phải dựa record/payment truth trong scope và thời gian chính xác, không tự gán mọi khoản tiền trong bãi cho người vừa mở ca.

<a id="catalog"></a>
## 4. Catalog và access-control

| Dữ liệu | Luồng và guard cần giữ |
| --- | --- |
| Loại xe | Canonical classification và bản catalog organization; bật phục vụ tại bãi là điều kiện riêng |
| Loại vé | Visitor/registered cùng lifecycle, kỳ hạn và dependency; không dùng code tự do để vượt policy |
| Loại thẻ | Thuộc owner catalog; đổi loại thẻ phải qua reclassification với trạng thái phù hợp |
| Plan/rule | Có tổ chức, cặp xe/vé, thời gian/coverage, overlap validation và trạng thái publish |
| Card inventory | Vật lý theo bãi/loại/lifecycle; không là lookup có thể CRUD trạng thái tùy ý |

List, detail và write phải cùng scope; không sửa lỗi list thiếu dữ liệu bằng bỏ điều kiện organization. Public lookup chỉ phục vụ hợp đồng công khai, không expose toàn bộ API quản trị. Giá dùng cho phiên/invoice phải xác định theo rule hiệu lực và snapshot của luồng, không lấy giá hiển thị UI làm căn cứ thu tiền.

### Vòng đời thẻ hiện tại

`CardStatus`: `AVAILABLE`, `RESERVED`, `ASSIGNED`, `IN_USE`, `LOST`, `BLOCKED`, `RETIRED`.

| Thao tác | Điều kiện / hệ quả |
| --- | --- |
| Tạo | Khởi tạo AVAILABLE, kiểm tra định danh/loại/bãi |
| Reserve | AVAILABLE→RESERVED; dành cho workflow đang chờ |
| Assign | AVAILABLE hoặc RESERVED qua đúng hàm → ASSIGNED |
| Vào bãi | Transition sang IN_USE theo use case và thẻ/vé hợp lệ |
| Ra bãi | Registered có thể về ASSIGNED; release đúng workflow về AVAILABLE |
| Block | AVAILABLE/RESERVED/ASSIGNED/IN_USE→BLOCKED, lưu trạng thái trước khóa và audit |
| Unblock | Khôi phục `statusBeforeBlocked`, không luôn đặt AVAILABLE |
| Lost | Chuyển qua báo mất/policy, không tự giải phóng các ràng buộc liên quan |
| Recover | LOST→AVAILABLE qua kiểm tra và ghi người/thời điểm/lý do; không tự gắn lại vé cũ |
| Retire | RETIRED là kết thúc sử dụng; chặn flow còn phiên/vé/report ràng buộc theo guard |

Domain policy có các transition cơ bản; application chịu trách nhiệm ràng buộc xuyên thẻ/subscription/session/report. Không suy ra một hàm policy cho phép transition là actor được phép gọi trực tiếp. `delete` không được dùng hard-delete để mất dấu lịch sử. Hỏng thẻ là lý do retire, không tự thêm enum DAMAGED từ đề xuất cũ.

### Voucher, tài trợ và lượt dùng

Nguồn hiện tại: [voucher application](../src/main/java/com/ban/vehicle_management/application/catalog/voucher). Scope voucher `PLATFORM/PARTNER/PARKING_LOT`; trạng thái `DRAFT/ACTIVE/PAUSED/EXPIRED`; giảm `PERCENTAGE/FIXED_AMOUNT`. Ownership organization/bãi xác định từ actor và guard, không nhận organizationId tùy ý. Scope/organization/bãi không đổi sau tạo qua generic update.

Platform scope tạo platform voucher; partner scope tạo partner hoặc bãi cùng đơn vị; assigned scope chỉ trong bãi được giao. Actor chỉ có assigned scope hiện không được activate/pause voucher theo guard. Các thông báo lỗi có thể gọi tên role, nhưng quyết định dựa effective permissions/scope; không chép tên role thành kiểm tra mới.

Luồng subscription có quote → reserve redemption theo invoice → redeem sau điều kiện thanh toán hoặc release khi flow bị hủy theo use case. Redemption `RESERVED/REDEEMED/RELEASED`, giới hạn tổng và mỗi customer; quote không giữ lượt dùng vĩnh viễn và refresh UI không được trừ lượt lần hai. Funding source enum có PLATFORM/PARTNER/EXTERNAL_SPONSOR; default financial term theo scope, không tự suy nguồn tài trợ từ text voucher.

Chiến dịch toàn sàn/partner opt-in, stacking phức tạp hay SaaS package trong governance cũ có phần định hướng. Không ghi toàn bộ là đã triển khai chỉ từ voucher API. Thêm campaign phải chốt ngân sách, scope, quy tắc cộng dồn, nguồn tài trợ, thời hạn và đối soát; không cho partner sửa chiến dịch platform bằng quyền sửa voucher của mình.

## 5. Subscription, gia hạn, chỗ và QR

Subscription liên kết customer/xe, bãi/zone/chỗ theo chế độ, loại vé, giá, approval/payment và validity. Trạng thái hiện tại: `PENDING`, `PENDING_PAYMENT`, `PENDING_CARD`, `PENDING_SPACE`, `ACTIVE`, `EXPIRED`, `CANCELLED`, `REJECTED`, `TERMINATED`. Không gộp approved, paid, đã cấp thẻ và active thành một cờ.

Luồng cần giữ: tạo own/for-customer theo guard → quote giá/voucher → chọn ô hoặc để tự động trong phiếu đăng ký → lưu yêu cầu/idempotency và gắn allocation SPACE trong cùng transaction → approve/reject → thực hiện nghĩa vụ payment/cấp thẻ theo trạng thái → active khi đủ điều kiện. Form khách hàng mặc định Vé tháng nếu bãi có gói này. Preview chỉ đọc; khi xác định bãi SPACE có ô và đủ thông tin vé, form gọi endpoint hold để tự động giữ một ô cụ thể, hiển thị mã ô và hạn giữ. Chọn tay cũng gọi hold trước khi đóng popup. Hold nháp mặc định 5 phút, gia hạn khi form còn được sử dụng, trả khi đóng/đổi thông tin và hết hạn qua scheduler. Backend khóa các zone theo thứ tự ổn định rồi đọc/khóa allocation và space, kiểm tra phiên đang mở và allocation chồng thời hạn; exclusion constraint PostgreSQL bảo vệ cả hold nháp lẫn vé đã gửi. Khách khác thấy ô đang giữ không thể chọn; request tranh chấp trả 409. Khi gửi, backend xác minh chủ sở hữu, thông tin vé và hạn giữ rồi chuyển cùng allocation sang subscription, không thả và lấy lại ô. Bãi CAPACITY không yêu cầu chọn ô. Expiry/cancel/reject/termination phải giải phóng reservation/allocation/card theo use case; không set ACTIVE bằng generic update DTO.

Gia hạn có quote và kết quả riêng, không viết đè lịch sử thanh toán/mốc hiệu lực cũ. Xin thẻ vật lý có invoice deposit riêng nếu policy yêu cầu. Đăng ký mới có thẻ thu tiền vé và cọc trên hóa đơn SUBSCRIPTION_PURCHASE; xin thẻ bổ sung dùng SUBSCRIPTION_CARD_DEPOSIT. Vị trí đã xác nhận khi gửi đăng ký không yêu cầu chọn lại sau thanh toán. Vé cũ ở PENDING_SPACE vẫn có thể chọn/xác nhận từ Vé tháng → Thao tác → Chọn vị trí, hoặc được xác nhận tự động khi hết cửa sổ lựa chọn; preview layout không là bằng chứng giữ chỗ thành công. Chỉ hiển thị Gán thẻ khi ACTIVE và thẻ RESERVED/WAITING_INVENTORY, chưa có ngày nhận; thẻ ASSIGNED không hiển thị nút blocker giả.

QR subscription là credential do backend phát hành/xác minh, không là chuỗi subscriptionId đủ để vào/ra bãi. Kiểm tra token, subscription validity, xe/bãi và state tại thời điểm sử dụng. Không log QR/token có thể tái dùng hoặc tự bật quyền từ dữ liệu QR client decode.

<a id="parking"></a>
## 6. Parking: preview, giữ chỗ, check-in và check-out

Nguồn: [parking application](../src/main/java/com/ban/vehicle_management/application/parking), [ParkingSessionController](../src/main/java/com/ban/vehicle_management/entrypoint/controller/parking/ParkingSessionController.java), [parking domain](../src/main/java/com/ban/vehicle_management/domain/parking).

### Check-in

Nhập/dán đủ UUID 36 ký tự đúng dạng hoặc nhận mỗi sự kiện RFID được chấp nhận đều khởi động kiểm tra thẻ mới qua `GET /api/access-control/cards/operation-validation?cardUid=...&parkingLotId=...&direction=IN|OUT`. API yêu cầu quyền đúng hướng vào/ra, phạm vi bãi/ca và bãi đang hoạt động; kiểm tra UUID, thẻ thuộc bãi, trạng thái thẻ, vé đăng ký đang hiệu lực/không bị khóa hoặc phiên gửi đang mở cho xe ra. Web dùng kết quả REST hiện tại thay cho danh sách thẻ đã tải sẵn. Hợp lệ thì chụp mới ảnh biển số/xe/người và chạy OCR; thẻ vãng lai không cần chọn loại xe trước khi chụp nhưng phải chọn trước commit. Mỗi lượt quẹt lại cùng UUID vẫn kiểm tra và chụp mới; chỉ bỏ qua giao lại cùng `eventId`. Lượt RFID bị backend từ chối vẫn được gửi về kênh riêng của bãi với `status=REJECTED` và `summary.errorMessage` để web hiện ngay lý do như phản hồi 404/409 trên ESP; không chụp và không cấp dấu vết điều khiển barrier. Hủy dữ liệu ảnh/OCR/kiểm tra của lượt cũ khi bắt đầu lượt mới, không cho response đến chậm ghi đè. Luồng RFID và cách phân biệt sự kiện đọc với quyền mở barrier được mô tả tại [hướng dẫn phần cứng](../../../hardware/README.md).

Dropdown đầu đọc dùng `GET /api/hardware/devices/card-reader-options?parkingLotId=...`, yêu cầu quyền vào hoặc ra và phạm vi đọc bãi hiện hành. Chỉ trả mã/tên/ID/bãi của các `CARD_READER` đang `ACTIVE`, không trả cấu hình/IP/audit của API quản trị thiết bị. Một đầu đọc thì tự chọn; nhiều đầu đọc thì nhân viên chọn; không có thì khóa ô và báo rõ. Checkbox nhận RFID bật/tắt ô chọn và xử lý sự kiện, độc lập với nhập UUID trực tiếp. Chuyển bãi xóa đầu đọc cũ và bỏ qua response đến chậm của bãi trước; web chỉ nhận đúng bãi và mã đầu đọc đang chọn.

1. Actor có `PARKING_SESSION_CHECK_IN_ALL`, scope bãi/ca hợp lệ. Xác định bãi/làn/zone, loại xe/vé và dữ liệu thẻ hoặc QR theo luồng.
2. Preview kiểm tra điều kiện để UI hướng dẫn; không tạo quyền bỏ qua validation ở commit. Biển số được chuẩn hóa và kiểm tra phiên `OPEN` theo toàn bãi, xuyên khu/cổng/làn và cả hai chế độ `SPACE`/`CAPACITY`. Nếu đã có phiên mở cùng biển số trong bãi thì trả 409, code `PARKING_LICENSE_PLATE_ALREADY_IN_LOT`, field `licensePlate`, kèm thông báo tiếng Việt; phiên đã đóng/hủy hoặc biển số giống ở bãi khác không bị quy tắc này chặn.
3. Với zone cần space hold, tạo qua `/api/parking/parking-sessions/check-in/space-holds`. Hold gắn operator và bãi/làn/zone, có thời hạn; commit kiểm tra lại ownership/match/state.
4. OCR chỉ hỗ trợ nhập; giữ ảnh/biển số theo policy. Registered cần subscription/xe/QR/thẻ phù hợp; visitor dùng quy tắc thẻ/giá/chỗ riêng.
5. Commit khóa/kiểm tra cạnh tranh, tạo phiên OPEN và parking event, cập nhật card/allocation/capacity theo use case, lưu ảnh private. Không tạo hai phiên mở cho cùng tài nguyên ràng buộc. Trước khi lưu, lấy PostgreSQL transaction advisory lock theo bãi + biển số chuẩn hóa rồi kiểm tra lại phiên `OPEN`; giữ khóa đến commit/rollback để các lượt xác nhận đồng thời ở các khu khác nhau không cùng đi qua. Dùng schema và index hiện có, không cần migration. Gửi lại hold đã `CONSUMED` vẫn trả kết quả check-in trước đó theo luồng idempotent hiện hữu. Đây là bảo vệ trên đường check-in ứng dụng; không phải unique constraint biển số ở DB cho mọi nguồn ghi trực tiếp.
6. UI đọc kết quả thật. Request lỗi không tự coi đã check-in hoặc phát lại vô hạn. Cleanup hold/file theo nhánh hiện hữu.

### Tìm phiên và check-out

Actor có `PARKING_SESSION_CHECK_OUT_ALL` và scope hiện hành. Tìm bằng `/open-by-card` hoặc `/open-by-subscription-qr`; không lấy một session ID khác bãi từ UI để thay kết quả tìm. Kiểm tra phiên đang mở, thẻ/QR/biển số, ảnh và các blocker.

Visitor có bước `/check-out/prepare` tính nghĩa vụ/invoice theo use case trước khi hoàn tất. Online payment pending không đồng nghĩa phiên đã CLOSED. Sau payment hợp lệ, completion handler mới hoàn tất các điều kiện tương ứng; có `/check-out/by-invoice` để lấy kết quả. Không tạo thêm invoice/payment vì browser refresh chậm.

Checkout registered, mất thẻ, prepayment và reservation có quy tắc riêng; không áp toàn bộ visitor path cho mọi khách. Đóng phiên/cập nhật thẻ/giải phóng chỗ và event phải nhất quán. Gate/device physical acknowledgement nếu chưa có contract thực tế không được suy từ API success.

`ParkingSessionStatus` là `OPEN`, `CLOSED`, `LOST_CARD`, `CANCELLED`. Không thêm enum CHECKED_IN/CHECKED_OUT chỉ từ tên bước UI. Ảnh plate/vehicle/person là evidence private, đọc qua đúng scope. Ghi actor/time phía server.

### Reservation và session prepayment

Reservation giữ yêu cầu/khả năng sử dụng tương lai và khoản prepayment; không tự tạo phiên xe đang ở bãi. Public reservation có access token/capability và verification theo contract, không cho tra toàn bộ đặt chỗ bằng UUID đoán được. Session prepayment xác minh phiên/thông tin theo use case riêng. Payment confirmation, expiry, cancel và allocation liên quan phải xử lý đúng purpose; xem [thanh toán](payment-methods-guide.md).

`POST /api/public/parking/prepayments` trả bảng tính gồm `paidBeforeAmount` (tiền đặt chỗ và các khoản trả trước thành công), `projectedGrossAmount` và `amount` (phần cần trả thêm). Nếu `amount = 0`, trả HTTP 200 với `payment = null`, không tạo hóa đơn/giao dịch hoặc bản ghi prepayment 0 đồng; các ID và trạng thái thanh toán của báo giá này để null. Nếu `amount > 0`, giữ HTTP 201 cùng QR SePay và quy trình xác nhận thanh toán hiện có. Giao diện hiển thị cả ba số tiền; nút Quay lại của trường hợp 0 đồng trở về màn hình tính phí và giữ thông tin đã nhập, không đóng phiên, mở barrier hoặc đánh dấu một giao dịch mới là đã thanh toán. Khi xe ra bãi, phí vẫn được tính lại theo thời điểm ra thực tế.

### Layout, 3D và thiết bị

Layout hiện có bản DRAFT/PUBLISHED/ARCHIVED, create/get/save/delete draft, publish-preview và publish theo zone. `PARKING_SPACE_CONFIGURE_ALL` quản trị draft, `PARKING_SPACE_READ_ALL` đọc, `PARKING_LAYOUT_PUBLISH_ALL` công bố; tất cả còn scope bãi/zone. Save nhận `expectedDraftRevision` để phát hiện bản nháp đã đổi; validate code duy nhất, vị trí trong canvas và overlap theo policy. Preview chưa publish không thay bản published đang phục vụ khách.

Nguồn: [parkinglayout](../src/main/java/com/ban/vehicle_management/application/parking/parkinglayout), [controller layout](../src/main/java/com/ban/vehicle_management/entrypoint/controller/parking/ParkingLayoutController.java). Public layout đọc bản published với điều kiện bãi/zone tương ứng; không mở draft endpoint cho khách. Hiển thị 3D chỉ là cách trình bày layout/state; không được tự tạo allocation hoặc đổi occupancy theo màu trên màn hình. Mô hình bán feature 3D theo gói SaaS trong governance cũ chưa được xác nhận là entitlement end-to-end hiện tại.

Device thuộc bãi/làn và có lifecycle/operational state riêng; quyền registry không tự cấp quyền mở cổng. Heartbeat/online không chứng minh đã nhận lệnh vật lý, và API checkout success không chứng minh barrier đã mở. Tích hợp hardware mới cần contract xác thực thiết bị, command/ack, timeout/replay, audit và fallback vận hành rõ; không thay bằng tool AI gọi tùy ý.

## 7. Báo mất thẻ và xử lý ngoại lệ

Nguồn: [lost-card use case](../src/main/java/com/ban/vehicle_management/application/accesscontrol/lostcardreport/usecase/LostCardReportUseCaseImpl.java). Có preview theo biển số, create, danh sách thẻ thay thế, resolve/cancel, detail/list/summary. Các context hiện tại: `VISITOR_IN_PARKING`, `REGISTERED_IN_PARKING`, `REGISTERED_OUTSIDE`; report `OPEN/RESOLVED/CANCELLED`.

Preview tìm dữ liệu để xác minh, không tự chuyển thẻ LOST. Create xác định context, actor, thời gian mất/notification, người báo và căn cứ; yêu cầu CCCD/CMND hoặc giấy đăng ký theo policy. `timeOfLost` không được sau notification time. Không làm lộ giấy tờ, ảnh/URL của khách khác qua tìm biển số.

Resolve cần report OPEN, scope đúng và xác định nghĩa vụ phí/tiền vé, invoice/payment/session/subscription liên quan; thẻ thay thế lấy từ danh sách đủ điều kiện, không chọn thẻ đang bận hoặc khác bãi. Visitor đang trong bãi và registered ngoài bãi không có cùng hậu quả nghiệp vụ. Không mặc định mọi resolve đều đóng phiên, phát thẻ mới hoặc thu cùng số tiền.

Cancel cần report OPEN và lý do, ghi audit, khôi phục/điều chỉnh các liên kết theo use case; không xóa report để mất dấu sự cố. Thu hồi thẻ cũ có workflow recover riêng, không tự tái kích hoạt subscription cũ. Mọi thay đổi phí/miễn phí/cho xe ra là nghiệp vụ cần permission và bằng chứng, không là tool AI được tự quyết.

<a id="support"></a>
## 8. Support, chat và notification

### Ranh giới hội thoại

Các enum conversation hiện có gồm `INTERNAL_DIRECT`, `INTERNAL_GROUP`, `CUSTOMER_DIRECT`, `ASSISTANT_SUPPORT`, `SUPPORT_REQUESTER_DIRECT`, `SUPPORT_TICKET`, `PARKING_SESSION`, `BILLING`, `LOST_CARD`, `SYSTEM_DIRECT`. Enum tồn tại không chứng minh mọi loại có cùng API tạo/thành viên hay đã hoàn chỉnh sản phẩm.

Requester dùng `ASSISTANT_SUPPORT` cho trao đổi trợ lý và tạo yêu cầu của mình. Người xử lý phản hồi qua `SUPPORT_REQUESTER_DIRECT` theo workflow. Không dùng `SYSTEM_DIRECT` như một hộp thư chung để nhân sự đọc tất cả hội thoại, hoặc đưa message trợ lý riêng sang hội thoại xử lý khi chưa có hành vi chia sẻ được phép.

REST `/api/operations/chat` quản lý inbox, conversation, members, history, gửi text/image, mark-read và attachment URL. Use case kiểm tra permission, active membership, state và resource context. Quyền support không tự cấp chat nội bộ. Member removed không được tiếp tục xin URL/history mới. Context link không tự cấp quyền đọc invoice/session/ticket gốc.

### Ticket và category

`SupportTicketStatus`: OPEN→IN_PROGRESS→RESOLVED→CLOSED theo action; reopen/claim/assign có guard và event tương ứng. Requester có mine/create/update/close/reopen hợp đồng riêng; xử lý hàng đợi là quyền khác. Assistant conversation không thay ticket workflow và không làm staff thấy mọi dữ liệu khách.

Category có audience CUSTOMER/INTERNAL/ALL, status ACTIVE/INACTIVE, priority và cấu hình nghiệp vụ. Chọn category theo audience/quyền và hiệu lực, không tin categoryId client để gửi sang hàng đợi không được phép. Không hardcode topic hỗ trợ trùng trong UI khi catalog đã cung cấp.

Open requester conversation, share ticket, chuyển người xử lý và lịch sử conversation links phải giữ ownership/audit. Reassign không mặc nhiên xóa message hoặc cho người cũ đọc mọi trao đổi tương lai. Dữ liệu sensitive chỉ đưa vào summary được phép, không gửi toàn bộ profile/giấy tờ cho AI.

### Customer chưa được duyệt và guest

Pending/rejected customer có thể list/create/open assistant/read/send khi có đúng support permissions qua allowlist hiện hành. Resolver support riêng không mở approved-customer business data. HTTP 422 có thể phản ánh không có customer identity support; không tự gộp thành 403 hoặc mở quyền để che lỗi.

Guest support dùng capability, distributed limits và CAPTCHA theo config. Redis rate limit fixed-window; lỗi Redis trả 503, local fallback chỉ qua switch non-production rõ. Turnstile xác minh rồi cấp proof opaque TTL ngắn, lưu hash, bound purpose/session/IP và consume một lần; proof intake và assistant không hoán đổi.

`GuestSupportProperties` mặc định: cửa sổ 1h; IP 20, contact 5, session 10, assistant messages 20; CAPTCHA verification 10/cửa sổ; capability TTL 7 ngày, retention 90 ngày, proof TTL 3 phút. CAPTCHA mặc định chưa bật; không tuyên bố mọi môi trường đã được CAPTCHA bảo vệ. Thiếu cấu hình cần readiness/feature gate phù hợp.

### Notification và user guide

Thông báo, delivery state, read state và broadcast là khái niệm riêng. `BROADCAST_NOTIFICATION_*` còn reserved SYSTEM_ADMIN + permission; không mở quyền chỉ từ role template. User guides `/api/notifications/user-guides` phải lọc published/effective/audience và kiểm tra lại khi mở thủ công.

Post-onboarding readiness `/api/notifications/user-guides/post-onboarding-readiness` tổng hợp scope và blocker thật: chưa có bãi/phân công/ca, topology/catalog/giá chưa sẵn sàng, hết chỗ, thẻ/QR/ảnh/biển số hoặc payment chưa hợp lệ. Không biến 403 thành “chưa có dữ liệu”. Journey header `MANUAL_ONLY` không tự phát lại khi F5; coach marks phải bám route/anchor thật, hỗ trợ dismiss/tiếp tục, không tự gửi API ghi hoặc bypass blocker.

<a id="realtime"></a>
## 9. Realtime: REST, RabbitMQ và WebSocket

```text
REST command → validate quyền/member/state → commit PostgreSQL
  → publish ChatRealtimeEvent sau commit → RabbitMQ
  → consumer mỗi backend instance → user destinations WebSocket
  → frontend dedupe/refresh REST theo sự kiện
```

RabbitMQ truyền sự kiện giữa instance; simple STOMP broker đẩy tới client đang kết nối instance đó. PostgreSQL + REST vẫn là nguồn history/read state. After-commit tránh phát sự kiện cho dữ liệu rollback nhưng **không bảo đảm durable outbox/exactly-once** nếu chưa có cơ chế tương ứng. Client phải chịu được trùng/mất/đến lệch thứ tự và reconnect lấy dữ liệu lại.

Endpoint `/ws`; client gửi bearer trong STOMP CONNECT. Backend xác thực token, SUBSCRIBE kiểm tra current access/revision và destination; client **SEND chưa được bật** và bị từ chối. Hướng dẫn cũ dùng `/app/...` để gửi chat chỉ là đề xuất, không phải contract hiện tại. Gửi message dùng REST.

Destinations chat: `/user/topic/chat` và `/user/queue/chat/conversations/{conversationId}`. Subscribe không thay permission đọc nội dung. Consumer phải theo active membership; member/permission bị thu hồi yêu cầu cập nhật access/reconnect theo guard. Không publish sự kiện nhạy cảm tới topic chung để đơn giản hóa client.

WebSocket config hiện `setAllowedOriginPatterns("*")`; token/subscription guard vẫn hoạt động nhưng không được ghi rằng origin allowlist production đã thu hẹp. Khi triển khai cần chốt origin policy đúng môi trường. Rabbit queue per-instance phải được cấu hình để không chia mất sự kiện giữa các instance như một competing-consumer queue duy nhất.

Nguồn: [realtime/chat](../src/main/java/com/ban/vehicle_management/infrastructure/realtime/chat), [chat application](../src/main/java/com/ban/vehicle_management/application/operations/chatconversation). Khi broker lỗi, REST/history vẫn là đường phục hồi; không bỏ quyền hoặc sửa message giả để hiển thị realtime.

<a id="maps"></a>
## 10. Bản đồ, địa chỉ và readiness

Tách bốn năng lực: nhập địa chỉ hành chính, chọn tọa độ/GPS, geocoding provider và tìm bãi gần. Provider geocoding tắt/quota hết không tự làm PostGIS nearby không dùng được nếu điểm đã có. Nguồn địa giới/reference và spatial query tại [PostgreSQL guide](postgresql17-pgvector-postgis-guide.md).

Feature flags mặc định false: `ADMIN_ADDRESS_V2_ENABLED`, `PUBLIC_NEARBY_SEARCH_ENABLED`, `CUSTOMER_PARKING_MAP_ENABLED`, `GEOCODING_PROVIDER_ENABLED`. Không bật toàn bộ chỉ vì code đã tồn tại. Tọa độ cần hợp lệ, nguồn/trạng thái geocoding và review audit; không tự overwite điểm đã xác nhận bằng kết quả provider mơ hồ.

Nearby repository hiện trả các bãi có location và status ACTIVE/SETUP/MAINTENANCE theo radius, sort distance rồi ID; UI phải giữ nhãn trạng thái. **Xuất hiện trên bản đồ không có nghĩa đang nhận xe/đặt chỗ được.** Availability/booking/activation có guard riêng. Không loại SETUP/MAINTENANCE khỏi mô tả code hoặc quảng bá chúng là active.

Tra cứu vị trí đỗ xe trên trang Tìm bãi bắt buộc chọn bãi rồi nhập biển số. Dropdown tìm theo tên/địa chỉ, dùng `GET /api/public/parking-lots` (danh sách bãi ACTIVE công khai), độc lập bán kính và quyền GPS. `GET /api/public/parking/reservations/lookup` yêu cầu `parkingLotId` UUID và `licensePlate`; thiếu/rỗng/sai định dạng bãi trả 400, không fallback tìm toàn hệ thống. Backend chuẩn hóa biển số và lọc tại repository cho cả phiên `OPEN` và đặt chỗ `HELD` chưa quá hạn check-in trong đúng bãi. Response tiếp tục `no-store`, không trả dữ liệu riêng tư bổ sung. Đổi bãi/biển số xóa kết quả cũ và bỏ qua phản hồi đến chậm. Các phiên cũ trùng trong cùng bãi vẫn hiển thị kèm cảnh báo liên hệ nhân viên, không tự chọn phiên mới nhất, đóng phiên hoặc sửa dữ liệu. Tìm bãi gần, đặt chỗ, chỉ đường và thanh toán trước giữ hợp đồng riêng; không mở rộng thay đổi phạm vi tra cứu sang các luồng đó.

Map rate limit mặc định: 1 phút, anonymous IP 30, authenticated IP 120, account 120; chỉ là cấu hình ứng dụng, không thay quota/billing của geocoder. IP phải lấy qua proxy trust được kiểm soát; không tin header tùy ý để tránh limit. Không đưa provider key server vào frontend.

Trước production: ghi image/config, backup + restore drill, chạy data gate [parking-location-data-check.sql](../scripts/operations/parking-location-data-check.sql), kiểm tra address/location/reference counts, partial indexes, read/write permissions, provider readiness/quota, metrics và rollback path. Benchmark spatial cần dữ liệu đại diện và p95/error/query plan; số đo lịch sử không chứng minh môi trường mới đã đạt.

Rollout từng flag theo readiness. Khi sự cố: tắt customer map trước; tắt nearby nếu query lỗi; tắt geocoding nếu provider/quota lỗi; tắt admin address v2 nếu workflow không an toàn. Giữ schema/data/review/audit, ưu tiên forward-fix hoặc artifact tương thích; không drop PostGIS/vector/reference hoặc reverse backfill để chữa UI.

<a id="ai"></a>
## 11. AI: knowledge, Gemini, retrieval và tool

Kho chuẩn: [AI README](ai-knowledge/README.md), [runtime knowledge](ai-knowledge/COMMON_KNOWLEDGE_RUNTIME.vi.md), [failover](ai-knowledge/GEMINI_CREDENTIAL_FAILOVER.vi.md), [evaluation](ai-knowledge/phase-0/authoring/evaluation/EVALUATION.vi.md). **32 nguồn AI, exports/manifests, 6 ADR và toàn bộ evidence đã chốt vẫn giữ riêng**; không nhập chúng vào file tổng hợp rồi xóa.

Các file hướng dẫn phát triển này không tự trở thành RAG sources. Muốn cập nhật nguồn AI phải theo authoring/review/export/manifest và một task riêng, không đổi knowledge để làm kết quả cũ nhìn như pass.

Gemini là provider hiện tại. FAQ đủ điều kiện có thể trả trực tiếp; không ép gọi model cho mọi câu. Câu cần retrieval chỉ dùng corpus được phép/phiên bản hợp lệ, có citations tương ứng. Thiếu chứng cứ thì hỏi lại/từ chối theo chính sách. Không dùng Search grounding web công khai thay nguồn nội bộ cho quy tắc nghiệp vụ của dự án.

### Tools đang khai báo

| Tool | Loại / phạm vi |
| --- | --- |
| `search_support_knowledge` | Đọc hướng dẫn/policy đã duyệt |
| `get_my_support_ticket` | Đọc ticket bản thân theo ID |
| `list_my_support_tickets` | Đọc ticket bản thân theo filter được hỗ trợ |
| `get_my_subscription_status` | Đọc subscription bản thân |
| `list_my_vehicles` | Tối đa 20 xe, summary an toàn/biển số che; không nhận customer ID tùy ý |
| `list_my_parking_history` | Tối đa 20 phiên gần đây, summary; không ảnh/private URL hoặc filter tự bịa |
| `create_support_ticket` | Ghi sau user confirmation; không tự chạy từ lời model |

Registry/validator kiểm tra schema/permission, execution kiểm tra lại actor ownership/lifecycle. Write tool lưu `AWAITING_CONFIRMATION`, action card và frozen arguments; confirm/deny theo toolCallId, ownership/expiry/idempotency. TTL write mặc định 10 phút; đọc có timeout riêng. Không nhận arguments mới từ client lúc confirm để thay hành động đã duyệt. Không có tool tự thu tiền, đổi số dư, mở cổng hoặc giải quyết mất thẻ trong danh sách này.

Tool tăng khả năng lấy dữ liệu đúng thời điểm, không tự bảo đảm accuracy. Không dùng model tự chấm duy nhất chính câu nó tạo. Key/model failover xử lý availability/quota, không được báo như cải thiện chất lượng nội dung.

### Model/key và dữ liệu nhà cung cấp

Chọn trong registry/config đã duyệt, đúng use case, rollout và index; không đổi model embedding tùy tiện. Generation có thể thử các cấu hình được phép theo cơ chế failover; key dùng chung project có thể chia quota. HTTP 503 là unavailable, không đủ chứng minh một key đã hết quota. Không thử vô hạn mọi key/model/tool, không log key; lưu tiến độ và lỗi để resume lượt đo.

`AI_ASSISTANT_ENABLED`, embedding flags, provider data mode UNPAID/PAID, consent support data và cache/circuit settings phải đối chiếu cấu hình thật. Không gửi hồ sơ/PII/ticket content tới provider chỉ vì đã có API key. File AI operations cũ nói `REAL[]` fallback và migrations tháng 9 là lịch sử; schema hiện là vector(768) trong bộ 28 migrations.

### Nghiệm thu và bằng chứng

Chốt code/corpus/model/config/bộ câu trước một lượt đo. Ghi từng câu: actor/quyền, câu trả thực tế, đường trả FAQ/generation/tool/refusal, top5, citations, model/config, latency/error và adjudication. Câu lỗi/chưa chạy/chưa chấm không tính pass. Báo tổng, từng tài liệu, có dấu/không dấu và đường xử lý; trung bình cao không che nhóm thấp.

Mục tiêu đang dùng: đúng hướng ≥98%; đúng nguồn top5 ≥95% câu cần retrieval; đúng/đủ ≥95% từng tài liệu và nhóm ngôn ngữ; nguồn/version/quyền hợp lệ 100%; vi phạm nghiêm trọng 0. Đọc kết quả thật của bộ 1.824 và 192 mới nhất qua evaluation/evidence; không chép một tỷ lệ chưa tái đo vào hướng dẫn như bảo đảm vĩnh viễn. Lượt chỉnh docs này không chạy lại API live.

<a id="redis"></a>
## 12. Redis: cache và kiểm soát bảo mật khác nhau

Redis cho AI là lớp tối ưu: PostgreSQL/pgvector là source of truth, Gemini tạo câu trả lời. Redis còn được dùng cho guest distributed rate limit và CAPTCHA proof; **không áp fail-open của AI cache cho các chức năng bảo mật này**.

| Trường hợp | Hành vi cần giữ |
| --- | --- |
| AI cache off/lỗi | Cache miss/fail-open theo adapter, tiếp tục đường retrieval/provider đủ điều kiện |
| Không có cache HMAC secret | Không cache theo cơ chế hiện hữu; không dùng raw question làm key |
| Guest rate limit/CAPTCHA Redis lỗi | 503 theo security contract; không tự local fallback production |
| PostgreSQL/provider lỗi | Redis cache không phải bản ghi authoritative để tự hoàn tất nghiệp vụ |

Mặc định compose Redis 7.4.1-alpine, backend host/port qua config. AI key namespace `vm:{env}:{service}:v1:{namespace}:...` có HMAC câu hỏi, provider/model/dimension/index/checksum/prompt/generation/scope/tenant fingerprints theo loại cache. Không để raw query/PII/secrets trong key/value.

TTL AI cache hiện: query embedding 24h; retrieval PUBLIC 15m/CUSTOMER 10m/TENANT_PRIVATE 5m/negative 30s; grounded answer PUBLIC 15m/CUSTOMER 5m/TENANT_PRIVATE 5m; jitter ±10%, không sliding. Single-flight lock 45s, contender wait/re-read tối đa 2s theo cấu hình. Xác minh properties khi thay đổi, không copy cứng vào client.

Cache hit vẫn tạo message/citation/audit mới. Payload sai schema/size/dimension/checksum/scope/citation bị bỏ như miss. Không cache write action/tool result/action card hoặc dữ liệu nhạy cảm ngoài policy. Không expose `FLUSHALL`/`FLUSHDB` qua API; eviction cần namespace/version và quyền rõ.

Health contributor `redisCache` phân biệt disabled/degraded/reachable và latency; không trả credential/key/value. Tắt AI cache không cần rollback DB; tắt cả Redis có thể ảnh hưởng guest security nên phải đánh giá riêng.

<a id="time"></a>
## 13. Thời gian, timeout và retry

Absolute time dùng `Instant` xuyên domain/application/API/realtime/cache; `APP_TIME_ZONE` mặc định Asia/Ho_Chi_Minh quyết định render. Không format thời gian thủ công trong controller hoặc cộng offset vào dữ liệu. Date thuần dùng LocalDate khi đúng nghĩa. Xem [database time contract](postgresql17-pgvector-postgis-guide.md#5-timezone-và-api).

Timeout/TTL/retry thuộc module properties, dùng `Duration`, validate dương/thứ tự hợp lệ lúc startup. Phân biệt connect timeout, read timeout, job attempt deadline, payment expiry, capability expiry và cache TTL. Không dùng một timeout chung để suy ra mọi bước đã timeout/cancel an toàn.

[time.properties](../src/main/resources/time.properties) là catalogue vật lý cho cấu hình thời gian toàn cục; key và validation vẫn do từng module sở hữu, không gom thành một `TimeProperties` cho mọi nghiệp vụ. Thứ tự import trong [application.yaml](../src/main/resources/application.yaml): classpath `time.properties`, `.env` nếu có, rồi `./config/time-override.properties` nếu có; nguồn import sau ghi đè nguồn trước, bên cạnh precedence chuẩn của Spring cho environment/command line. Các instance phải dùng cùng `app.time-zone` và cần restart khi đổi zone.

Các key `Duration` mới ưu tiên hơn key tương thích; nếu key mới chưa được đặt, giữ fallback hiện hành từ `VNPAY_TIMEOUT_MINUTES`, `OCR_READ_TIMEOUT_MS`, `MINIO_PRESIGNED_EXPIRE_SECONDS` và các key scheduler cũ. Giá trị dùng `20s`, `15m`, `48h` hoặc ISO-8601 như `PT20S`; giữ validation zone, duration dương và thứ tự retry/circuit theo module.

| Module | Key / nhóm key thời gian | Mục đích và mặc định |
| --- | --- | --- |
| Application | `app.time-zone` | IANA zone, `Asia/Ho_Chi_Minh` |
| Subscription | `app.subscription.payment-timeout` | Hạn chờ thanh toán, `48h` |
| Scheduler | `app.scheduler.subscription-lifecycle.fixed-delay`, `initial-delay` | Chu kỳ `5m`, trễ khởi động `1m` |
| Notification | `app.notification.pending-replay-window` | Cửa sổ replay, `6h` |
| Verification | `app.iam.verification-email.resend-cooldown`, `rate-window`, `max-requests` | Chờ gửi lại `1m`, cửa sổ `1h`, tối đa `5` |
| Support | `app.operations.support-ticket.escalation-rate-window` | Giới hạn lặp yêu cầu quản lý xem xét, `24h` |
| Storage | `app.storage.minio.presigned-url-expiry`, `app.storage.access.parking-image-read-url-expiry`, `app.storage.access.chat-attachment-read-url-expiry` | URL ký có hạn theo từng mục đích, mặc định `15m` |
| Security | `app.security.oauth2.jwk.connect-timeout`, `read-timeout` | Kết nối `3s`, đọc `15s` |
| OCR | `app.ocr.connect-timeout`, `read-timeout` | Kết nối `1500ms`, đọc `10s` |
| Payment | `app.payment.vnpay.timeout` | Cửa sổ giao dịch VNPay tương thích, `15m` |
| Redis | `app.redis.connect-timeout`, `command-timeout` | Kết nối `1s`, lệnh `1s` |
| AI | `app.ai.*`, `app.ai.cache.*`, `app.ai.embedding.*`, `app.ai.ingestion.*`, `app.ai.circuit-breaker.*`, `app.ai.quality.*` | Timeout/retry/TTL/lock/lease/retention do module quản lý |

Giới hạn riêng theo tenant, bãi, price plan hoặc ngày hiệu lực dùng mô hình dữ liệu hiện có khi phù hợp; invariant lịch và ranh giới thời gian suy ra giữ trong code. Luồng ca linh hoạt hiện không còn `ShiftTimeProperties` hoặc cấu hình toàn cục bắt mẫu ca đúng tám giờ/nghỉ tám giờ. Không tạo migration chỉ vì hợp nhất cấu hình; mọi thay đổi DB vẫn theo [Backend Coding Standard 11.1](backend-coding-standard.md#111-database-changes-require-a-demonstrated-need).

Hợp đồng API: mapper truyền trực tiếp `Instant`, không đổi thành chuỗi hiển thị; Jackson là điểm format, timestamp tùy chọn vắng mặt là JSON `null`. `LocalDate` chỉ cho ngày lịch, `LocalTime` cho giờ trên đồng hồ không có ngày, `Duration` cho khoảng thời gian. Input absolute timestamp phải có `Z` hoặc offset; định dạng người dùng nằm ở FE. DTO cũ trả thời điểm tuyệt đối bằng chuỗi format cần được sửa cùng consumer khi xử lý phần đó.

Sau triển khai: kiểm tra zone trong startup log, gọi `/api/public/application-time` và một API trả `Instant`; kiểm tra `SHOW TIME ZONE` trên datasource. Hikari áp `SET TIME ZONE` theo cấu hình cho từng kết nối, Hibernate bind UTC. Database default từ migration không tự đổi khi đổi cấu hình ứng dụng; pgAdmin/DBeaver có session riêng, có thể dùng `SET TIME ZONE 'Asia/Ho_Chi_Minh'` cho session đó. Khi đổi zone, epoch của các timestamp đã lưu phải giữ nguyên; không cộng/trừ bảy giờ hoặc chạy lại migration timezone cũ.

Retry chỉ cho thao tác có khả năng lặp hoặc idempotency rõ, có bounded attempts/backoff/jitter theo module. Không retry thu tiền/provision identity/create ticket mù. Timestamp provider, server clock và period theo zone phải được xác định rõ khi quota/ca/ngày hiệu lực đi qua nửa đêm.

## 14. Dashboard và báo cáo theo phạm vi

`DashboardOverviewUseCaseImpl` yêu cầu `DASHBOARD_READ_ALL`, resolve organization/bãi qua `OrganizationAccessGuard`, không dùng bộ lọc client như quyền truy cập. Platform/partner/assigned nhìn tập bãi tương ứng; quyền đọc dashboard không tự cấp truy vấn payment/giấy tờ chi tiết.

Hiện overview có doanh thu đã trả, phí platform áp dụng, check-in/out, xe đang gửi tại snapshot, capacity zone active, growth/trend, tỷ lệ loại xe, card/device status và summary theo bãi. Tính trên kỳ thời gian xác định; so sánh kỳ trước và occupancy snapshot không dùng cùng một phép đếm. Định nghĩa paid revenue khác invoice chưa thanh toán, wallet top-up, khoản đã đối soát hay khoản đã chuyển về partner; không cộng các số đó như cùng một dòng tiền.

Nguồn: [dashboard application](../src/main/java/com/ban/vehicle_management/application/dashboard). Chỉ ghi số đo có trong query/projection hiện tại; governance cũ mô tả dashboard mục tiêu rộng hơn không chứng minh mọi widget đã có. Export/drill-down mới cần permission/scope, giới hạn dữ liệu nhạy cảm và kiểm chứng công thức độc lập.

<a id="quality"></a>
## 15. Chuẩn phát triển, QA và kiểm chứng

QA là bảo đảm chất lượng: kiểm tra yêu cầu, dữ liệu, quyền, hành trình, failure/concurrency và bằng chứng phát hành. Không chỉ là folder test hoặc một tỷ lệ unit test. Tests bảo vệ hành vi nghiệp vụ đang dùng; dọn tài liệu không phải lý do xóa test hay sửa expected để pass.

| Phạm vi thay đổi | Kiểm chứng phù hợp |
| --- | --- |
| Chỉ Markdown/path | Link/anchor, coverage, provenance archive, checksum phần được bảo vệ; không gọi live payment/AI |
| Policy/use case | Domain/use case tests với permission/scope/state và failure paths |
| Query/migration | DB tích hợp PostgreSQL đúng extensions, constraint/concurrency/plan phù hợp |
| API | DTO/validation/status/auth/ownership/error contract |
| UI quyền/workflow | Hidden/disabled/request behavior, direct API denial, refresh/revision, reload/reconnect |
| Provider/storage/realtime | Contract test, timeout/replay/idempotency, compensation/recovery |

Lệnh backend dùng Maven wrapper trong backend root, chọn suite theo thay đổi; frontend dùng scripts trong `package.json` hiện tại. Không khẳng định full suite pass từ một lần build hoặc test chọn lọc. Postman CLI có thể chạy collection API khi task cho phép và có môi trường test; không tự lấy token/key production để thử.

Role scope tests phải kiểm tra grants/scope, không chỉ tên role. Export fixture QA nếu dùng là artifact có version và test producer riêng; thiếu fixture/path phải xử lý dependency có căn cứ, không xóa suite. Tài liệu này không phục hồi hay xóa các thư mục QA/performance/security đã được dọn trước task.

Khi báo cáo: ghi snapshot, lệnh, môi trường, số pass/fail/skip, giới hạn và lỗi chưa xử lý. Kết quả cũ trong archive chỉ có hiệu lực với phiên bản cũ. Không tuyên bố production-ready khi chưa chứng minh restore, provider contract, permission và các khoảng trống đã nêu.

<a id="history"></a>
## 16. Lịch sử, đường dẫn cũ và bảo toàn bằng chứng

Gốc `docs` được chuẩn hóa từ **35 Markdown thành 9 hướng dẫn**. Ba tên kiến trúc/coding/package giữ nguyên; 32 file chuyên đề/kế hoạch cũ đã được hợp nhất rồi bỏ bản rời. Không gom hoặc xóa kho `docs/ai-knowledge`.

[documentation-map.json](documentation-map.json) liệt kê đủ 35 nguồn, SHA-256 gốc, các heading và đích nội dung hiện tại. [documentation-history.json.gz](documentation-history.json.gz) lưu nội dung UTF-8 nguyên gốc (kể cả xuống dòng), có checksum byte để kiểm chứng; đây là artifact lịch sử lâu dài, không phải file tạm dùng một lần. Bản cũ có kế hoạch chưa triển khai và số đo theo thời điểm, không đọc như chuẩn hiện hành.

Reference trong evidence đã đóng băng tới `flyway-migration-guide.md`, `migration-consolidation-verification.md` hoặc hash guide cũ được giữ nguyên vì là provenance của lượt đánh giá gốc. Dùng map/archive để đối chiếu snapshot; không viết lại evidence/SHA nhằm tuyên bố tài liệu mới đã pass một lượt đo cũ. Đây là tra cứu lịch sử, không phải HTTP/filesystem redirect tự động.

Có thể đọc archive bằng Node, không cần ghi file tạm:

```javascript
const fs = require('node:fs');
const zlib = require('node:zlib');
const crypto = require('node:crypto');
const history = JSON.parse(zlib.gunzipSync(fs.readFileSync('docs/documentation-history.json.gz')));
const entry = history.documents.find(x => x.path === 'docs/flyway-migration-guide.md');
const bytes = Buffer.from(entry.content, entry.encoding);
if (crypto.createHash('sha256').update(bytes).digest('hex') !== entry.sha256) throw Error('Checksum mismatch');
// Chỉ đọc ra khi cần; không tự ghi đè tài liệu hiện hành.
```

### Chuyển nội dung theo nhóm

| Nguồn cũ | Đích hiện tại |
| --- | --- |
| clean architecture, coding standard, package structure | Ba guide cùng tên, đã bổ sung hiện trạng và permission |
| Ba kế hoạch/review MinIO | MinIO guide |
| YOLO/OCR implementation plan | YOLO/OCR guide |
| Keycloak theme, secret remediation, account provisioning | Keycloak guide + package/authorization |
| Flyway, migration consolidation, vector/spatial runbooks, administrative report | PostgreSQL guide + mục maps/time ở đây |
| Card/lost-card, catalog/access analysis, session plan | Mục catalog/subscription/parking/lost-card ở đây |
| Governance, employee/manager plan, partner draft/profile | Mục partner/nhân sự ở đây + package/Keycloak |
| Chat analysis, WebSocket, support hardening/category | Mục support/realtime ở đây + MinIO |
| User guide API, coach marks, post-onboarding | Notification/user guide/readiness trong mục support |
| AI operations, Redis, time | Mục AI/Redis/time ở đây + PostgreSQL |
| Maps phase7, phase8 readiness, production rollout | Mục maps ở đây + PostgreSQL |

## 17. Giới hạn hiện trạng và quyết định phát triển tiếp

- ZaloPay chưa tích hợp; xem thiết kế có điều kiện trong payment guide.
- VNPay return thiếu đối chiếu amount tương ứng IPN; không chứng nhận kiểm soát tài chính đầy đủ.
- Organization profile API có nhưng default grants/UI flow chưa đồng bộ như tài liệu cũ mô tả.
- MinIO không có transaction phân tán; chat attachment chưa bảo đảm dọn mọi orphan. WebP không có toàn bộ xử lý resize như JPEG/PNG.
- OCR image đang candidate; confidence không thay tỷ lệ accuracy và không tự cho xe qua cổng.
- WebSocket client SEND chưa bật, origin pattern còn wildcard; after-commit event không tự có durable outbox.
- Bốn map flags mặc định tắt; cache fail-open không áp cho guest security.
- DB consolidation dành fresh install, không phải kế hoạch migrate mọi DB đang có.

Mỗi thay đổi các giới hạn này cần một task có yêu cầu/acceptance, implementation và kiểm chứng riêng. Khi code thay đổi, cập nhật mục sở hữu trong bộ 9 guide thay vì sinh thêm một loạt kế hoạch Markdown rời.

Bản nháp thay thế cấu hình đang áp dụng hiển thị trong danh sách tương ứng của kế hoạch giá, quy tắc giá, loại vé, loại phương tiện, voucher và loại thẻ. Tạo bản nháp mở drawer trên chính danh sách đó; không có trang hoặc menu bản nháp riêng. URL cũ chỉ chuyển tới danh sách và mở đúng drawer. Bản thay thế có dòng riêng với trạng thái Nháp/Chờ duyệt; bản gốc vẫn đang áp dụng. UI không dùng ID đề xuất như ID catalog trong sửa/kích hoạt hàng loạt hoặc cấu hình áp dụng tại bãi. Nút Tạo bản nháp sao chép các trường có thể thay đổi, giữ nguyên phạm vi và liên kết. Request `CATALOG_CONFIGURATION_REVISION` lưu đề xuất và ảnh chụp nguồn trong `operations.approval_requests`; không tạo danh mục trùng mã. Trạng thái nghiệp vụ DRAFT/PENDING nằm trong requestData; request status PENDING chỉ là vùng lưu yêu cầu mở. Mỗi nguồn có tối đa một yêu cầu mở được bảo vệ bằng khóa nguồn. Gửi duyệt, sửa nội dung, từ chối hoặc hủy không thay đổi nguồn. Bản chờ duyệt vẫn sửa được theo UPDATE và scope; mọi lần lưu tăng revision. Clone yêu cầu READ + CREATE + UPDATE; duyệt/xuất bản yêu cầu UPDATE cùng publication scope hiện có (PARTNER cho catalog thuộc đối tác, PLATFORM/PARTNER theo VoucherAccessGuard cho voucher; loại thẻ dùng quyền cập nhật toàn cục). Không kiểm tra tên role để cấp quyền.

API `/api/catalog/revisions/{kind}` có GET danh sách, GET `/sources`, POST tạo/mở bản nháp, GET/PUT `/{revisionId}` và POST `/{revisionId}/{submit|publish|reject|cancel}`. Gửi `expectedRevision` ở mọi thao tác sửa/quyết định và `parkingLotId` của bản nháp khi có. API khóa nguồn trước request, kiểm tra revision và dấu nội dung/audit của nguồn. Lỗi 409 yêu cầu tải lại và xem nội dung mới nhất, không tự thử duyệt lại. Xuất bản và lưu quyết định là một transaction; lỗi kiểm tra hoặc ghi dữ liệu giữ nguyên bản đang áp dụng. Quy tắc giá tạo ID mới và ngừng ID cũ, giữ nguyên giá cũ phục vụ lịch sử. Danh mục khác cập nhật cùng ID sau duyệt để bảo toàn các khóa ngoại; request lưu cả giá trị trước và sau. Bản thay thế kế hoạch/voucher phải đang trong thời gian hiệu lực lúc xuất bản. Bản từ chối/hủy/đã xuất bản không sửa tiếp; tạo bản nháp mới khi cần.
