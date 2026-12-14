# Keycloak, xác thực và vòng đời tài khoản

Cập nhật **06/12/2026** theo source/cấu hình. Hợp nhất phân tích theme, secret remediation và cấp tài khoản cũ. Quyền chuẩn tại [package và permission](package-structure.md#authorization); onboarding tại [nghiệp vụ](project-business-and-operations-guide.md#partner).

## 1. Trách nhiệm của Keycloak và backend

Keycloak quản lý identity, đăng nhập OIDC, mật khẩu, verification/action email và identity provider qua adapter. Backend quản lý account nghiệp vụ, role-permission grants, trạng thái, organization/membership, customer/employee và scope tài nguyên. Đăng nhập thành công không đồng nghĩa đã được phê duyệt hoặc được vận hành bãi.

API dùng Spring Security OAuth2 Resource Server, JWT bearer và stateless session. `SecurityConfig`, `JwtAuthenticationConverter`, `CurrentAccountSecurityAdapter`, `CurrentAccountAccess` và application guard tạo ranh giới thực thi. Không đọc role claim để bỏ DB/effective access.

Nguồn: [security](../src/main/java/com/ban/vehicle_management/infrastructure/security), [IAM application](../src/main/java/com/ban/vehicle_management/application/iam), [application.yaml](../src/main/resources/application.yaml), [compose](../docker-compose.keycloak.yml).

## 2. JWT và client

| Mục | Mặc định / hành vi source |
| --- | --- |
| Issuer | `http://localhost:8081/realms/vehicle-management` |
| API audience | `vehicle-management-api` |
| Accepted authorized party | `vehicle-management-frontend` |
| Realm | `vehicle-management` |
| Frontend client | `vehicle-management-frontend` |
| Admin service client | `vehicle-management-admin-service` |
| Action redirect | Frontend `/login` theo cấu hình |

`JwtAudienceValidator` hiện chấp nhận audience khớp **hoặc** authorized party được cấu hình; không mô tả rằng cả hai luôn bắt buộc đồng thời. Issuer/chữ ký/thời hạn vẫn theo decoder/validator. Sai issuer/JWKS phải sửa đúng môi trường, không tắt validation.

CORS dùng origins cấu hình, không thay authorization. Public endpoints khai báo trong `SecurityConfig` vẫn có guard/token/CAPTCHA/rate limit tùy use case. Không mở toàn bộ `/api/**` để sửa lỗi đăng nhập. Không đưa admin client secret/service-account token vào browser. Redirect/logout origins phải khớp môi trường.

## 3. Deployment và theme

`.env.example` ghi `quay.io/keycloak/keycloak:26.6.1`, DB Keycloak `postgres:16-alpine`; compose lấy qua `KEYCLOAK_IMAGE`, `KEYCLOAK_DB_IMAGE`. DB identity riêng này khác PostgreSQL 17 PostGIS/pgvector của ứng dụng.

Compose chạy `start-dev --import-realm`, tắt cache theme/template để phát triển. Mount từ frontend sibling:

- [keycloak/themes](../../../vehicle-management-frontend/vehicle_management_react/keycloak/themes) → `/opt/keycloak/themes`.
- [keycloak/bootstrap/realm-template.json](../../../vehicle-management-frontend/vehicle_management_react/keycloak/bootstrap/realm-template.json) → `/opt/keycloak/data/import/vehicle-management-realm.json`.

Không tạo backend `keycloak/` mới từ đường dẫn runbook cũ. Kiểm tra theme realm đang chọn và template đúng phiên bản trước khi sửa. Import startup không phải công cụ đồng bộ mọi thay đổi vào realm đã tồn tại.

Production cần image/config được chốt, `start`, TLS/hostname và proxy tin cậy; compose dev không chứng minh topology production. Theo [hostname](https://www.keycloak.org/server/hostname) và [reverse proxy chính thức](https://www.keycloak.org/server/reverseproxy), chỉ tin forwarded headers từ proxy kiểm soát; issuer public phải nhất quán URL token.

Theme giữ form action/method, hidden fields, lỗi và required actions. Kiểm tra login, register nếu bật, forgot password, verify email, update password, action hết hạn, social/broker, logout; có i18n, keyboard/focus và lỗi đọc được. Không thay OIDC bằng gọi password endpoint thủ công chỉ để đồng nhất UI. Tham khảo [theme development](https://www.keycloak.org/docs/latest/server_development/#_themes).

<a id="provisioning"></a>
## 4. Provisioning và scope target

| API | Permission / điều kiện |
| --- | --- |
| `POST /api/iam/accounts/provisioned` | `ACCOUNT_CREATE_ALL`; target role/scope hợp lệ, tạo hồ sơ/membership theo use case |
| `GET /api/iam/accounts/provisioned` | `ACCOUNT_READ_ALL`; lọc target đúng phạm vi |
| `GET /api/iam/accounts/provisioned/{accountId}` | Cùng quyền đọc, kiểm tra theo ID |
| `PATCH .../{accountId}/status` | `ACCOUNT_UPDATE_ALL`; target/lifecycle hợp lệ |
| `PATCH .../{accountId}/role` | `ACCOUNT_UPDATE_ALL`; kiểm tra role hiện tại và role đích |

Platform quản lý SYSTEM_ADMIN/PARTNER_ADMIN/CUSTOMER, đọc manager; partner quản lý manager/employee cùng đơn vị; manager quản lý employee trong bãi được giao. Đây là quy tắc target đang có, không phải quyền chọn role tùy ý. Không đổi qua lại customer/nội bộ tùy tiện.

Account mới còn cần hồ sơ, approval, status, membership và phân công. Partner phân công/điều chuyển nhân sự giữa bãi cùng đơn vị; manager xếp ca cho employee đã thuộc bãi quản lý. `ORGANIZATION_ACCESS_REQUIRED` phản ánh thiếu điều kiện tổ chức/phân công, không phải mật khẩu sai.

## 5. Vòng đời và đồng bộ identity

Identity subject và account ID nghiệp vụ khác nhau. Đồng bộ qua use case/adapter; không ghép account chỉ theo email client gửi. Email/password/enable/disable/delete đi qua identity provider port, không sửa SQL vào DB Keycloak.

Keycloak HTTP và PostgreSQL ứng dụng không chung transaction ACID. DB rollback không tự hoàn tác user đã tạo ngoài provider. Phải hiểu retry/compensation từng use case; không retry create identity mù để tạo account trùng. Ghi correlation/state để đối chiếu, không log token/password.

Account deletion có lifecycle/filter và external cleanup processor. Xóa user thủ công trong console không thay quy trình này vì có thể bỏ dữ liệu phụ thuộc, storage cleanup và audit. Token còn hạn không bảo đảm quyền cũ tiếp tục hiệu lực.

Approval customer và active/inactive riêng biệt. Pending/rejected chỉ dùng permission support allowlist. Đổi quyền/lifecycle phát tín hiệu sau commit; frontend refresh current-access thay vì tự suy trạng thái.

## 6. Hồ sơ và avatar

`/api/people/user-profiles` trả hồ sơ đầy đủ yêu cầu thêm scope platform; nhân sự dùng customer/employee endpoints giới hạn. API bản thân kiểm tra ownership. Quyền đọc/duyệt avatar tách khỏi quyền hồ sơ và vẫn theo scope. Không cấp đọc toàn bộ hồ sơ chỉ để sửa lỗi avatar 403. Xem [MinIO](minio-guide.md).

## 7. Secret và sự cố credential

Admin service secret, bootstrap password, DB password và social secret cấp qua môi trường/secret store. Không ghi giá trị vào Markdown, realm export công khai, command history, screenshot/log/fixture. Realm template giữ placeholder theo cơ chế cấu hình.

Khi lộ credential: xác định môi trường bị ảnh hưởng, rotate ở provider, cập nhật secret store/deployment, kiểm tra identity flow, thu hồi session/token theo khả năng và ghi audit. Xóa chuỗi trong file không thu hồi credential đã lộ.

Rewrite Git history, force-push, xóa realm/user, rotate production/revoke diện rộng là thao tác riêng cần kế hoạch và phê duyệt đúng phạm vi; không thực hiện từ task docs. Secret scan dùng báo cáo redacted; không allowlist credential thật để vượt scan.

## 8. Chẩn đoán

| Triệu chứng | Kiểm tra |
| --- | --- |
| 401 API | Issuer/JWKS, expiry, audience/azp, bearer, clock/realm |
| 403 nghiệp vụ | Effective permission, lifecycle, membership, bãi/ca/ownership |
| Provisioning lỗi | Service-account privileges, identity tồn tại, timeout/compensation |
| Action redirect sai | Hostname public, client redirect URI, backend action URL |
| Theme không đổi | Sibling mount, realm theme, image version/cache |
| Login được, thiếu sidebar | Current-access, approval/grants/phân công |

## 9. Kiểm chứng và khôi phục

Kiểm tra JWT hợp lệ/sai issuer/sai audience hoặc party/hết hạn; account khóa/xóa/pending/rejected; grant/revoke với token còn hạn; custom role cùng permission; cross-partner và provisioning target sai. Provider timeout/DB rollback sau provider call phải có kiểm chứng phục hồi.

Backup gồm Keycloak DB, realm/theme/config và secret references; ứng dụng DB backup riêng theo mốc phù hợp. Không xóa volume để cập nhật theme hoặc xử lý import.
