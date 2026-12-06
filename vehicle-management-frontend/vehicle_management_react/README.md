# Vehicle Management React

Ứng dụng React/Vite cho cổng khách hàng và quản trị CoParking. File này hướng dẫn chạy và kiểm tra; quy tắc phát triển nằm trong [FRONTEND_RULES.md](FRONTEND_RULES.md).

## Chạy local

Dùng Node.js 22 và chạy trong thư mục chứa file này:

```powershell
npm ci
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
npm run dev
```

Giữ cấu hình local đang dùng. Vite mặc định ở `http://localhost:5173`; dev proxy chuyển `/vehicle-management` tới backend `http://127.0.0.1:8080`.

| Cấu hình | Mục đích |
| --- | --- |
| `VITE_APP_NAME` | Tên ứng dụng hiển thị |
| `VITE_API_BASE_URL` | API base; cấu hình mẫu dùng `/vehicle-management/api` |
| `VITE_ASSET_BASE_URL` | Asset base, mặc định `/assets` |
| `VITE_PUBLIC_FILE_BASE_URL` | File public; khác với object private cần quyền |
| `VITE_OIDC_AUTHORITY`, `VITE_OIDC_CLIENT_ID` | Realm và public SPA client của Keycloak |
| `VITE_OIDC_REDIRECT_URI`, `VITE_OIDC_POST_LOGOUT_REDIRECT_URI` | Callback và đích logout phải khớp cấu hình client |
| `VITE_OIDC_SCOPE` | Scope OIDC đã cấu hình |
| `VITE_KEYCLOAK_LOGIN_URL` | Fallback tương thích; cấu hình mới ưu tiên các biến OIDC |
| `VITE_MAP_TILE_URL`, `VITE_MAP_TILE_FALLBACK_URL`, `VITE_MAP_TILE_FALLBACK_ATTRIBUTION` | Tile bản đồ và attribution; fallback chỉ bật khi cấu hình đủ |

Khai báo theo [.env.example](.env.example). Cấu hình app/API/OIDC được đọc qua [src/config/env.ts](src/config/env.ts); cấu hình tile hiện do [ParkingMapTiles.tsx](src/features/parking/components/ParkingMapTiles.tsx) sử dụng. Biến `VITE_*` đi vào bundle trình duyệt: không đặt client secret, API key riêng hoặc mật khẩu tại đây. Khi thay cấu hình, khởi động lại dev server hoặc build lại.

## Route và cấu trúc hiện tại

Ứng dụng dùng browser history, không dùng URL `#/...`. Ví dụ: `/`, `/pricing`, `/guide`, `/parking-lots/nearby`, `/login`, `/customer/dashboard`, `/customer/vehicles`, `/admin/dashboard`, `/admin/card`, `/admin/swipe`. Quyền truy cập còn phụ thuộc permission và trạng thái tài khoản; không suy từ URL hoặc tên role.

| Vị trí | Trách nhiệm |
| --- | --- |
| [src/main.tsx](src/main.tsx), [src/app/main.tsx](src/app/main.tsx) | Vite entry và bootstrap |
| [src/app/routes.tsx](src/app/routes.tsx), [src/app/router](src/app/router) | Metadata/lazy page, browser router, layout và access gate |
| [src/app/providers](src/app/providers) | Provider dùng chung |
| [src/config](src/config), [src/core](src/core) | Env, navigation, API client/endpoints, auth và theme primitives |
| [src/features](src/features) | API, state và giao diện theo nghiệp vụ |
| [src/components](src/components), [src/shared](src/shared) | UI primitives, component dùng chung, permission, thời gian và tiện ích |
| [src/hooks](src/hooks), [src/services](src/services) | Tiện ích tương thích còn được kiểm tra; không dọn chỉ vì không thấy import từ page |
| [src/app/styles](src/app/styles) | Style hiện hữu, Tailwind và điểm nạp vendor |
| [public/assets](public/assets) | Asset phục vụ nguyên đường dẫn và giấy phép liên quan |
| [tests](tests), [scripts](scripts) | Playwright harness/spec và công cụ hồi quy |

Production cần SPA rewrite cho deep link. [nginx.conf](nginx.conf) có `try_files` về `index.html`, tách API proxy và asset trả 404 đúng nghĩa. [Dockerfile](Dockerfile) build với Node 22, phục vụ bằng Nginx trên cổng 8080. `npm run preview` kiểm tra bundle local, mặc định cổng 4173.

## Kiểm tra

```powershell
npm run lint
npm test
npm run build
```

`lint` hiện là TypeScript `--noEmit`. `npm test` chạy các kiểm tra trong [package.json](package.json); không thay bằng build hoặc xóa kiểm tra để làm xanh kết quả.

[playwright.config.ts](playwright.config.ts) tự chạy Vite trên cổng 4174. Ví dụ kiểm tra shared select/table:

```powershell
npx playwright test tests/shared-select.behavior.spec.ts
```

Luồng tài liệu AI có [cấu hình Playwright riêng](playwright.knowledge.config.ts). Dùng fixture/mock đúng phạm vi; harness pass không tự chứng minh backend hoặc Google live đã nghiệm thu.

Công cụ visual regression chạy sau build với API mock, hỗ trợ lọc route và viewport:

```powershell
node scripts/check-customer-visual-regression.mjs about,pricing,nearby,vehicles 390x844
```

Cần để preview cổng 4173 trống. Khi dọn asset/style, kiểm tra ảnh/font tải được, không có asset 404 hay lỗi runtime, cùng layout desktop/mobile. Dọn screenshot, log và output tạm do đợt kiểm tra tạo; giữ cấu hình local và tài nguyên ngoài phạm vi.

## Style, asset và Keycloak

- Tailwind dùng prefix `tw-`, `preflight: false`. AdminLTE/vendor còn được nạp qua [vendor.css](src/app/styles/vendor.css); không gỡ khi chưa thay các phụ thuộc đang dùng.
- Trang Giới thiệu dùng WebP trong [assets/customer/about](public/assets/customer/about). Giữ PNG khác còn được page/vehicle model dùng; phần mở rộng không quyết định file thừa.
- Giữ CSS minified đang nạp, font mà CSS tham chiếu và LICENSE tương ứng. File trong `public` được copy sang bundle dù React không import; không để prompt tạo ảnh hoặc tài liệu dùng một lần ở đây.
- [keycloak](keycloak/README.md) chứa realm/bootstrap và theme được backend Compose mount riêng. Font/logo trùng nội dung với FE vẫn phục vụ hai runtime; không xóa chỉ vì checksum trùng.

## Tài liệu theo feature

- [Chatbox và quản trị tri thức AI](src/features/ai/README.md).
- [Nghiệp vụ quản lý thẻ](src/features/cards/CARD_ADMIN_SPEC.md).
- [User guide](src/features/user-guide/README.md).
- [Bàn giao AI và giới hạn bằng chứng backend](../../vehicle-management-backend/vehicle-management/docs/ai-knowledge/TEAM_HANDOFF.vi.md).

Khi chức năng đổi, cập nhật tài liệu đang sở hữu chức năng và các đường dẫn liên quan. Không tạo thêm bản kế hoạch hoặc bản sao hướng dẫn cho mỗi lần chỉnh sửa.
