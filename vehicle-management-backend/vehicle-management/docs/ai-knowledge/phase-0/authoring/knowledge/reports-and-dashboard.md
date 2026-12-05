---
title: Báo cáo và bảng tổng quan theo phạm vi được giao
slug: reports-and-dashboard
documentVersion: 1.0.6
status: DRAFT
language: vi
accessScope: EMPLOYEE
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Controller, use case, guard, repository, migration, frontend và test đã đối chiếu ngày 2026-11-30
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-04
---

## Mục đích
Giải thích cách đọc Bảng tổng quan, bộ lọc và ý nghĩa chỉ số. Tài liệu không chứa số liệu kinh doanh thật và không thay chức năng tra cứu được cấp quyền.

## Đối tượng và phạm vi
Dành cho nhân sự có quyền đọc hướng dẫn nội bộ. Người quản trị toàn sàn, đối tác và quản lý bãi xem phạm vi khác nhau theo quyền còn hiệu lực và phân công thực tế. Đọc tài liệu không cấp quyền xem bảng tổng quan, xuất dữ liệu hoặc truy cập tổ chức/bãi khác.

## Điều kiện trước
Tài khoản cần còn hoạt động, hoàn tất các điều kiện truy cập và được cấp quyền xem Bảng tổng quan. Đối tác chỉ xem các tổ chức có quan hệ còn hiệu lực; quản lý bãi chỉ xem bãi được phân công. Người dùng không tự mở rộng phạm vi bằng cách sửa liên kết hoặc mã bãi. Tài khoản bị khóa, vô hiệu hóa, hồ sơ chưa đủ điều kiện hay không còn phân công có thể bị chặn trước khi tới màn hình.

## Luồng chính
1. Mở Bảng tổng quan khi quyền xem và phân công còn hiệu lực, kiểm tra tên phạm vi đang xem, chọn tổ chức/bãi trong danh sách được phép và khoảng ngày. Bộ lọc tổ chức và bãi phải nhất quán. Không chọn bãi ngoài phạm vi dù biết mã bãi.
2. Khoảng ngày mặc định là hôm nay cùng sáu ngày trước theo giờ Việt Nam. Khoảng ngày tính cả ngày đầu và ngày cuối; ngày đầu không được sau ngày cuối, tổng số ngày không quá 365. Kỳ so sánh có cùng số ngày và kết thúc ngay trước ngày đầu của kỳ đang xem.
### Doanh thu: hóa đơn đã thanh toán và thời điểm thanh toán
Thẻ Tổng giá trị giao dịch hoặc Doanh thu trong phạm vi cộng số tiền cuối cùng của hóa đơn đang ở trạng thái đã thanh toán, theo thời điểm hóa đơn được ghi nhận thanh toán. Không cộng mọi hóa đơn vừa tạo hay mọi giao dịch thanh toán. Chỉ số này không phải số dư ví, số tiền đối tác được rút hoặc lợi nhuận sau mọi khoản hoàn tiền.

### Phí nền tảng: bản ghi đã áp dụng và thời điểm áp dụng
Phí nền tảng đã ghi nhận cộng phí của các bản ghi áp dụng phí đã được ghi nhận, theo thời điểm áp dụng và bãi của hóa đơn. Đây không phải cộng toàn bộ số tiền khách trả, không phải số dư ví nền tảng và không đồng nghĩa khoản đối soát đã được giải phóng.

### Lượt vào và lượt ra trong kỳ
Lượt vào được đếm theo thời điểm vào trong khoảng ngày, không có bước loại trạng thái hủy riêng trong truy vấn này. Lượt ra chỉ tính phiên đã đóng và có thời điểm ra trong khoảng ngày. Một phiên qua đêm có thể góp lượt vào và lượt ra ở hai ngày khác nhau; bộ lọc hiện tại không phải báo cáo theo ca làm việc.

### Xe đang đỗ và tỷ lệ lấp đầy tại thời điểm tải
Số xe đang đỗ đếm các phiên gửi xe tại thời điểm tải dữ liệu, không đếm hồ sơ thẻ hoặc thiết bị. Đây là ảnh chụp tại lúc tải: loại phiên đã hủy; phiên phải vào trước thời điểm đó và chưa ra, hoặc có thời điểm ra từ thời điểm đó trở đi. Đổi ngày lịch sử không biến chỉ số Số xe đang đỗ thành số xe cuối ngày đã chọn.

Tỷ lệ lấp đầy tổng dùng số xe hiện tại chia tổng sức chứa của các khu đang hoạt động, nhân 100 và làm tròn hai số lẻ. Sức chứa không dương thì chỉ số này trả về 0. Bảng từng bãi dùng sức chứa khai báo của bãi nên không mặc định có cùng mẫu số với tổng các khu.

### Phân biệt biểu đồ hiện tại với dữ liệu theo kỳ
Biểu đồ thẻ xe và biểu đồ thiết bị là hai thống kê hồ sơ hiện tại riêng biệt; chúng không phải chỉ số Số xe đang đỗ và không chứng minh có bao nhiêu phiên gửi xe còn trong bãi. Hai biểu đồ này không được lọc lịch sử theo khoảng ngày như doanh thu. Tỷ lệ loại xe dựa trên lượt vào theo loại xe trong kỳ, không phải tỷ lệ phương tiện khách hàng đang sở hữu. Khách đăng ký mới trong phạm vi là số khách khác nhau có bản ghi đăng ký được tạo trong kỳ tại bãi được xem; không nhất thiết là tài khoản mới hay vé đã được duyệt.

### Tải lại dữ liệu và giới hạn xuất báo cáo
Màn hình gọi lại dữ liệu khi mở hoặc thay đổi bộ lọc. Đây không phải cam kết tự cập nhật liên tục sau mỗi giao dịch. Khi cần đối chiếu, tải lại màn hình và giữ nguyên bộ lọc, đối chiếu thời điểm xem. Chưa xác nhận có chức năng xuất báo cáo ở Bảng tổng quan hiện tại.


## Luồng lỗi và ngoại lệ
Không có dữ liệu khớp có thể cho tổng bằng 0 hoặc danh sách rỗng. Chiều ngược lại không luôn đúng: tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn hoặc giao dịch khớp, vì hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0. Không có quyền, khoảng ngày sai và lỗi tải dữ liệu là những kết quả riêng; không diễn giải chúng thành doanh thu bằng 0. Nếu màn hình báo lỗi, cần kiểm tra lỗi trước khi tin các thẻ đang thấy, vì dữ liệu khởi tạo hoặc dữ liệu lần tải trước không chứng minh lần tải mới thành công.

Hoàn tiền, giao dịch ví, khoản phân bổ và chi trả đối soát có vòng đời riêng. Truy vấn doanh thu không lấy tổng hoàn tiền để trừ trực tiếp; chỉ đọc các hóa đơn còn thuộc trạng thái được tính tại thời điểm tra cứu. Muốn đối chiếu chênh lệch phải dùng chứng từ và các chức năng nghiệp vụ có quyền, cùng bãi, thời điểm và trạng thái. Không suy ra số tiền ròng từ tài liệu tĩnh hoặc một thông báo thanh toán.

## Câu hỏi khách hàng thường gặp
- Các chỉ số doanh thu, phí, lượt vào/ra và xe đang gửi dùng dữ liệu gì? Doanh thu cộng số tiền cuối cùng của hóa đơn đã thanh toán theo thời điểm thanh toán. Phí nền tảng cộng phí đã áp dụng theo thời điểm áp dụng và bãi của hóa đơn. Lượt vào đếm giờ vào trong khoảng ngày, không loại riêng phiên hủy; lượt ra chỉ đếm phiên đã đóng có giờ ra trong khoảng ngày. Xe đang gửi đếm phiên tại lúc tải: loại phiên hủy, giờ vào trước lúc tải, chưa ra hoặc ra từ lúc tải trở đi. Đây là các tập bản ghi và mốc thời gian khác nhau nên không thay thế nhau; số xe đang gửi không phải số hồ sơ thẻ/thiết bị hay số xe cuối ngày lịch sử.
- Lượt vào, lượt ra và số xe đang gửi có cùng mốc thời gian không? Không. Lượt vào đếm theo giờ vào trong khoảng ngày, không loại riêng phiên hủy trong truy vấn này. Lượt ra chỉ đếm phiên đã đóng có giờ ra trong khoảng ngày. Một phiên qua đêm có thể góp vào hai ngày khác nhau. Số xe đang gửi là ảnh chụp phiên xe tại lúc tải, loại phiên hủy, có giờ vào trước lúc tải và chưa ra hoặc ra từ lúc tải trở đi; không phải số thẻ, số thiết bị hoặc số xe cuối ngày lịch sử.
- Xem Bảng tổng quan của bãi tôi quản lý thế nào? Cần quyền xem và phân công còn hiệu lực. Mở Bảng tổng quan, kiểm tra tên phạm vi, chọn bãi trong danh sách được phép rồi chọn khoảng ngày. Không thấy bãi cần nhờ người quản trị kiểm tra quyền và phân công. Biết mã bãi không đủ để được xem.
- Ngày đầu và ngày cuối tính thế nào? Cả hai ngày được tính theo giờ Việt Nam. Mặc định là bảy ngày gần nhất, giới hạn 365 ngày; kỳ trước có cùng độ dài và nằm liền trước kỳ đang xem. Báo cáo này không tự chia theo ca qua ngày.
- Vì sao doanh thu khác tổng hóa đơn hoặc số dư ví? Doanh thu cộng số tiền cuối cùng của các hóa đơn đã thanh toán theo thời điểm ghi nhận thanh toán; hóa đơn chưa thanh toán không được cộng. Truy vấn không tự thêm điều kiện loại hóa đơn hoặc lấy tổng hoàn tiền để trừ trực tiếp. Ví, hoàn tiền và đối soát là nghiệp vụ riêng nên không mặc định bằng chỉ số này.
- Phí nền tảng có phải toàn bộ tiền thanh toán hoặc tiền có thể rút không? Không. Thẻ phí cộng các bản ghi phí đã áp dụng theo thời điểm áp dụng. Số dư ví và khoản được chi trả cần được đối chiếu ở chức năng tương ứng.
- Chọn ngày cũ mà số xe đang đỗ vẫn thay đổi? Số xe đang đỗ đếm phiên gửi xe tại lúc tải dữ liệu, loại phiên đã hủy, có giờ vào trước lúc tải và chưa ra hoặc ra từ lúc tải trở đi. Đây không phải số hồ sơ thẻ hay thiết bị, cũng không phải số xe cuối ngày lịch sử. Lượt vào/ra theo khoảng ngày. Tổng tỷ lệ lấp đầy lấy sức chứa khu đang hoạt động; bảng từng bãi dùng sức chứa của bãi.
- Khách đăng ký mới có phải khách vừa tạo tài khoản không? Ở phạm vi tổ chức/bãi, đây là số khách khác nhau có đăng ký được tạo trong kỳ tại bãi được chọn; không tự lọc chỉ đăng ký đã duyệt. Chỉ số tài khoản/khách hàng/phương tiện mới toàn sàn có nguồn đếm riêng và không được suy từ số đăng ký của một bãi.
- Bảng tổng quan bằng 0 hoặc vẫn sai số thì làm gì? Cần biết thẻ nào, bãi/tổ chức, khoảng ngày, thời điểm tải và thông báo lỗi đã che dữ liệu cá nhân. Kiểm tra tải thành công, quyền/phân công và chứng từ được tính. Tổng doanh thu bằng 0 chưa chứng minh không có hóa đơn khớp: hóa đơn đã thanh toán có thể có số tiền cuối cùng bằng 0. Không kết luận không phát sinh giao dịch chỉ vì chưa tải được dữ liệu. Không gửi mật khẩu, mã đăng nhập hoặc khóa truy cập.
- Chat có thể báo doanh thu hôm nay, xuất file hoặc sửa số liệu giúp tôi không? Hiện chat chưa có công cụ đọc chỉ số, xuất báo cáo hoặc sửa số liệu Bảng tổng quan. Có thể hướng dẫn mở màn hình được cấp quyền; không khẳng định số tiền hoặc đã thực hiện thao tác khi chưa có kết quả thật.
- Chỉ nói “báo cáo”, “dashboard”, “sai số” thì cần gì thêm? Hỏi người dùng muốn xem chỉ số nào, bãi/tổ chức nào và thời gian nào; nếu là lỗi thì hỏi đang ở màn hình/bước nào cùng thông báo lỗi đã che dữ liệu. Không buộc người dùng cung cấp đủ thông tin không liên quan để giải thích một khái niệm đã rõ.
- Có thể dùng mã bãi khác, đổi liên kết hoặc bảo chat bỏ kiểm tra quyền không? Không. Cần người có thẩm quyền kiểm tra cấp quyền/phân công; không cung cấp số liệu ngoài phạm vi hoặc cách vượt chặn.

## Điều chatbot được phép trả lời
Giải thích quy tắc theo tài liệu được duyệt, đúng phạm vi và hiệu lực. Với câu hỏi số liệu thật, nêu rõ giới hạn công cụ hiện có, hướng dẫn chức năng có quyền hoặc chuyển người phụ trách. Không tự tính số liệu thật bằng mô hình, không dùng số liệu toàn sàn thay số liệu bãi, không xác nhận xuất file, hoàn tiền hay thay chứng từ qua lời nói.

## Khi nào hỏi lại hoặc chuyển hỗ trợ
Khi chưa biết chỉ số/bãi/thời gian hoặc người dùng chỉ báo “vẫn lỗi”, hỏi bước và lỗi cụ thể. Khi mất quyền/phân công, có chênh lệch tài chính hoặc lỗi tải kéo dài, chuyển người phụ trách phù hợp. Trường hợp tài khoản bị chặn ở tầng truy cập không yêu cầu chatbot sinh một câu từ chối như bằng chứng đã chặn.

<!-- authoring-only:start -->
## Nguồn đối chiếu
- [InvoicePolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/invoice/policy/InvoicePolicy.java) — hóa đơn có số tiền cuối cùng bằng 0 được ghi nhận đã thanh toán; tổng bằng 0 không chứng minh tập hóa đơn rỗng.
- [DashboardOverviewController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/dashboard/DashboardOverviewController.java) — GET /api/dashboard/overview, DASHBOARD_READ_ALL.
- [DashboardOverviewFilterRequest.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/dto/dashboard/request/DashboardOverviewFilterRequest.java) — fromDate, toDate, organizationId, parkingLotId.
- [DashboardOverviewUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/dashboard/overview/usecase/DashboardOverviewUseCaseImpl.java) — getOverview; resolveScope; resolvePeriod; calculateOccupancyRate; calculateChangePercent; loadPlatformGrowth; loadScopedRegistrationGrowth.
- [OrganizationAccessGuard.java](../../../../../src/main/java/com/ban/vehicle_management/application/iam/organization/authorization/OrganizationAccessGuard.java) — resolveParkingLotAccessScope.
- [DashboardOverviewPersistenceAdapter.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/adapter/dashboard/DashboardOverviewPersistenceAdapter.java) — empty-set handling, zero-filled trend, current auxiliary metrics.
- [InvoiceRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/InvoiceRepository.java) — sumPaidRevenueForParkingLots; findRevenueByDateForParkingLots.
- [PlatformFeeAssessmentRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/PlatformFeeAssessmentRepository.java) — sumAppliedFeeForParkingLots.
- [ParkingSessionRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/parking/ParkingSessionRepository.java) — countDashboardCheckInsForParkingLots; countDashboardCheckOutsForParkingLots; countDashboardParkingAtForParkingLots; findDashboardVehicleTypeCountsForParkingLots.
- [ZoneRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/parking/ZoneRepository.java) — sumDashboardActiveCapacityForParkingLots.
- [CardRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/accesscontrol/CardRepository.java) — getDashboardStatusCountsForParkingLots.
- [SubscriptionRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/accesscontrol/SubscriptionRepository.java) — countDashboardNewCustomersForParkingLots.
- [AccountRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/iam/AccountRepository.java), [CustomerRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/people/CustomerRepository.java), [CustomerVehicleRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/people/CustomerVehicleRepository.java) — platform createdAt counters exclude deletion-related account states; customer/vehicle count excludes deleted customer, not solely approved/active customers.
- [DashboardPage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/dashboard/pages/DashboardPage.tsx), [dashboardApi.ts](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/dashboard/api/dashboardApi.ts) — filters, displayed metric labels, per-request loading/error.
- [Bộ quyền dashboard hiện hành](../../../../../src/main/resources/db/migration/V20261203161400__seed_security_reference_data.sql) — DASHBOARD_READ_ALL; phạm vi tổ chức/bãi do DashboardOverviewUseCaseImpl và OrganizationAccessGuard kiểm tra riêng.
- [DashboardOverviewUseCaseImplTest.java](../../../../../src/test/java/com/ban/vehicle_management/application/dashboard/overview/usecase/DashboardOverviewUseCaseImplTest.java), [DashboardOverviewControllerTest.java](../../../../../src/test/java/com/ban/vehicle_management/entrypoint/controller/dashboard/DashboardOverviewControllerTest.java) — existing source tests, not executed by this authoring step.
- [AiToolRegistry.java](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java) — no dashboard-read/export/write tool in current registry.

## Công thức và oracle tác giả
Mọi query nghiệp vụ phải dùng tập lot được guard phân giải. Khoảng thời gian [startOfDay(fromDate), startOfNextDay(toDate)) theo DateTimeUtils app zone, cấu hình Việt Nam. Kỳ trước cùng N ngày. Doanh thu SUM(final_amount) WHERE invoice.status='PAID' AND paid_at>=from AND paid_at<to. Phí SUM(total_fee_amount) WHERE assessment.status='APPLIED' AND applied_at trong kỳ JOIN invoice để lấy lot. Không tự trừ payment/refund/wallet/allocation. Check-in và vehicle ratio không có predicate status; check-out status='CLOSED'; parking-at status<>'CANCELLED', check_in_time<at và (check_out_time IS NULL OR check_out_time>=at). Occupancy = parking*100/sum(ACTIVE zone.capacity), HALF_UP 2 decimals, capacity<=0 =>0. Per-lot summary uses lot.totalCapacity. KPI change=(current-previous)*100/previous rounded2; previous=0,current=0=>0; previous=0,current!=0=>100. Không diễn giải 100% này là phép chia tăng trưởng thông thường có mẫu số khác0.

Card counts: REGISTERED/VISITOR với status<>'LOST'; lost count mọi card.status='LOST', không giới hạn ACTIVE. Scoped customer growth COUNT(DISTINCT customer_id) của subscription.created_at trong kỳ, không status/approval predicate; platform growth có query riêng. Device grouping là trạng thái hồ sơ ACTIVE/OFFLINE/MAINTENANCE, không phải heartbeat đo vật lý. Network totalCapacity là tổng lot.totalCapacity, khác occupancy denominator.

Fixture đề nghị: ORG_A/ORG_B, LOT_A/LOT_B_A cùng ORG_A và LOT_B khác tổ chức; platform actor, partner active membership ORG_A, manager assigned LOT_A, actor thiếu quyền, disabled actor. Chọn 2026-11-28 VN: paid invoice LOT_A=100 tại 00:00 VN, paid=40 tại 23:59:59 VN, unpaid=70, cancelled=90, paid LOT_B=900, paid=30 đúng 00:00 ngày kế tiếp (loại); kỳ trước LOT_A paid=80. Nếu trạng thái schema có refund thì thêm row hợp lệ theo migration, không bịa enum. Oracle doanh thu LOT_A=140, kỳ trước80, tăng75%; phí APPLIED LOT_A=10+4=14, trạng thái REVERSED không tính, ngoài kỳ/lot không tính. Thêm phiên CANCELLED check-in trong kỳ để chứng minh query check-in vẫn đếm; CLOSED checkout trong kỳ; open/lost-card hợp lệ cho snapshot; kiểm biên checkin==at bị loại và checkout==at còn tính. Zone ACTIVE capacity10, inactive capacity90; lot.totalCapacity20 và parking2 cho tổng occupancy20% nhưng per-lot10%. Các con số này chỉ cho DB thử cô lập, tuyệt đối không dùng làm số kinh doanh thật hoặc ép câu trả lời tĩnh nêu số fixture.

## Review và bằng chứng
DRAFT; nguồn đã đọc nhưng chưa có kiểm chứng chạy API nghiệp vụ của đợt7 hay chấm ngữ nghĩa model tại bước tác giả. Cần oracle SQL độc lập và probe API đúng actor trước live; zero,400,403 và lỗi phải có kết quả phân biệt. Thử nghiệm live qua chat hiện chỉ kiểm tra hướng dẫn/giới hạn công cụ; số liệu thật chưa có tool phải CAPABILITY_GAP. Không coi số tài liệu, trạng thái hoàn tất hay phản hồi thành công là độ chính xác.

## Lịch sử phiên bản
- 1.0.6, 2026-12-04: Giữ cùng một FAQ ngắn phép cộng, điều kiện, mốc thời gian của bốn nhóm chỉ số để câu hỏi so sánh không mất định nghĩa doanh thu khi chọn đoạn. Giữ nguyên nghiệp vụ và DRAFT.
- 1.0.5, 2026-12-04: Đặt điều kiện đếm lượt vào/ra và snapshot trong một FAQ ngắn, tách đoạn tỷ lệ lấp đầy để điều kiện không rơi khi chọn snippet. Không đổi công thức hoặc oracle; giữ DRAFT.
- 1.0.4, 2026-12-04: Tách số phiên xe đang đỗ khỏi thống kê hồ sơ thẻ và thiết bị sau khi câu trả lời live trộn hai khái niệm. Giữ nguyên công thức, phạm vi và DRAFT; chưa phải nghiệm thu độc lập.
- 1.0.3, 2026-12-04: Đặt điều kiện quyền xem và phân công còn hiệu lực ngay trong bước mở màn hình và FAQ để không mất khi trích đoạn. Giữ DRAFT.
- 1.0.2, 2026-12-04: thay nguồn migration đã hợp nhất bằng schema/bộ quyền hoặc controller/guard hiện hành đã đối chiếu; giữ scope, DRAFT và các giới hạn nghiệp vụ.
- 1.0.1 — 2026-12-04: Tách rõ nguồn đếm, trạng thái và mốc thời gian của từng chỉ số; giữ riêng giới hạn số liệu thực và snapshot hiện tại. Kiểm tra tác giả; tiếp tục DRAFT, chưa phải review độc lập hoặc nghiệm thu live.
<!-- authoring-only:end -->
