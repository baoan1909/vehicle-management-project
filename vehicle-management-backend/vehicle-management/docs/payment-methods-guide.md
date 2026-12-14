# Thanh toán: SePay, VNPay, ví, tiền mặt và hướng tích hợp ZaloPay

Cập nhật **06/12/2026** theo runtime. Đọc cùng [permission/scope](package-structure.md#authorization), [nghiệp vụ bãi](project-business-and-operations-guide.md#parking) và [PostgreSQL](postgresql17-pgvector-postgis-guide.md). Đây là hợp đồng hiện tại và quy tắc phát triển tiếp; không phải xác nhận tài khoản merchant/billing production đã sẵn sàng.

## 1. Phương thức đã có và chưa có

| Phương thức | Mức triển khai được thấy trong source |
| --- | --- |
| SePay | Gateway, tạo chỉ dẫn/QR, webhook HMAC, quota và settlement trong billing |
| VNPay | Gateway tạo payment URL, IPN/return; dùng cho các invoice hợp lệ và top-up riêng |
| Wallet | Customer/partner wallet, ledger, top-up, thanh toán, điều chỉnh/phê duyệt và truy vấn theo quyền |
| CASH | Ghi nhận qua payment use case theo quyền, scope bãi/ca và invoice |
| QR, BANK_TRANSFER, MOMO | Có trong enum `PaymentMethod`; không suy ra từng mã đã có gateway/callback end-to-end |
| **ZaloPay** | **Chưa triển khai**: không tìm thấy gateway, endpoint, config hoặc enum ZALOPAY trong runtime hiện tại |

Nguồn: [billing application](../src/main/java/com/ban/vehicle_management/application/billing), [payment adapters](../src/main/java/com/ban/vehicle_management/infrastructure/payment), [controllers billing](../src/main/java/com/ban/vehicle_management/entrypoint/controller/billing), [PaymentMethod](../src/main/java/com/ban/vehicle_management/shared/enumeration/billing/PaymentMethod.java).

## 2. Invoice, payment và ledger là các sự thật riêng

Invoice ghi nghĩa vụ phải thu và purpose; payment ghi một lần thử/ghi nhận thanh toán; ledger phản ánh biến động và custody theo chính sách tài chính. Tạo URL/QR hoặc top-up order không đồng nghĩa tiền đã nhận. Frontend hiển thị thành công không thay backend truth.

`InvoicePurpose` hiện có `PARKING_SESSION`, `SUBSCRIPTION_PURCHASE`, `SUBSCRIPTION_RENEWAL`, `SUBSCRIPTION_CARD_DEPOSIT`, `LOST_CARD`, `MANUAL`, `RESERVATION_PREPAYMENT`, `PARKING_SESSION_PREPAYMENT`. Gateway chỉ được dùng với purpose mà use case hỗ trợ. Không lấy một endpoint cho mọi purpose bằng cách bỏ validation.

Số tiền VND dùng `BigDecimal` và quy tắc số nguyên phù hợp provider; không dùng float/double để cộng tiền. Amount do backend tính từ invoice/order có hiệu lực; client không được tự chọn amount để ghi PAID. Phiên bản giá, khoản giảm, phụ thu, thời điểm tính và tiền đã trả phải đối chiếu theo use case.

## 3. Permission, ownership và ca

`PaymentAccessGuard` kiểm tra quyền tạo/đọc và scope invoice. Actor có `PARKING_SCOPE_SHIFT` bị giới hạn bởi giao bãi được phân công với bãi có ca đang mở hợp lệ. Platform/partner/assigned vẫn phải qua guard; `PAYMENT_CREATE_ALL` không tự cấp mọi bãi.

Own payment kiểm tra customer ownership thay vì nhận account ID client làm căn cứ. Public reservation/prepayment sử dụng access token hoặc các thông tin xác minh theo đúng API; đây không phải đường bypass invoice tùy ý. Callback public được phép vào HTTP nhưng xác thực provider và kiểm tra dữ liệu riêng.

## 4. API chính và trách nhiệm

| API | Trách nhiệm |
| --- | --- |
| `POST /api/billing/invoices/{invoiceId}/payments` | Ghi payment theo hợp đồng PaymentController/use case |
| `GET /api/billing/payments` | Danh sách trong scope, không tự có quyền toàn hệ thống |
| `POST /api/billing/invoices/{invoiceId}/payments/sepay` | Khởi tạo SePay checkout cho invoice phù hợp |
| `POST /api/billing/invoices/{invoiceId}/payments/vnpay` | Khởi tạo VNPay theo quyền/purpose/amount |
| `POST /api/public/payments/sepay/webhook` | Xác minh và xử lý sự kiện nhận tiền SePay |
| `GET /api/public/payments/vnpay/ipn` | Xác minh callback và trả mã xác nhận VNPay |
| `GET /api/public/payments/vnpay/return` | Nhánh xử lý return hiện có; lưu ý giới hạn đối chiếu amount bên dưới |
| `POST /api/billing/wallets/me/payments` | Thanh toán bằng ví bản thân, kiểm tra nghĩa vụ và balance/ledger |
| `POST /api/billing/wallets/me/topups` | Tạo top-up order, chưa cộng ví |
| `GET /api/public/wallet-topups/vnpay/{ipn|return}` | Callback top-up riêng, không dùng invoice callback để cộng ví |

Reservation public có `POST /api/public/parking/reservations/{reservationId}/payments/{vnpay|sepay}`. Session prepayment public nằm dưới `/api/public/parking/prepayments`, gồm lookup/tạo/status/QR. Phải đọc DTO/controller khi nối client; không tự thêm endpoint ZaloPay vào tài liệu API đã có.

## 5. SePay: tạo payment và QR

`SepayPaymentUseCaseImpl` có ba luồng: reservation prepayment, parking-session prepayment và parking checkout. Tất cả kiểm tra invoice purpose, trạng thái UNPAID và amount dương; các luồng cần session kiểm tra quan hệ session.

Reservation prepayment qua SePay chỉ dùng amount **nhỏ hơn** ngưỡng tối thiểu VNPay cấu hình (mặc định 10.000 VND). Không áp quy tắc nhỏ hơn 10.000 cho mọi SePay checkout/session prepayment nếu code không quy định vậy.

Use case khóa invoice, từ chối khi đã có successful payment, tái dùng pending SePay còn trong cửa sổ thay vì tạo giao dịch mới. Nếu một online method khác còn pending thì trả conflict theo policy. Quota được lấy trước khi tạo mới: mặc định 50 lượt/tháng, period theo múi giờ Việt Nam. Đây là cấu hình ứng dụng, không phải cam kết quota gói SePay của merchant; không tự đặt lại quota DB để vượt giới hạn.

Transaction reference sinh phía server với prefix cấu hình, kiểm tra tránh trùng. QR URL hiện tạo qua `https://vietqr.app/img`, mang bank/account/amount/nội dung theo config. QR là chỉ dẫn chuyển tiền; ảnh QR không chứng minh settlement. Không ghi số tài khoản merchant thật hoặc secret vào source/example.

## 6. SePay: xác thực webhook và settlement

Hợp đồng đang có phù hợp chế độ HMAC-SHA256: [hướng dẫn SePay chính thức](https://developer.sepay.vn/en/sepay-webhooks/xac-thuc).

```text
X-SePay-Timestamp: Unix seconds
X-SePay-Signature: sha256=<hex HMAC-SHA256(secret, timestamp + "." + rawBody)>
```

Backend nhận **raw bytes**; không parse rồi serialize lại để xác minh. Adapter kiểm tra timestamp tolerance (mặc định 5 phút), so sánh signature, khớp account/subaccount cấu hình và parse payload. Use case yêu cầu transfer `in`, amount/provider transaction/paidAt hợp lệ và reference đúng prefix. Sự kiện ngoài prefix được bỏ qua theo luồng hiện hữu; không tự ghép vào invoice bất kỳ.

Tiếp theo khóa invoice/payment, kiểm tra method SEPAY, amount bằng amount đã lưu, payment còn PENDING, provider transaction chưa dùng và invoice còn UNPAID. Payment đã SUCCESS được xử lý idempotent theo nhánh code sau kiểm tra tương ứng. Transaction cập nhật payment/invoice, gọi reservation/prepayment confirmation theo purpose, `completePaymentTruth`; checkout purpose gọi `completePaidCheckout`.

Timestamp signature chống replay request cũ **không đồng nghĩa** kiểm tra payment expiry. Nhánh webhook hiện không có phép so `expiresAt` riêng ngay tại đây; không mô tả rằng mọi callback quá hạn đơn đều bị tự động từ chối. Expiry, stale pending và retry phải đánh giá theo các policy/job thực tế trước khi thay đổi.

Endpoint hiện trả HTTP 200 với `success=true` khi xử lý thành công. Một số webhook SePay đời cũ yêu cầu 201 theo [hướng dẫn webhook](https://docs.sepay.vn/tich-hop-webhooks.html); khi cấu hình merchant phải chọn đúng chế độ/contract đang tích hợp và kiểm chứng ACK/retry, không tự khẳng định 200 phù hợp mọi chế độ.

## 7. Cấu hình SePay

| Biến | Mặc định source / công dụng |
| --- | --- |
| `SEPAY_ENABLED` | `false` |
| `SEPAY_QR_BASE_URL` | `https://vietqr.app/img` |
| `SEPAY_TRANSFER_PREFIX` | `CPR`, adapter yêu cầu prefix 2–5 ký tự chữ/số |
| `SEPAY_PAYMENT_TIMEOUT` | `10m` |
| `SEPAY_WEBHOOK_TIMESTAMP_TOLERANCE` | `5m` |
| `SEPAY_MONTHLY_TRANSACTION_LIMIT` | `50` |
| Bank/account/holder và webhook secret | Cấp riêng qua cấu hình môi trường; không ghi giá trị thật vào docs |

Configuration validation yêu cầu các trường và duration/quota hợp lệ khi bật. Không bật feature trước khi endpoint HTTPS, signature mode, bank mapping và sandbox/test webhook được kiểm chứng.

## 8. VNPay và giới hạn hiện hữu

Mặc định `VNPAY_ENABLED=false`, version 2.1.0, command `pay`, URL sandbox; minimum amount 10.000 VND. TMN code, hash secret, return/IPN URL cấp theo môi trường. Tạo payment kiểm tra invoice/purpose/quyền/amount; pending payment có trạng thái và expiresAt riêng.

IPN hiện kiểm tra signature, reference, payment được khóa, **amount callback bằng amount đã lưu**, payment PENDING rồi mới hoàn tất hoặc ghi FAILED. Mã trả provider gồm `97` invalid signature, `01` order not found, `04` invalid amount, `02` already confirmed, `00` xử lý xác nhận thành công theo code. `00` ACK không có nghĩa mọi giao dịch khách đều thanh toán thành công; xem payment status.

**Khoảng trống kiểm soát còn tồn tại:** `VnpayPaymentUseCaseImpl.verifyReturn` có thể hoàn tất payment PENDING khi signature/status hợp lệ nhưng chưa có bước đối chiếu amount như IPN. Tài liệu này không sửa runtime và không ghi rằng return đã đạt cùng kiểm soát với IPN. Khi phát triển nhánh này cần thêm amount/method/state/idempotency tests và thống nhất nguồn settlement; đây là công việc code riêng cần xử lý trước khi tuyên bố kiểm soát tài chính đầy đủ.

Không xác nhận “đã thanh toán” chỉ từ redirect query, screenshot hoặc lời khách. UI đọc trạng thái backend, hỗ trợ pending/retry/failed và tránh gửi yêu cầu ghi lần hai chỉ vì trình duyệt quay lại chậm.

## 9. Ví, custody, tiền mặt và đối soát

Top-up order có giới hạn hiện tại 10.000–50.000.000 VND theo wallet policy, số VND nguyên. Tạo order không cộng balance. Callback hợp lệ và idempotent mới cập nhật ledger theo luồng riêng; top-up không tự thanh toán invoice khác.

Thanh toán ví phải kiểm tra ownership, ví hoạt động/không khóa, balance và invoice còn trả được. Giữ khóa/uniqueness theo repository để hai request không chi hai lần. Điều chỉnh ví dùng workflow đề xuất/approve/reject đang có, không cộng/trừ trực tiếp SQL. Partner wallet và customer wallet có mục đích khác nhau; không dùng balance đối tác như số dư khách.

Fund custody, revenue allocation và reconciliation lấy từ payment truth/ledger; không giả định mọi CASH, SePay hoặc online payment đều là doanh thu đã phân bổ/đã chuyển về platform. Ghi nhận tiền mặt cần actor, bãi/ca và invoice trong scope. Thực hiện callback thành công không tự chứng minh đối soát ngân hàng cuối kỳ đã xong.

## 10. ZaloPay: thiết kế để triển khai sau, chưa phải API hiện có

Trước khi code, chốt sản phẩm ZaloPay, merchant/app, currency, invoice purposes, custody, settlement/refund và môi trường sandbox/production. Không dùng chung secret/payload/ACK SePay hoặc VNPay.

Hướng tích hợp phải đi qua output port/gateway adapter billing, config riêng, idempotency và payment truth hiện hữu. Quy trình dự kiến: authorize invoice → tạo merchant order có reference duy nhất → tạo order tại provider → lưu kết quả pending → nhận callback có xác minh → khóa và đối chiếu app/reference/amount/currency/method/state/provider transaction → hoàn tất một lần → cập nhật UI từ backend. Nếu callback bị mất, đối soát bằng query order API; không dùng redirect làm bằng chứng duy nhất.

Theo [bảo mật ZaloPay](https://docs.zalopay.vn/docs/developer-tools/security/secure-data-transmission/), MAC dùng key phù hợp chiều truyền; [callback](https://docs.zalopay.vn/vi/docs/developer-tools/knowledge-base/callback/) và [query order](https://docs.zalopay.vn/docs/specs/order-query/) có hợp đồng riêng. Phải chốt đúng sản phẩm/API version và dùng byte/string canonical theo tài liệu đó, không chép công thức từ một loại thanh toán khác. Key1/key2 giữ server-side. Schema enum/migration, endpoint, config và UI ZaloPay đều cần implementation + tests riêng trước khi đổi nhãn thành đã tích hợp.

## 11. Kiểm thử và xử lý sự cố

| Nhóm | Ca bắt buộc khi sửa payment |
| --- | --- |
| Authorization | Thiếu permission, invoice người khác, khác partner, bãi/ca không hợp lệ |
| Amount/purpose | Âm/0/lẻ, sai amount, ngưỡng 9.999/10.000, sai purpose |
| Callback | Sai/mất signature, timestamp lệch, account sai, transfer out, reference sai, transaction trùng |
| Concurrency | Callback lặp/đồng thời, IPN trước/sau return, hai gateway cùng invoice |
| Accounting | Ledger đúng một lần, rollback atomic trong DB, custody/allocations đúng purpose |
| Business | Reservation/prepayment/checkout chỉ hoàn tất sau điều kiện cần, không giải phóng chỗ/xe sai |
| Failure | Provider timeout, DB lỗi, callback đến muộn, quota hết, refresh UI, payment pending |

Khi lỗi, đối chiếu invoice→payment→provider transaction→ledger/event qua correlation ID, che dữ liệu nhạy cảm. Không sửa trạng thái PAID bằng SQL hoặc phát lại callback production tùy tiện. Không gọi giao dịch thật từ một task chỉnh tài liệu. Chỉ công bố kết quả sandbox/live khi có bằng chứng mới của đúng phiên bản.
