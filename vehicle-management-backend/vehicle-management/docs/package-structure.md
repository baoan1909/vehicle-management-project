# Package Structure, vai trò và phân quyền

Cập nhật **06/12/2026** theo source và 28 Flyway migrations hiện hành. File này quy định nơi đặt code, ownership của module và cách áp dụng quyền. Đọc cùng [kiến trúc](clean-architecture-guide.md) và [coding standard](backend-coding-standard.md).

## 1. Hướng tổ chức

Schema nghiệp vụ → feature → layer. Dùng `accesscontrol` cho schema SQL `access_control`. Không tạo lại module cũ tên mơ hồ như `user`, `ticket`, `cardswipe`, `parkingfee`, `authorization` thay cho owner hiện hành. Bảng phụ như role permissions, account status history, shift assignments thuộc feature sở hữu, không mặc nhiên thành module cấp cao.

Nguồn schema chuẩn là [Flyway](../src/main/resources/db/migration), không phải file dump SQL cũ. Thư mục Java thực tế là [com.ban.vehicle_management](../src/main/java/com/ban/vehicle_management).

## 2. Cây package và trách nhiệm

```text
src/main/java/com/ban/vehicle_management
├── entrypoint
│   ├── controller/<schema>
│   ├── dto/<schema>/<feature>/{request,response}
│   ├── converter
│   ├── message
│   └── policy
├── application
│   ├── <schema>/<feature>/{mapper,model,port/in,port/out,usecase}
│   ├── <schema>/<feature>/{authorization,service,config} (khi cần)
│   └── {storage,dashboard,system,dev}
├── domain
│   ├── <schema>/<feature>/{model,policy,service}
│   └── {common,shared}
├── infrastructure
│   ├── persistence/database/{entity,repository,specification}/<schema>
│   ├── persistence/adapter/<schema>
│   ├── mapper/<schema>
│   ├── security
│   ├── storage
│   ├── payment/{sepay,vnpay}
│   ├── ocr
│   ├── ai
│   ├── cache
│   ├── realtime
│   └── {config,health,location,mail,observability,qrcode,reference,scheduler}
└── shared
    ├── enumeration/<schema>
    └── {advice,exception,time,transaction,utils}
```

Đây là cây trách nhiệm rút gọn, không yêu cầu tạo mọi thư mục cho mọi feature. `storage`, `dashboard`, `system`, `dev`, `common` là module hỗ trợ; không bắt buộc có SQL schema cùng tên. Test theo feature/layer gần code, thêm test architecture/migration/tích hợp khi cần.

| Schema / package | Feature và dữ liệu sở hữu |
| --- | --- |
| `iam` | Account, role, permission/module, organization, membership, phân công bãi, current access và lifecycle |
| `people` | Hồ sơ, customer, employee, xe khách, avatar/duyệt ảnh |
| `catalog` | Loại xe/vé/thẻ, price plan/rule, ngày lễ; catalog partner và phục vụ tại bãi |
| `access_control` → `accesscontrol` | Thẻ, subscription/renewal, QR vé, báo mất thẻ |
| `parking` | Bãi, zone/space/lane, layout, reservation, check-in hold, phiên/event, prepayment và OCR input port |
| `billing` | Invoice, payment, ví/ledger, quota SePay, tài chính và đối soát |
| `operations` | Ca/phân công ca, approval, support category/ticket, hội thoại/tin nhắn/attachment |
| `hardware` | Device và trạng thái thiết bị gắn bãi/làn |
| `notification` | Notification, kênh gửi, user guide, readiness và audience |
| `audit` | Audit log và truy vấn kiểm toán |
| `reference` | Địa giới hiện hành/legacy và ánh xạ tham chiếu |
| `ai` | Knowledge/version/chunk/index, Gemini configuration, retrieval, hội thoại AI, tool/action/audit |

## 3. Quy tắc đặt file

- Controller chỉ HTTP endpoint; transport converter/policy không trở thành nơi giấu nghiệp vụ.
- Request/response ở `entrypoint.dto`; nhiều filter dùng `XxxFilterRequest`, không đặt DTO dưới controller.
- Input/output ports thuộc application; `XxxUseCaseImpl` triển khai input port; command/result có mục đích rõ.
- Domain model/policy không nhập JPA repository, MinIO, HTTP client hoặc security context framework.
- API mapper và persistence mapper dùng MapStruct; JPA entity chỉ ở infrastructure.
- SQL cố định ở Spring Data repository interface; adapter phối hợp repository và mapping. Specification chỉ dùng khi thực sự cần filter động.
- Enum ở `shared.enumeration.<schema>`. Không dùng shared làm kho chứa business service.
- `package-info.java` dành cho JavaDoc/annotation cấp package; không tạo hàng loạt file rỗng.

<a id="authorization"></a>
## 4. Permission là điều kiện thực thi

Quyết định truy cập gồm **xác thực + effective action permission + lifecycle + scope/ownership + trạng thái tài nguyên**. Role là gói cấp quyền và ngữ cảnh tổ chức; tên role không thay các điều kiện này.

Nguồn cấp quyền: `iam.roles`, `iam.permissions`, `iam.role_permissions`, `iam.accounts`. Không tự tạo `account_permissions`/cơ chế override khi chưa chốt thay đổi schema. Quyền lấy qua `CurrentAccountPortIn`/`CurrentAccountAccess`; JWT role claim và localStorage không phải căn cứ đầy đủ.

```java
@PreAuthorize("@permissionAuthorizer.hasPermission('PARKING_SESSION_CHECK_IN_ALL')")
```

Use case/guard vẫn phải kiểm tra quyền khi được gọi từ đường khác và authorize đúng resource. Không thêm `hasRole(...)`, `roleCode.equals(...)` để giới hạn một thao tác mới. Public/own endpoint có hợp đồng riêng; `isAuthenticated()` không cấp quyền đọc người khác.

`READ_ALL` không tự bỏ scope bãi/partner. Không dùng suffix `_OWN`/`_ALL` như thuật toán tự sinh quyền. Action và scope permission độc lập: có scope thiếu action hoặc có action thiếu scope phù hợp đều chưa đủ.

## 5. Sáu role seed hiện tại

Nguồn: [security reference seed](../src/main/resources/db/migration/V20261203161400__seed_security_reference_data.sql). Bảng là trách nhiệm mặc định, không cấp permission ngoài grants thực tế.

| Role | Trách nhiệm / phạm vi | Điều kiện cần nhớ |
| --- | --- | --- |
| `SYSTEM_ADMIN` | Quản trị nền tảng; platform | Vẫn cần permission; không mặc nhiên có mọi thao tác nhân sự/vận hành |
| `PARTNER_ADMIN` | Tổ chức, catalog chung, bãi, phân công nhân sự cùng đơn vị | Membership/organization hợp lệ; không nhìn partner khác |
| `PARKING_MANAGER` | Bãi được giao và nhân viên trong phạm vi | Không tự điều chuyển nhân sự giữa bãi |
| `EMPLOYEE` | Nghiệp vụ được cấp, bãi/ca được giao | Phân công và ca mở hợp lệ cho nghiệp vụ có scope shift |
| `CUSTOMER` | Hồ sơ, xe, vé, ví, phiên và hỗ trợ bản thân | Approval/customer/account lifecycle lọc effective permissions |
| `GUEST` | Role seed ngữ cảnh khách vãng lai/công khai | Anonymous HTTP vẫn theo public endpoint; không tự lấy grants row GUEST để chạy nghiệp vụ |

Role tùy chỉnh phải hoạt động theo cùng action permission và scope; không chặn chỉ vì không có tên một trong sáu role. Role template không thay kiểm tra target khi provisioning/phê duyệt.

## 6. Scope tổ chức, bãi, ca và ownership

| Scope / điều kiện | Ý nghĩa |
| --- | --- |
| `PARKING_SCOPE_PLATFORM` | Phạm vi nền tảng trong guard cho phép; không tự cấp action |
| `PARKING_SCOPE_PARTNER` | Organization từ membership hiệu lực; tài nguyên cùng đơn vị |
| `PARKING_SCOPE_ASSIGNED` | Bãi được phân công còn hiệu lực và đủ điều kiện |
| `PARKING_SCOPE_SHIFT` | Giao bãi được phân công với ca đang mở hợp lệ cho nghiệp vụ yêu cầu ca |
| Ownership | Account/customer/member từ server; không tin owner ID client |

Organization đình chỉ, membership/phân công hết hiệu lực, bãi không vận hành hoặc ca quá giờ có thể làm thao tác không hợp lệ. Check-in/out/thanh toán recheck khi ghi. Không dùng snapshot frontend hoặc preview cũ thay guard.

Cấp tài khoản hiện tại: platform quản lý target SYSTEM_ADMIN/PARTNER_ADMIN/CUSTOMER; partner quản lý manager/employee cùng đơn vị; manager quản lý employee trong bãi thuộc phạm vi. Platform đọc manager không đồng nghĩa sửa manager. Đổi role authorize target hiện tại và role đích; không đổi xuyên nhóm nội bộ/customer tùy tiện. Chi tiết tại [Keycloak](keycloak-guide.md#provisioning).

## 7. Effective access và giao diện

Frontend dùng current-access có `accessRevision`, permission và trạng thái backend xác định. Sidebar/tab/button phụ thuộc capability, không suy từ label role. Thiếu permission thì không phát request phụ trái quyền. Có permission nhưng thiếu dữ liệu/trạng thái thì disable và giải thích blocker.

Refresh access sau phê duyệt, đổi quyền, membership, phân công/lifecycle. Realtime chỉ là tín hiệu; REST là nguồn có thẩm quyền. Response cũ không ghi đè revision mới. Backend recheck dù UI đã ẩn nút hoặc xác nhận bước trước.

Customer pending/rejected dùng được **permission hỗ trợ được allowlist rõ**, không mở business/private khác. Không dựng profile giả để vượt lỗi customer identity.

## 8. Ngoại lệ hiện hữu và hướng mở rộng

Runtime vẫn có điều kiện role trong lifecycle/policy quản trị. Ngoại lệ: `BROADCAST_NOTIFICATION_*` chỉ hiệu lực cho SYSTEM_ADMIN và vẫn cần permission. Không tuyên bố code đã bỏ toàn bộ role checks và không tự gỡ ngoại lệ khi cập nhật docs.

Phát triển mới dùng permission/capability/scope. Thay ngoại lệ cũ cần chốt nghiệp vụ và cập nhật guard/seed/UI/tests riêng; không thêm tên role vào nhiều controller. Ba permission `ORGANIZATION_PROFILE_READ_OWN`, `ORGANIZATION_PROFILE_UPDATE_REQUEST_OWN`, `ORGANIZATION_PROFILE_REVIEW_ALL` có trong catalog nhưng **chưa gán default seed roles hiện tại**; endpoint tồn tại không có nghĩa partner có sẵn UI flow.

## 9. Kiểm chứng khi đổi quyền

Kiểm tra cùng permission trên role mặc định/custom role; thiếu action/scope, khác organization, bãi chưa phân công/hết hạn, ca chưa mở/quá giờ, customer chưa duyệt, ownership sai và API trực tiếp. List/detail/write phải thống nhất scope.

Suite hiện có để chọn theo phạm vi: `RoleScopeAuditTest`, `ProvisionedAccountUseCaseImplTest`, `ParkingLotAssignmentUseCaseImplTest`, `ShiftUseCaseImplTest`, `AvatarModerationUseCaseImplTest`, guard/use case tests và frontend permission behavior. Không sửa expected hoặc xóa test để che lỗi quyền.
