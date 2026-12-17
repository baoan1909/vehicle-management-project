# CoParking

CoParking là hệ thống quản lý bãi xe thông minh theo mô hình SaaS. Hệ thống giúp nhiều đơn vị vận hành bãi xe sử dụng chung một nền tảng, với dữ liệu và quyền thao tác được kiểm soát theo tổ chức, bãi xe và phạm vi được giao. Khách hàng có thể tra cứu bãi, đặt chỗ và theo dõi dịch vụ gửi xe trên website.

**Bản chạy thử, demo và nghiệm thu** · [CoParking staging](https://coparking.banhubtech.id.vn/)

## 1. Chức năng chính
| ----------------------------- | --- -----------------------------------------------------------------------------------------------------------------------------------------------|
|           Người dùng          |                                                              Chức năng                                                                             |
| ----------------------------- | --- -----------------------------------------------------------------------------------------------------------------------------------------------|
| Khách hàng                    | Tra cứu bãi xe trên bản đồ, xem thông tin và giá, đặt chỗ, quản lý phương tiện, đăng ký hoặc gia hạn vé, theo dõi giao dịch và gửi yêu cầu hỗ trợ. |
| Quản trị hệ thống             | Quản lý tài khoản và quyền cấp nền tảng, xử lý hồ sơ đối tác, quản lý danh mục dùng chung và theo dõi hoạt động hệ thống.                          |
| Chủ bãi xe / quản trị đối tác | Quản lý các bãi thuộc tổ chức, thiết lập cơ cấu bãi và giá dịch vụ, phân công nhân sự và theo dõi báo cáo theo phạm vi được cấp.                   |
| Quản lý bãi xe                | Theo dõi phiên gửi xe, thẻ, chỗ đỗ, ca làm và tình hình vận hành tại các bãi được phân công.                                                       |
| Nhân viên bãi xe              | Ghi nhận xe vào và ra, đối chiếu thông tin thẻ hoặc vé, xử lý thu phí và tình huống phát sinh theo quyền được giao.                                |
| ----------------------------- | --- -----------------------------------------------------------------------------------------------------------------------------------------------|
Màn hình vận hành hỗ trợ nhập nội dung mã QR bằng cách dán hoặc tải ảnh QR lên. Dịch vụ OCR hỗ trợ đọc biển số từ ảnh khi được cấu hình. Mẫu phần cứng RFID được dùng để thử nghiệm riêng với đầu đọc RC522 và mô hình thanh chắn. Trợ lý AI và các phương thức thanh toán trực tuyến được sử dụng khi môi trường đã có cấu hình tương ứng.

## 2. Kiến trúc và công nghệ

- **Frontend** dùng React, TypeScript và Vite. Bản đồ dùng Leaflet với lớp nền OpenStreetMap theo cấu hình.
- **Backend** dùng Java 21, Spring Boot, Spring Security và Spring Data JPA. Mã nguồn tổ chức theo Clean Architecture với `entrypoint` nhận yêu cầu, `application` điều phối use case, `domain` chứa quy tắc nghiệp vụ và `infrastructure` hiện thực các kết nối bên ngoài.
- **Xác thực** dùng Keycloak qua OpenID Connect. Backend xác thực JWT do Keycloak phát hành và kiểm tra quyền nghiệp vụ, tổ chức và phạm vi bãi trước khi thực hiện thao tác.
- **Dữ liệu** dùng PostgreSQL 17, PostGIS cho dữ liệu không gian, pgvector cho tìm kiếm theo véc-tơ và Flyway để quản lý thay đổi lược đồ. Redis phục vụ bộ nhớ đệm, RabbitMQ xử lý thông điệp và MinIO lưu tệp theo cấu hình.
- **Triển khai** dùng Docker, Nginx, GitHub Actions và Vercel. Sơ đồ môi trường staging nằm ở [mục triển khai](#6-triển-khai-staging).

## 3. Chuẩn bị môi trường local

Cài Git, JDK 21, Node.js 22 kèm npm và Docker có lệnh `docker compose`. Trên Windows có thể dùng Docker Desktop ở chế độ Linux containers. Maven Wrapper có sẵn trong mã nguồn. Các lệnh dưới đây dùng PowerShell trên Windows.

```powershell
git clone https://github.com/baoan1909/vehicle-management-project.git
Set-Location vehicle-management-project

git --version
java -version
node --version
npm --version
docker compose version
```

### 3.1. Cấu hình backend và dịch vụ phụ thuộc

Từ thư mục gốc của repository, tạo cấu hình local từ mẫu.

```powershell
Set-Location vehicle-management-backend/vehicle-management
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
}
```

Mở `.env` vừa tạo. Nếu dùng container PostgreSQL trong repository và chạy Spring Boot trực tiếp trên máy, đặt các giá trị sau. Kiểm tra `DB_NAME`, `DB_USERNAME` và `DB_PASSWORD` khớp cấu hình PostgreSQL.

DB_HOST=localhost
DB_PORT=5434
DB_HOST_PORT=5434

| Dịch vụ | Địa chỉ local theo cấu hình trên | Nội dung cần kiểm tra |
| --- | --- | --- |
| PostgreSQL ứng dụng | `localhost:5434` | `DB_*`. Container lắng nghe cổng `5432` và ánh xạ ra `5434` của máy chạy backend. |
| Keycloak | `http://localhost:8081` | Realm `vehicle-management`, client frontend `vehicle-management-frontend` và client backend `vehicle-management-admin-service`. Đặt các biến `KEYCLOAK_ADMIN_*` và `KEYCLOAK_DB_*` cho môi trường local. Giá trị `KEYCLOAK_ADMIN_CLIENT_SECRET` phải khớp với cấu hình client trong realm. |
| PostgreSQL cho Keycloak | `localhost:5433` | Dùng thông tin trong nhóm `KEYCLOAK_DB_*`. Đây là cơ sở dữ liệu riêng dành cho Keycloak. |
| Redis | `localhost:6379` | `REDIS_*` và cổng được ánh xạ. |
| RabbitMQ | `localhost:5672` | `RABBITMQ_*`. Giao diện quản trị dùng cổng `15672`. |
| MinIO | `http://localhost:9000` | `MINIO_*`, gồm khóa truy cập và bucket. Giao diện quản trị dùng cổng `9001`. |

Dùng [mẫu cấu hình backend](vehicle-management-backend/vehicle-management/.env.example) làm danh sách biến tham chiếu. Điền thông tin riêng cho môi trường local và giữ `.env` trên máy của người chạy. Các biến `VITE_*` có thể xuất hiện trong mã frontend sau khi build, vì vậy chỉ dùng chúng cho cấu hình công khai.

Khởi động Docker rồi chạy các lệnh sau trong thư mục backend.

```powershell
docker compose -f docker-compose.postgres-pgvector.yml up -d --build
docker compose -f docker-compose.keycloak.yml up -d
docker compose -f docker-compose.redis.yml up -d
docker compose -f docker-compose.rabbitmq.yml up -d
docker compose -f docker-compose.minio.yml up -d
```

Keycloak nạp [mẫu realm](vehicle-management-frontend/vehicle_management_react/keycloak/bootstrap/realm-template.json) khi khởi tạo realm. Với volume đã có realm, kiểm tra cấu hình hiện hành trong Keycloak trước khi thay đổi. Mẫu realm khởi tạo client và tài khoản dịch vụ. Để thử đăng nhập theo vai trò, cần tài khoản thử nghiệm đã được khởi tạo trên Keycloak và gắn đúng tài khoản, quyền và phạm vi trong CoParking.

### 3.2. Cấu hình các tích hợp theo kịch bản thử nghiệm

- **OCR** · Đặt `OCR_ENABLED=false` để chạy luồng nhập biển số thủ công. Để dùng OCR local, cấu hình `OCR_ENABLED=true`, `OCR_BASE_URL=http://localhost:8010`, thông tin kết nối tương ứng rồi chạy `docker compose -f docker-compose.ocr.yml up -d` trong thư mục backend. Xem [hướng dẫn OCR](vehicle-management-backend/vehicle-management/docs/yolo-ocr-license-plate-guide.md).
- **Email** · Luồng xác minh tài khoản qua email cần cấu hình SMTP trong realm Keycloak. Email do ứng dụng gửi dùng cấu hình `APP_MAIL_*` và `MAIL_*`. Có thể đặt `APP_MAIL_ENABLED=false` khi chạy local bằng tài khoản thử nghiệm đã kích hoạt.
- **Thanh toán trực tuyến** · `VNPAY_ENABLED` và `SEPAY_ENABLED` ở cấu hình mẫu local có giá trị `false`. Chỉ bật cổng thanh toán đã có thông tin kết nối và địa chỉ callback hoặc webhook cho môi trường kiểm thử. Xem [hướng dẫn thanh toán](vehicle-management-backend/vehicle-management/docs/payment-methods-guide.md).
- **Trợ lý AI** · Đặt `AI_ASSISTANT_ENABLED=false` nếu môi trường local chưa có cấu hình Gemini. Khi kiểm thử trợ lý, cấu hình model, thông tin kết nối và dữ liệu tri thức theo [tài liệu AI của dự án](vehicle-management-backend/vehicle-management/docs/ai-knowledge/README.md).

### 3.3. Chạy backend

Trong thư mục `vehicle-management-backend/vehicle-management`, đợi PostgreSQL và Keycloak sẵn sàng rồi chạy lệnh sau.

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway áp dụng [migration của ứng dụng](vehicle-management-backend/vehicle-management/src/main/resources/db/migration) khi backend khởi động. Với cơ sở dữ liệu mới, dùng các migration này để tạo lược đồ và nạp dữ liệu khởi tạo. Thư mục `vehicle-management-database-sample` chứa các bản mẫu và bản sao lưu để tham khảo.

Backend lắng nghe ở cổng `8080` với tiền tố API `/vehicle-management/api`.

### 3.4. Chạy frontend

Mở cửa sổ PowerShell khác từ thư mục gốc của repository.

```powershell
Set-Location vehicle-management-frontend/vehicle_management_react
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
}
npm ci
npm run dev
```

Theo [mẫu cấu hình frontend](vehicle-management-frontend/vehicle_management_react/.env.example), `VITE_API_BASE_URL=/vehicle-management/api` dùng proxy của Vite để chuyển yêu cầu đến backend local. `VITE_OIDC_AUTHORITY` trỏ tới `http://localhost:8081/realms/vehicle-management` và `VITE_OIDC_CLIENT_ID=vehicle-management-frontend`. Mở [CoParking local](http://localhost:5173/) để sử dụng ứng dụng. Nếu đổi địa chỉ frontend, cập nhật lại redirect URI, post-logout redirect URI và web origins của client trong Keycloak.

## 4. Kiểm tra ứng dụng sau khi khởi động

Kiểm tra sức khỏe backend và cấu hình OpenID Connect trong một cửa sổ PowerShell khác.

```powershell
Invoke-RestMethod http://localhost:8080/vehicle-management/actuator/health
Invoke-RestMethod http://localhost:8081/realms/vehicle-management/.well-known/openid-configuration
```

Backend sẵn sàng khi health check trả về trạng thái `UP`. Kết quả thứ hai cần có `issuer` trùng với `KEYCLOAK_ISSUER_URI` của backend và `VITE_OIDC_AUTHORITY` của frontend.

Với tài khoản và dữ liệu thử nghiệm đã chuẩn bị, chạy lần lượt các luồng sau.

1. Mở website, tìm một bãi đã được công bố trên bản đồ và xem thông tin bãi.
2. Đăng nhập bằng tài khoản khách hàng và tạo một lượt đặt chỗ nếu bãi đang mở nhận đặt chỗ.
3. Đăng nhập bằng tài khoản nhân viên đã được phân công, mở `/admin/swipe` rồi ghi nhận một lượt xe vào và ra. Kiểm tra phiên gửi xe chuyển trạng thái và đối chiếu thông tin phí theo kịch bản.
4. Dùng tài khoản quản lý có quyền giới hạn để đối chiếu bãi được phân công với một bãi nằm ngoài phạm vi quản lý.

Nếu backend lỗi kết nối PostgreSQL, đối chiếu `DB_PORT` với cổng được ánh xạ bởi Compose. Nếu đăng nhập lỗi, đối chiếu issuer, client ID, redirect URI và cấu hình realm. Nếu đăng nhập được nhưng thao tác bị từ chối, kiểm tra quyền, tổ chức và phạm vi bãi của tài khoản.

## 5. Kiểm thử và quy trình Git

**Backend**, chạy từ `vehicle-management-backend/vehicle-management`. Cần Docker hoạt động cho các bài kiểm thử tích hợp dùng Testcontainers.

.\mvnw.cmd test
.\mvnw.cmd -Pstatic-analysis "-DskipTests" compile


**Frontend**, chạy từ `vehicle-management-frontend/vehicle_management_react` sau `npm ci`. Lệnh `lint` kiểm tra kiểu TypeScript, `test` chạy các script hồi quy và `build` tạo bản build. Có thể chạy riêng bài kiểm thử hành vi bằng Playwright như bên dưới.


npm run lint
npm test
npm run build
npx playwright install chromium
npx playwright test tests/shared-select.behavior.spec.ts


Khi phát triển chức năng, mở Pull Request vào nhánh đích và xem kết quả kiểm tra trong tab **Checks**. [Workflow CI/CD](.github/workflows/ci-cd.yml) chạy trên Pull Request và lượt push vào `develop`, `main` hoặc `master`. Pipeline kiểm tra mã nguồn, chạy kiểm thử, build và kiểm tra phụ thuộc theo các job đã cấu hình.

## 6. Triển khai staging

Staging phục vụ chạy thử, demo và nghiệm thu. Frontend được triển khai trên Vercel. Yêu cầu API đi qua Nginx trên VPS đến container Spring Boot. Backend kết nối các dịch vụ dữ liệu và tích hợp theo cấu hình staging.

flowchart LR
    Browser["Trình duyệt"]
    Vercel["Vercel · Frontend React"]
    Keycloak["Keycloak · Định danh"]
    subgraph VPS["VPS staging"]
        Nginx["Nginx"]
        Backend["Docker · Backend Spring Boot"]
        Nginx --> Backend
    end
    Services["PostgreSQL · Redis · RabbitMQ · MinIO"]

    Browser -->|HTTPS| Vercel
    Browser -->|OIDC| Keycloak
    Browser -->|HTTPS API| Nginx
    Backend --> Keycloak
    Backend --> Services


1. **Frontend trên Vercel.** Dùng `vehicle-management-frontend/vehicle_management_react` làm thư mục gốc của dự án Vercel, cấu hình các biến `VITE_*` cho API và Keycloak staging rồi build bằng `npm run build`. [Cấu hình Vercel](vehicle-management-frontend/vehicle_management_react/vercel.json) xử lý các đường dẫn của ứng dụng React. Đăng ký URL phản hồi của frontend trong Keycloak và cấu hình origin tương ứng trên API.
2. **Backend trên VPS.** Chuẩn bị cấu hình runtime dựa trên [mẫu staging](deploy/staging/.env.example) và [Docker Compose staging](deploy/staging/docker-compose.yml). Giá trị kết nối và bí mật được cấp riêng trên máy chủ hoặc trong cấu hình của môi trường triển khai.
3. **Cập nhật qua GitHub Actions.** Sau khi CI thành công trên lượt push vào `main`, workflow đóng gói image backend lên GitHub Container Registry theo SHA của commit. Job triển khai dùng [script staging](deploy/staging/deploy.sh) để cập nhật container backend trên VPS và đợi health check thành công.
4. **Kiểm tra sau triển khai.** Mở [CoParking staging](https://coparking.banhubtech.id.vn/), kiểm tra đăng nhập bằng tài khoản nghiệm thu và thực hiện một luồng nghiệp vụ đã chuẩn bị với dữ liệu thử nghiệm. Đối chiếu SHA của bản backend trong GitHub Actions nếu cần xác định phiên bản đang chạy.

## 7. Thử nghiệm phần cứng RFID

Mẫu phần cứng dùng ESP8266, đầu đọc RC522 và servo SG90 để mô phỏng lượt quẹt thẻ và đóng/mở thanh chắn. Chuẩn bị thẻ và thiết bị thử nghiệm trong CoParking, cấu hình bản sao local của sketch cho mạng và thiết bị đang dùng, sau đó kiểm tra sự kiện trên màn hình `/admin/swipe`. Sơ đồ nối dây, cấu hình và các bước xác nhận nằm trong [hướng dẫn phần cứng](hardware/README.md).

## 8. Cấu trúc repository

vehicle-management-project/
├── .github/workflows/                         # Pipeline CI/CD
├── deploy/
│   ├── staging/                              # Compose và script triển khai backend staging
│   └── ocr-vercel/                           # Cấu hình triển khai OCR trên Vercel
├── hardware/                                # Hướng dẫn và sketch thử nghiệm RFID
├── vehicle-management-backend/
│   └── vehicle-management/
│       ├── src/main/java/                     # Backend Spring Boot
│       ├── src/main/resources/db/migration/   # Flyway migrations
│       ├── src/test/                         # Kiểm thử backend
│       ├── docs/                             # Tài liệu kỹ thuật và nghiệp vụ
│       └── docker-compose.*.yml              # Dịch vụ phụ thuộc cho local
├── vehicle-management-frontend/
│   └── vehicle_management_react/
│       ├── src/features/                     # Giao diện và logic theo nhóm chức năng
│       ├── tests/                            # Kiểm thử hành vi
│       └── keycloak/                         # Mẫu realm và giao diện xác thực
└── vehicle-management-database-sample/        # Dữ liệu mẫu và bản sao lưu tham khảo


