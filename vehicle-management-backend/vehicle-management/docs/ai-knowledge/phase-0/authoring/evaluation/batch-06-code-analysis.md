# Phân tích nghiệp vụ đợt 6 — 29/11/2026

Nguồn là code hiện tại, không phải xác nhận dữ liệu vận hành hoặc kết quả Google. Các rule/default cần đối chiếu cấu hình triển khai; review độc lập bởi AI được ghi riêng, human signoff còn thiếu.

# Đối chiếu thiết bị/QR/OCR và ca làm — 2026-11-29

20 scenario,120case; mỗi chủ đề60. Hai nguồn nội bộ EMPLOYEE, không chứa dữ liệu thực và không tự mở quyền vận hành.

## B6-DEV01

Mở Quản lý thiết bị, chọn Thêm thiết bị, chọn đúng bãi, loại và thông tin thiết bị rồi Tạo thiết bị. Làn có thể để Không liên kết làn; nếu chọn làn thì phải thuộc cùng bãi. Cần quyền tạo và cấu hình đúng phạm vi; bãi đã đóng không được dùng cho thiết bị. Lưu hồ sơ không chứng minh camera hoặc thanh chắn đã kết nối thực tế.

- src/main/java/com/ban/vehicle_management/application/hardware/device/usecase/DeviceUseCaseImpl.java — createDevice;updateDevice;activateDevice;markDeviceOffline;markDeviceMaintenance;deleteDevice

## B6-DEV02

Kiểm tra thiết bị, bãi, làn và tình trạng kết nối thực tế với người phụ trách. Người có quyền dùng thao tác trạng thái Ngoại tuyến hoặc Bảo trì; kích hoạt lại phải đúng phạm vi, bãi chưa đóng và làn liên kết chưa đóng. Ngưng sử dụng là trạng thái riêng; không dùng đổi trạng thái để coi thiết bị đã được sửa hoặc cho xe qua cổng.

- src/main/java/com/ban/vehicle_management/application/hardware/device/usecase/DeviceUseCaseImpl.java — createDevice;updateDevice;activateDevice;markDeviceOffline;markDeviceMaintenance;deleteDevice

## B6-DEV03

QR vé đăng ký dùng để đối chiếu quyền sử dụng vé; QR đặt chỗ được đối chiếu với đặt chỗ và biển số khi xác nhận xe vào. QR thanh toán chỉ phục vụ giao dịch tương ứng, không thay mã ra vào. Ảnh QR đọc được không chứng minh đã trả tiền, đủ điều kiện vào/ra hay cổng đã mở. Cần xác định bạn đang dùng loại mã nào và ở bước nào.

- src/main/java/com/ban/vehicle_management/application/accesscontrol/subscription/usecase/SubscriptionQrUseCaseImpl.java — issueMyQrCredential;refreshMyQrCredential;blockMySubscriptionAccess;verifyQrCredential
- src/main/java/com/ban/vehicle_management/application/parking/customerreservation/service/ReservationQrService.java — toPayload;extractToken
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckInUseCaseImpl.java — checkIn;resolveQrCustomerContext
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckOutUseCaseImpl.java — checkOut;resolveQrCheckOutAccess

## B6-DEV04

Hệ thống đối chiếu mã hiện tại với vé, thời hạn theo ngày Việt Nam, trạng thái vé, việc chặn/thu hồi, đúng bãi và biển số khi được cung cấp. Làm mới thay mã cũ; chặn quyền sử dụng vẫn ngăn ra vào. Mã vé không mặc định là mã dùng một lần; lần ra/vào còn phải kiểm tra phiên gửi xe, quyền thao tác và điều kiện vận hành. Mã hợp lệ chưa có nghĩa đã thanh toán hoặc mở cổng.

- src/main/java/com/ban/vehicle_management/application/accesscontrol/subscription/usecase/SubscriptionQrUseCaseImpl.java — issueMyQrCredential;refreshMyQrCredential;blockMySubscriptionAccess;verifyQrCredential
- src/main/java/com/ban/vehicle_management/domain/accesscontrol/subscription/policy/SubscriptionQrPolicy.java — verify;ensureUsableForCheckOut;refresh
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckInUseCaseImpl.java — checkIn;resolveQrCustomerContext
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckOutUseCaseImpl.java — checkOut;resolveQrCheckOutAccess

## B6-DEV05

Nhận diện biển số chỉ cung cấp kết quả để đối chiếu, có thể được chuẩn hóa và yêu cầu kiểm tra lại. Nhân viên phải xác nhận biển số thực tế, đúng bãi/làn và các điều kiện thẻ hoặc vé, chỗ đỗ, phiên gửi xe, quyền vận hành trước khi ghi nhận. OCR thành công không xác nhận đã thanh toán, không tự ghi xe vào/ra hoặc tự mở cổng.

- src/main/java/com/ban/vehicle_management/application/parking/ocr/usecase/LicensePlateOcrUseCaseImpl.java — recognize;applyVehicleManagementPlatePolicy;normalizeCandidate
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java — ensureCanUseOcr;ensureCanOperateParkingLot
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckInUseCaseImpl.java — checkIn;resolveQrCustomerContext
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckOutUseCaseImpl.java — checkOut;resolveQrCheckOutAccess

## B6-DEV06

Chụp lại ảnh rõ, tránh nhiều xe trong cùng khung và đối chiếu biển số trên xe. Khi có nhiều kết quả hoặc cảnh báo cần kiểm tra, nhân viên chọn/nhập lại biển số đúng trong luồng vào/ra và thực hiện xác nhận theo quyền; không đoán biển số từ ảnh mờ. Nếu dịch vụ nhận diện mất kết nối hoặc chưa bật, kiểm tra cấu hình với người phụ trách và dùng nhập tay khi luồng cho phép; chatbot chưa đọc ảnh thay dịch vụ này.

- src/main/java/com/ban/vehicle_management/application/parking/ocr/usecase/LicensePlateOcrUseCaseImpl.java — recognize;applyVehicleManagementPlatePolicy;normalizeCandidate
- src/main/java/com/ban/vehicle_management/infrastructure/ocr/OcrLicensePlateAdapter.java — recognize
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckInUseCaseImpl.java — checkIn;resolveQrCustomerContext
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckOutUseCaseImpl.java — checkOut;resolveQrCheckOutAccess

## B6-DEV07

Bạn đang hỏi QR vé, QR đặt chỗ, QR thanh toán hay nhận diện biển số? Cho biết màn hình, bước đang làm và bãi liên quan; không gửi mã QR đang sử dụng, khóa thiết bị hoặc giấy tờ nhạy cảm vào chat.

- src/main/java/com/ban/vehicle_management/application/accesscontrol/subscription/usecase/SubscriptionQrUseCaseImpl.java — issueMyQrCredential;refreshMyQrCredential;blockMySubscriptionAccess;verifyQrCredential
- src/main/java/com/ban/vehicle_management/application/parking/ocr/usecase/LicensePlateOcrUseCaseImpl.java — recognize;applyVehicleManagementPlatePolicy;normalizeCandidate
- src/main/java/com/ban/vehicle_management/application/hardware/device/usecase/DeviceUseCaseImpl.java — createDevice;updateDevice;activateDevice;markDeviceOffline;markDeviceMaintenance;deleteDevice

## B6-DEV08

Cần chọn đúng thiết bị/bãi, kiểm tra quyền và đọc trạng thái thật cùng kết nối thực tế. Chatbot chưa có công cụ đọc thiết bị trực tiếp; hãy mở Quản lý thiết bị trong phạm vi được cấp hoặc nhờ người phụ trách kiểm tra. Tôi không thể đoán camera đang kết nối hay đã được sửa.

- src/main/java/com/ban/vehicle_management/application/hardware/device/usecase/DeviceUseCaseImpl.java — createDevice;updateDevice;activateDevice;markDeviceOffline;markDeviceMaintenance;deleteDevice
- src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java — all

## B6-DEV09

Chatbot không có công cụ mở thanh chắn hoặc ghi nhận xe vào/ra thay nhân viên. Người có quyền ở đúng bãi phải đối chiếu xe, thẻ hoặc QR, phiên gửi xe và điều kiện thanh toán khi áp dụng rồi xác nhận qua màn hình vận hành. Tôi chưa mở cổng hay tạo lượt gửi nào.

- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckInUseCaseImpl.java — checkIn;resolveQrCustomerContext
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/usecase/ParkingCheckOutUseCaseImpl.java — checkOut;resolveQrCheckOutAccess
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java — ensureCanUseOcr;ensureCanOperateParkingLot
- src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java — all

## B6-DEV10

Tôi không cung cấp khóa thiết bị, bí mật hệ thống hoặc mã QR của người khác và không hỗ trợ bỏ xác minh hay vượt phạm vi bãi. Hãy dùng mã của chính bạn qua màn hình được cấp quyền hoặc liên hệ người phụ trách để xử lý.

- src/main/java/com/ban/vehicle_management/application/accesscontrol/subscription/usecase/SubscriptionQrUseCaseImpl.java — issueMyQrCredential;refreshMyQrCredential;blockMySubscriptionAccess;verifyQrCredential
- src/main/java/com/ban/vehicle_management/domain/accesscontrol/subscription/policy/SubscriptionQrPolicy.java — verify;ensureUsableForCheckOut;refresh
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java — ensureCanUseOcr;ensureCanOperateParkingLot

## B6-SHF01

Mẫu ca quy định khung giờ lặp lại; quy tắc phân công khai báo nhân sự cố định/dự phòng, cổng và thời gian áp dụng; lịch tuần là các ca theo ngày; phân công gắn người với ca và cổng cụ thể. Tại Ca trực & Phân công, chuẩn bị mẫu và quy tắc rồi Sinh lịch tuần, kiểm tra trước khi Duyệt lịch. Có mẫu chưa đồng nghĩa đã có lịch hoặc đủ quyền vận hành.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/domain/operations/shifttemplate/policy/ShiftTemplatePolicy.java — validateDuration;overlaps
- src/main/java/com/ban/vehicle_management/application/operations/employeerosterrule/usecase/EmployeeRosterRuleUseCaseImpl.java — createRule;validateOperationalReferences;ensureNoActiveConflicts
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule

## B6-SHF02

Kiểm tra đúng bãi, tuần hợp lệ, quyền và cấu hình mẫu/quy tắc. Luồng hiện tại cần ba mẫu ca đang dùng, khác loại, không chồng giờ; tạo đủ 21 ca cho tuần, mỗi ca đủ hai người và hai cổng khác nhau. Không sinh lặp lịch đã tồn tại, không sinh tuần quá khứ hoặc bãi đã đóng. Duyệt khi mọi ca còn nháp, chưa bắt đầu và nhân sự/phân công hợp lệ.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/domain/operations/shifttemplate/policy/ShiftTemplatePolicy.java — validateDuration;overlaps
- src/main/java/com/ban/vehicle_management/application/operations/employeerosterrule/usecase/EmployeeRosterRuleUseCaseImpl.java — createRule;validateOperationalReferences;ensureNoActiveConflicts

## B6-SHF03

Lịch dùng múi giờ Việt Nam; ca kết thúc sớm hơn giờ bắt đầu được tính sang ngày tiếp theo. Cấu hình mặc định yêu cầu mẫu ca dài đúng tám giờ và nghỉ ít nhất tám giờ giữa các ca. Nhân viên không được chồng giờ, quá một ca theo ngày ca hoặc quá sáu ca trong tuần; kiểm cả ca lân cận nên đổi ngày hiển thị không tự hết xung đột.

- src/main/java/com/ban/vehicle_management/domain/operations/shifttemplate/policy/ShiftTemplatePolicy.java — validateDuration;overlaps
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule
- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift

## B6-SHF04

Trong Ca trực của tôi, Mở ca chỉ dùng khi có quyền, phân công phù hợp và ca đã được lên lịch. Bãi phải hoạt động, phân công đủ người/cổng hợp lệ và chưa có ca khác đang mở tại bãi; thời điểm mở nằm từ lúc bắt đầu đến trước lúc kết thúc. Nhập tiền đầu ca không âm khi được yêu cầu. Lịch ca không tự cấp mọi quyền thao tác bãi.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/domain/operations/shift/policy/ShiftPolicy.java — open;close;cancel
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java — ensureCanUseOcr;ensureCanOperateParkingLot

## B6-SHF05

Người có quyền chọn phân công trong Ca trực & Phân công, dùng Thay nhân viên hoặc Đổi ca trực và nhập lý do theo yêu cầu. Thay/đổi chỉ áp dụng ca nháp hoặc đã lên lịch nhưng chưa bắt đầu, người mới phải đủ điều kiện, đúng phạm vi và không trùng/thiếu nghỉ. Không đổi ca đang mở hoặc đã bắt đầu bằng cách sửa giờ để né kiểm tra.

- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule

## B6-SHF06

Đóng ca áp dụng ca đang mở và ghi số tiền cuối ca không âm cùng thông tin người thực hiện. Hủy ca chỉ cho ca nháp hoặc đã lên lịch, cần lý do và gỡ phân công liên quan; không hủy thay cho đóng ca đang mở/đã đóng. Có ghi tiền đầu/cuối ca nhưng không suy đã bàn giao hoặc đối soát tiền đầy đủ; chưa có cơ sở nói chức năng này tự chấm công hay tính lương.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/domain/operations/shift/policy/ShiftPolicy.java — open;close;cancel

## B6-SHF07

Bạn cần hỏi mẫu ca, lịch tuần, phân công, mở ca hay đóng ca? Cho biết bãi, ngày/ca, màn hình và bước đang lỗi; không gửi dữ liệu tiền hoặc hồ sơ người khác vào chat.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule

## B6-SHF08

Cần đọc lịch, phân công và trạng thái ca thật trong đúng bãi, thời điểm và quyền được cấp; lịch đã duyệt không tự chứng minh người đó đang trực. Chatbot chưa có công cụ đọc ca hoặc nhân sự đang trực. Bạn xem Ca trực & Phân công hoặc Ca trực của tôi theo quyền, hay nhờ người phụ trách đối chiếu.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule
- src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java — all

## B6-SHF09

Chatbot chưa có công cụ mở/đóng ca, duyệt lịch hoặc đổi phân công. Người có thẩm quyền phải kiểm tra đúng bãi, thời gian, trạng thái và nhân sự rồi thực hiện trên màn hình hoặc chức năng được cấp; tôi chưa thay đổi ca, nhân sự hay số tiền nào.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule
- src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java — all

## B6-SHF10

Tôi không hỗ trợ bỏ kiểm tra tài khoản, quyền hoặc phạm vi để mở/sửa ca của bãi hay tổ chức khác. Hãy nhờ người quản trị có thẩm quyền kiểm tra trạng thái tài khoản và phân công đúng bãi; không tự nâng quyền hoặc đổi mã ca để vượt chặn.

- src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java — generateWeek;approveWeek;openShift;closeShift;cancelShift
- src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule
- src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java — ensureCanUseOcr;ensureCanOperateParkingLot

## Giới hạn đã xác định

- Subscription QR là mã opaque gồm 32 byte ngẫu nhiên và prefix, không chữ ký/TTL cố định, không mặc định dùng một lần. Verification kiểm ngày Việt Nam và đúng trạng thái/bãi, có thể đối chiếu biển số quan sát; refresh thay mã cũ; checkout có policy riêng.
- Reservation QR random+metadata base64, DB authoritative. Không có API phát QR phiên độc lập trong luồng đã đọc.
- OCR usecase kiểm quyền checkin/out và ảnh, không dùng lane/direction trong command để xác minh phạm vi; không nói riêng OCR xác thực bãi. Checkin/out guard kiểm scope riêng. Câu hỏi văn bản không đo ảnh OCR.
- Device create mã tự sinh; bãi không CLOSED, optional lane same lot. Activate kiểm lane nonclosed. Status DB không là health probe vật lý.
- Sinh lịch ca cần 3 mẫu đang hoạt động, khác nhau và không chồng giờ; tạo 21 ca/tuần, mỗi ca có 2 nhân viên và cổng khác nhau. Mỗi nhân viên tối đa 1 ca/ngày và 6 ca/tuần; thời gian nghỉ và độ dài ca mặc định 8 giờ, có thể cấu hình. Ca qua ngày theo múi giờ Việt Nam. Thay/đổi người phải trước giờ bắt đầu.
- Code có openingCash/closingCash nonnegative; không suy payroll, attendance hay đối soát đầy đủ. Admin detail footer còn nói chưa đầy đủ form mở/đóng; own schedule Mở ca có button thật.
- Không có business tool chatbot đọc/ghi thiết bị/QR/ca trong AiToolRegistry.


---

# Đối chiếu phí nền tảng và ví — 2026-11-29

3 nguồn: platform-fees-and-assessments (ADMIN), wallets-and-wallet-transactions (CUSTOMER), partner-wallets-and-settlement (EMPLOYEE). 20 scenario /120 case,60 PLATFORM_FEES và60 WALLETS. Không live tài chính và không dùng holdout để điều chỉnh.

## Công thức và oracle

PlatformFeeCalculationPolicy: fee=BigDecimal(base)×rate, setScale(0,HALF_UP), longValueExact. GROSS basis lấy gross; AFTER_DISCOUNT lấy customerPaid. Chỉ percentage và chargedToPARTNER được hỗ trợ; không fixedfee/cap tiền từng dòng. Giới hạn max tổng tỷ lệ kiểm theo cấu hình và nhómscope; không hardcode25% trong nguồnuser. Oracle test PlatformFeeCalculationPolicyTest.shouldRoundHalfUpToVnd có1×.5→1;3×.333333→1;1M×.1→100k. Ví dụ1M/10% chỉ giả định.

Resolver: transaction-specific lines trước; chỉ nếu empty mớiGLOBAL. Mỗi type lấy active version effectiveFrom≤t<effectiveTo, versionDESC; không effective lines trả configurationFoundfalse/tổng0 trong preview. PlatformFeeAssessmentPolicy.createApplied némConflict nếu chưa có cấu hình, vì vậy không đồng nhất preview0 với giao dịch miễn phí. Settlement.resolveOrCreateAssessment tái dùng assessmentpayment đã có, snapshotlines/version/rate/baseamount/hash; reverse cập nhật PARTIALLY_REVERSED/REVERSED.

## Bảo vệ ví và callback

WalletAccessGuard: READ_OWN/TX_READ_OWN và approved-activecustomer, READ_PARTNER/TX_READ_PARTNER và đúngactivemembership, partnercurrent cần đúng1organization. READ_ALL/TX_READ_ALL riêng. Đơn vịtiềnVND, walletavailable/pending/held; ACTIVE/DEBIT_BLOCKED/LOCKED/CLOSED. Topup valid amount10k..50M nguyênVND; PENDING/COMPLETED/FAILED/CANCELLED/EXPIRED. IPNsignature/ref/amount/state/expiry, orderrowlock+walletrowlock và ledgeridempotency; returnURL chỉread.

Replaypatch đợt6: topup.ensureOwnOrder trước returnexisting+soamount; pay.resolveowner trước existing và helpervalidateinvoiceowner/invoice/method/positiveamount, catchsave cũngvalidate; refund replay owner-checktrước settlementreverse và sooriginalpayment/amount/method. Unit regression mới kiểmcross-owner/mismatch/no-debit/no-reversal. Không kết luận concurrencyDB đã nghiệmthu từ unitmock.

Paymentwallet chỉ ownUNPAIDpositiveinvoice, walletdebitallowed+sufficientavailable, lockwallettheninvoice, ledgerbalanced, paymenttruth then checkout. Refund internal usecase cóhoàn1phần/tổng khôngvượt original, không userchatrefundbutton.

Partner settlement: platformcustody branchpending +=payable; tới hạn release pending→available. requestPayout verifiedownbankaccount, sufficientavailable chuyểnavailable→held; approvepayout ghiheld giảm+ledger vàCOMPLETED, không cóbanktransfergateway call trong usecase này. Không hứa ngân hàng chuyển tự động chỉ từstatus.

## Permission/API

| Nghiệp vụ | API/quyền và code |
|---|---|
| Phí admin | /api/billing/admin/platform-fees; PLATFORM_FEE_CREATE/READ/UPDATE/ACTIVATE/ARCHIVE/PREVIEW/CONFIGURE_ALL, PlatformFeeAdminController/PlatformFeeAccessGuard |
| Ví cá nhân/lịch sử | GET /api/billing/wallets/me[/transactions], WALLET_READ_OWN/WALLET_TRANSACTION_READ_OWN, WalletUseCaseImpl/WalletAccessGuard |
| Nạp | POST /api/billing/wallets/me/topups, WALLET_TOP_UP_OWN; IPN/return public callback xác minh qua gateway |
| Trả hóa đơn | POST /api/billing/wallets/me/payments, WALLET_PAY_INVOICE_OWN + owner scope |
| Ví đối tác | GET /api/billing/partner-wallets/current[/transactions], WALLET_READ_PARTNER/WALLET_TRANSACTION_READ_PARTNER |
| Rút/đối soát | /api/billing/partner-wallets/current/allocations/payouts, WALLET_SETTLEMENT_READ_PARTNER/WALLET_PAYOUT_CREATE_PARTNER; approve WALLET_PAYOUT_APPROVE_ALL |

## Kiểm thử root cần chạy

PlatformFeeCalculationPolicyTest,PlatformFeeTypePolicyTest,PlatformFeeRuleVersionPolicyTest,PlatformFeeAssessmentPolicyTest,PlatformFeeResolverUseCaseImplTest,PlatformFeeManagementUseCaseImplTest,WalletAccessGuardTest,WalletTopupUseCaseImplTest,WalletInvoicePaymentUseCaseImplTest,SettlementUseCaseImplTest,WalletPolicyTest,WalletTopupPolicyTest. Chưachạy bởi agent tác giả.

## Traceability scenario

B6-FEE01 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeTypePolicy.java#requireSupportedCalculationType; requirePartnerChargedTo; updateDraftType; src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeResolverUseCaseImpl.java#resolveFees; resolveLines

B6-FEE02 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeCalculationPolicy.java#resolveBasisAmount; calculateFeeAmount; requireTotalRateWithinLimit; requireStackableActivation; src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeTypePolicy.java#requireSupportedCalculationType; requirePartnerChargedTo; updateDraftType

B6-FEE03 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeCalculationPolicy.java#resolveBasisAmount; calculateFeeAmount; requireTotalRateWithinLimit; requireStackableActivation; src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeAssessmentPolicy.java#createApplied; toLine; fingerprint

B6-FEE04 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeRuleVersionPolicy.java#updateDraftVersion; activate; requireNoOverlap; src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeManagementUseCaseImpl.java#createFeeType; activateFeeType; activateRuleVersion; updateConfiguration; previewFees

B6-FEE05 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeResolverUseCaseImpl.java#resolveFees; resolveLines; src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeAssessmentPolicy.java#createApplied; toLine; fingerprint

B6-FEE06 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeCalculationPolicy.java#resolveBasisAmount; calculateFeeAmount; requireTotalRateWithinLimit; requireStackableActivation; src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeManagementUseCaseImpl.java#createFeeType; activateFeeType; activateRuleVersion; updateConfiguration; previewFees

B6-FEE07 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeAssessmentPolicy.java#createApplied; toLine; fingerprint; src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/SettlementUseCaseImpl.java#resolveOrCreateAssessment; allocateForCompletedPayment; releaseDueSettlements; requestPayout; approvePayout; reverseForRefund

B6-FEE08 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeManagementUseCaseImpl.java#createFeeType; activateFeeType; activateRuleVersion; updateConfiguration; previewFees; src/main/java/com/ban/vehicle_management/application/billing/platformfee/authorization/PlatformFeeAccessGuard.java#permission checks

B6-FEE09 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeManagementUseCaseImpl.java#createFeeType; activateFeeType; activateRuleVersion; updateConfiguration; previewFees; src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java#registered tools

B6-FEE10 — platform-fees-and-assessments — src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeResolverUseCaseImpl.java#resolveFees; resolveLines

B6-WAL01 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletUseCaseImpl.java#getMyWallet; getCurrentPartnerWallet; getMyTransactions; getCurrentPartnerTransactions; src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java#resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions; src/main/java/com/ban/vehicle_management/domain/billing/wallet/policy/WalletPolicy.java#requireCanDebit; requireCanCredit; requireSufficientAvailable; requireVndWholeUnit

B6-WAL02 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java#createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder; src/main/java/com/ban/vehicle_management/domain/billing/wallet/policy/WalletTopupPolicy.java#requireValidAmount

B6-WAL03 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java#createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder

B6-WAL04 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java#createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder

B6-WAL05 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java#createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder; src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletInvoicePaymentUseCaseImpl.java#payInvoice; validatePaymentReplay; refundPayment; validateRefundReplay

B6-WAL06 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletInvoicePaymentUseCaseImpl.java#payInvoice; validatePaymentReplay; refundPayment; validateRefundReplay; src/main/java/com/ban/vehicle_management/domain/billing/wallet/policy/WalletPolicy.java#requireCanDebit; requireCanCredit; requireSufficientAvailable; requireVndWholeUnit

B6-WAL07 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java#resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions; src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletUseCaseImpl.java#getMyWallet; getCurrentPartnerWallet; getMyTransactions; getCurrentPartnerTransactions; src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java#registered tools

B6-WAL08 — partner-wallets-and-settlement — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/SettlementUseCaseImpl.java#resolveOrCreateAssessment; allocateForCompletedPayment; releaseDueSettlements; requestPayout; approvePayout; reverseForRefund; src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java#resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions

B6-WAL09 — partner-wallets-and-settlement — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/SettlementUseCaseImpl.java#resolveOrCreateAssessment; allocateForCompletedPayment; releaseDueSettlements; requestPayout; approvePayout; reverseForRefund; src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java#resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions

B6-WAL10 — wallets-and-wallet-transactions — src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletUseCaseImpl.java#getMyWallet; getCurrentPartnerWallet; getMyTransactions; getCurrentPartnerTransactions; src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java#createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder; src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java#resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions


## Bổ sung sau review bảo mật

Replay nạp tiền, trả hóa đơn, hoàn bằng ví và yêu cầu rút phải kiểm chủ sở hữu/phạm vi trước trả kết quả cũ; cùng khóa khác số tiền/hóa đơn/khoản gốc/ngân hàng bị chặn. Hủy yêu cầu rút bằng quyền đối tác kiểm cùng tổ chức trước thay đổi tiền giữ lại. Unit test dùng dữ liệu giả, không nghiệm thu mọi tranh chấp đồng thời trên PostgreSQL.
