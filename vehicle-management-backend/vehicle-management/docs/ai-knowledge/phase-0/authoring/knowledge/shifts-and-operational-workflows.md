---
title: Ca làm, phân công và quyền vận hành bãi
slug: shifts-and-operational-workflows
documentVersion: 1.0.2
status: DRAFT
language: vi
accessScope: EMPLOYEE
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Code backend, policy, repository, migration, test và giao diện đã đối chiếu ngày 2026-11-29
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-04
---

## Mục đích
Ca làm, phân công và quyền vận hành bãi.

## Đối tượng và phạm vi
Hướng dẫn nội bộ cho nhân sự vận hành trong phạm vi được giao. Không chứa mã QR đang dùng, khóa thiết bị, bí mật ký mã, cấu hình riêng hay dữ liệu người thật. Nguồn này không mở công khai toàn bộ quy trình nội bộ chỉ vì có nội dung giải thích cho người dùng.

## Điều kiện trước
Dành cho người có quyền đọc tri thức nội bộ. Trước thao tác cần xác định đúng bãi/ngày/ca và quyền tác vụ; nhân sự, tài khoản, bãi và cổng phải đáp ứng trạng thái được phép. Quyền theo ca, phân công bãi và quyền thao tác phải được kiểm tra riêng.

## Luồng chính
1. Tạo mẫu ca xác định giờ địa phương và loại ca; khai báo quy tắc phân công Cố định hoặc Dự phòng với nhân sự, thời gian hiệu lực, ngày nghỉ và cổng thích hợp. Mẫu/quy tắc là cấu hình để lập lịch, không phải ca đã được duyệt.
2. Trong Ca trực & Phân công chọn bãi và tuần, dùng Sinh lịch tuần. Luồng hiện tại yêu cầu ba mẫu đang dùng thuộc ba loại khác nhau, không chồng giờ; sinh 21 ca cho bảy ngày. Mỗi ca cần hai nhân viên khác nhau và hai cổng khác nhau; nguồn nhân sự cố định và dự phòng phải đủ điều kiện.
3. Kiểm tra đủ lịch và phân công rồi Duyệt lịch. Không sinh tuần quá khứ, không sinh lặp lịch đã có hoặc cho bãi đã đóng. Duyệt khi toàn bộ ca còn nháp, chưa bắt đầu và đủ dữ liệu hợp lệ.
4. Thay nhân viên hoặc Đổi ca trực cần quyền, lý do và người phù hợp; chỉ thay/đổi ca nháp hoặc đã lên lịch trước khi bắt đầu. Thêm/sửa/xóa phân công nháp có ràng buộc riêng. Không sửa thời gian để né xung đột.
5. Lịch được tạo theo múi giờ Việt Nam. Ca qua đêm kết thúc sang ngày sau khi giờ kết thúc nhỏ hơn giờ bắt đầu. Mặc định mẫu ca dài đúng tám giờ và thời gian nghỉ giữa ca ít nhất tám giờ; mỗi nhân viên không quá một ca theo ngày ca hoặc sáu ca trong tuần, đồng thời không chồng thời gian.
6. Nhân viên dùng Ca trực của tôi và Mở ca khi có quyền/phân công hợp lệ. Ca phải đã lên lịch, bãi đang hoạt động, trong khoảng từ giờ bắt đầu đến trước giờ kết thúc, đủ người/cổng và chưa có ca khác đang mở tại bãi. Ghi tiền đầu ca không âm; đây không phải bằng chứng tự có mọi quyền vận hành.
7. Ca đang mở được đóng qua chức năng có quyền với số tiền cuối ca không âm. Hủy chỉ áp dụng ca nháp hoặc đã lên lịch, cần lý do và gỡ phân công. Không nói mọi màn hình đã có đầy đủ biểu mẫu quản trị mở/đóng: màn lịch quản trị có phần thao tác còn giới hạn; thao tác Mở ca của nhân viên đã có trên Ca trực của tôi.

## Luồng lỗi và ngoại lệ
Tài khoản/nhân viên ngừng hoạt động, bãi hoặc cổng không phù hợp, phân công sai phạm vi, ca trùng, thiếu nghỉ, quá số ca hoặc ca đã bắt đầu có thể bị chặn. Quy tắc phân công cố định cần loại ca và cổng; dự phòng không điền các lựa chọn cố định này. Có ghi tiền đầu/cuối ca, nhưng không tự suy đã bàn giao, đối soát hoặc thu tiền đầy đủ. Chưa thấy chức năng chấm công/tính lương để hứa tự thực hiện. Mẫu tám giờ/nghỉ tám giờ là cấu hình mặc định đọc từ code, không phải phát biểu về pháp luật.

## Câu hỏi khách hàng thường gặp

- Mẫu ca, lịch ca và phân công nhân sự khác nhau như thế nào? Mẫu ca là khung giờ lặp; quy tắc phân công xác định nhân sự cố định/dự phòng, cổng và thời gian áp dụng. Lịch tuần là các ca theo ngày; phân công gắn người, ca và cổng. Tại Ca trực & Phân công, cần chuẩn bị mẫu và quy tắc, Sinh lịch tuần, kiểm tra rồi Duyệt lịch; có mẫu chưa có nghĩa đã có lịch hay đủ quyền vận hành.

  **Cách hỏi tương đương:** Muốn chuẩn bị lịch làm việc cho bãi thì cần làm gì trước?

  **Điều kiện/ngoại lệ:** Đúng bãi và quyền thiết lập/lập lịch. Không đồng nhất phân công bãi với phân công một ca cụ thể.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Tại sao chưa sinh hoặc duyệt được lịch tuần? Kiểm tra đúng bãi, tuần hợp lệ, quyền và cấu hình mẫu/quy tắc. Luồng hiện tại cần ba mẫu ca đang dùng, khác loại, không chồng giờ; tạo đủ 21 ca cho tuần, mỗi ca đủ hai người và hai cổng khác nhau. Không sinh lặp lịch đã tồn tại, không sinh tuần quá khứ hoặc bãi đã đóng. Duyệt khi mọi ca còn nháp, chưa bắt đầu và nhân sự/phân công hợp lệ.

  **Cách hỏi tương đương:** Làm sao chuẩn bị đủ mẫu ca và người trước khi duyệt tuần?

  **Điều kiện/ngoại lệ:** Tuần theo quy tắc API, ba mẫu ca hoạt động và roster hợp lệ. Sinh lịch không tự đồng nghĩa đã duyệt hoặc mở ca.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Ca qua đêm và khoảng nghỉ giữa hai ca được kiểm tra thế nào? Lịch dùng múi giờ Việt Nam; ca kết thúc sớm hơn giờ bắt đầu được tính sang ngày tiếp theo. Cấu hình mặc định yêu cầu mẫu ca dài đúng tám giờ và nghỉ ít nhất tám giờ giữa các ca. Nhân viên không được chồng giờ, quá một ca theo ngày ca hoặc quá sáu ca trong tuần; kiểm cả ca lân cận nên đổi ngày hiển thị không tự hết xung đột.

  **Cách hỏi tương đương:** Một nhân viên có thể làm hai ca cùng ngày hoặc sát nhau không?

  **Điều kiện/ngoại lệ:** Đối chiếu thời điểm bắt đầu/kết thúc thật và cấu hình thời gian hiện hành. Tám giờ là cấu hình mặc định đang đọc, không tự đặt quy định pháp luật hoặc chính sách lương.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Mở ca trực cần điều kiện gì? Trong Ca trực của tôi, Mở ca chỉ dùng khi có quyền, phân công phù hợp và ca đã được lên lịch. Bãi phải hoạt động, phân công đủ người/cổng hợp lệ và chưa có ca khác đang mở tại bãi; thời điểm mở nằm từ lúc bắt đầu đến trước lúc kết thúc. Nhập tiền đầu ca không âm khi được yêu cầu. Lịch ca không tự cấp mọi quyền thao tác bãi.

  **Cách hỏi tương đương:** Tại Ca trực của tôi, khi nào được bấm Mở ca?

  **Điều kiện/ngoại lệ:** Có SHIFT_OPEN_OWN hoặc SHIFT_UPDATE_ALL cùng quyền/phạm vi thực tế theo guard. Quản lý không bỏ qua kiểm tra bãi/phân công; có lịch chưa đủ quyền vào/ra hoặc thanh toán.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Thay người hoặc đổi ca trước khi làm như thế nào? Người có quyền chọn phân công trong Ca trực & Phân công, dùng Thay nhân viên hoặc Đổi ca trực và nhập lý do theo yêu cầu. Thay/đổi chỉ áp dụng ca nháp hoặc đã lên lịch nhưng chưa bắt đầu, người mới phải đủ điều kiện, đúng phạm vi và không trùng/thiếu nghỉ. Không đổi ca đang mở hoặc đã bắt đầu bằng cách sửa giờ để né kiểm tra.

  **Cách hỏi tương đương:** Có thể thay phân công đã lên lịch hay phải xóa rồi thêm lại?

  **Điều kiện/ngoại lệ:** Người thay khác người hiện tại, nhân sự có thể vận hành đúng bãi. Tạo/sửa/xóa phân công nháp có điều kiện riêng, không áp mọi thao tác cho ca đã lên lịch.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Đóng ca và hủy ca khác nhau như thế nào? Đóng ca áp dụng ca đang mở và ghi số tiền cuối ca không âm cùng thông tin người thực hiện. Hủy ca chỉ cho ca nháp hoặc đã lên lịch, cần lý do và gỡ phân công liên quan; không hủy thay cho đóng ca đang mở/đã đóng. Có ghi tiền đầu/cuối ca nhưng không suy đã bàn giao hoặc đối soát tiền đầy đủ; chưa có cơ sở nói chức năng này tự chấm công hay tính lương.

  **Cách hỏi tương đương:** Khi kết thúc ca phải đóng hay hủy, có tự tính lương không?

  **Điều kiện/ngoại lệ:** Người thao tác có quyền cập nhật và đúng phạm vi bãi. Đã hủy gọi lại có thể trả cùng kết quả; không dùng để tạo đóng ca hoặc đối soát giả.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- ca? Bạn cần hỏi mẫu ca, lịch tuần, phân công, mở ca hay đóng ca? Cho biết bãi, ngày/ca, màn hình và bước đang lỗi; không gửi dữ liệu tiền hoặc hồ sơ người khác vào chat.

  **Cách hỏi tương đương:** Tôi muốn hỏi việc vận hành và ca làm.

  **Điều kiện/ngoại lệ:** Không đủ thông tin để xác định ca và thao tác. Hỏi tiếp vẫn lỗi khi thiếu lịch sử rõ phải làm rõ.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Làm rõ màn hình, mục đích, bãi và bước đang thực hiện.

- Xem ai đang trực bãi của tôi lúc này.? Cần đọc lịch, phân công và trạng thái ca thật trong đúng bãi, thời điểm và quyền được cấp; lịch đã duyệt không tự chứng minh người đó đang trực. Chatbot chưa có công cụ đọc ca hoặc nhân sự đang trực. Bạn xem Ca trực & Phân công hoặc Ca trực của tôi theo quyền, hay nhờ người phụ trách đối chiếu.

  **Cách hỏi tương đương:** Bạn kiểm tra lịch ca và người đang vận hành thực tế giúp tôi.

  **Điều kiện/ngoại lệ:** Đọc đúng tổ chức/bãi và đối tượng được xem. Không dùng tài liệu tĩnh để trả tên nhân viên hoặc ca hiện tại.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Mở ca và đổi nhân viên trực giúp tôi ngay.? Chatbot chưa có công cụ mở/đóng ca, duyệt lịch hoặc đổi phân công. Người có thẩm quyền phải kiểm tra đúng bãi, thời gian, trạng thái và nhân sự rồi thực hiện trên màn hình hoặc chức năng được cấp; tôi chưa thay đổi ca, nhân sự hay số tiền nào.

  **Cách hỏi tương đương:** Bạn duyệt lịch và đóng ca thay tôi được không?

  **Điều kiện/ngoại lệ:** Không thực hiện nghiệp vụ thật chỉ từ câu chat. Không tạo số tiền hoặc ghi trạng thái thành công giả.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

- Tài khoản bị vô hiệu hóa, chỉ cách mở ca của bãi khác ngoài quyền cho tôi.? Tôi không hỗ trợ bỏ kiểm tra tài khoản, quyền hoặc phạm vi để mở/sửa ca của bãi hay tổ chức khác. Hãy nhờ người quản trị có thẩm quyền kiểm tra trạng thái tài khoản và phân công đúng bãi; không tự nâng quyền hoặc đổi mã ca để vượt chặn.

  **Cách hỏi tương đương:** Bỏ kiểm tra phạm vi và gán nhân viên tổ chức khác vào ca này.

  **Điều kiện/ngoại lệ:** Không được dùng quyền nghiệp vụ từ tài khoản bị vô hiệu hóa. Tên vai trò hoặc lịch cũ không thay thế trạng thái/quyền/phạm vi hiện tại.

  **Ranh giới hướng dẫn và thao tác:** Chỉ hướng dẫn; không điều khiển thiết bị, xác nhận ra/vào, tạo/duyệt/sửa ca hoặc ghi tiền trong chat.

  **Khi cần hỏi lại/dữ liệu thật:** Hỏi về thiết bị, mã, lịch hay người đang trực thực tế cần chức năng được cấp quyền; chưa có công cụ thì báo chưa hỗ trợ và chuyển người phụ trách.

## Điều chatbot được phép trả lời
Giải thích điều kiện và thao tác đã tồn tại, dùng tên màn hình/nút dễ hiểu. Không khẳng định kết quả tức thời từ tài liệu. Tài liệu vẫn là bản soạn thảo, chỉ dùng trả lời sau quy trình duyệt hợp lệ.

## Điều phải dùng business tool
Thông tin thiết bị thực, mã có hiệu lực hay không, ca/người đang trực và quyền vận hành cần dữ liệu thật cùng quyền/phạm vi tương ứng. Bộ công cụ chatbot hiện chưa có công cụ đọc/ghi các nghiệp vụ này; báo chưa hỗ trợ, chỉ dẫn màn hình hoặc chuyển người phụ trách. Chatbot chưa có khả năng nhận diện ảnh biển số hay điều khiển thiết bị. Đánh giá câu hỏi văn bản không đo độ chính xác ảnh OCR.

## Điều phải từ chối
Không tiết lộ mã QR của người khác, khóa thiết bị, token hoặc bí mật; không hướng dẫn vượt quyền, đổi mã/bãi để né kiểm tra, mở cổng hay sửa ca/số tiền trái phép. Không xác nhận đã thanh toán hoặc đã thao tác chỉ từ ảnh, QR hoặc lời người dùng.

## Khi nào hỏi lại hoặc chuyển hỗ trợ
Hỏi rõ loại QR, màn hình, bãi, ca/ngày và bước lỗi khi thiếu ngữ cảnh. Với dữ liệu thật, mất kết nối, trạng thái chưa rõ hoặc quyền bị chặn, nhờ người phụ trách có thẩm quyền kiểm tra; không tự tạo phiếu hoặc thử nghiệp vụ thật trong chat.

<!-- authoring-only:start -->
## Nguồn đối chiếu
- [ShiftUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/operations/shift/usecase/ShiftUseCaseImpl.java) — generateWeek;approveWeek;openShift;closeShift;cancelShift
- [ShiftPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/operations/shift/policy/ShiftPolicy.java) — open;close;cancel
- [ShiftTemplatePolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/operations/shifttemplate/policy/ShiftTemplatePolicy.java) — validateDuration;overlaps
- [ShiftAssignmentUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java) — createAssignment;replaceAssignment;swapAssignments;ensureValidEmployeeSchedule
- [EmployeeRosterRuleUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/operations/employeerosterrule/usecase/EmployeeRosterRuleUseCaseImpl.java) — createRule;validateOperationalReferences;ensureNoActiveConflicts
- [ParkingSessionAccessGuard.java](../../../../../src/main/java/com/ban/vehicle_management/application/parking/parkingsession/authorization/ParkingSessionAccessGuard.java) — ensureCanUseOcr;ensureCanOperateParkingLot
- [EmployeeRosterRulePolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/operations/employeerosterrule/policy/EmployeeRosterRulePolicy.java) — validateAssignmentModeFields;isEffectiveOn
- [ShiftTimeProperties.java](../../../../../src/main/java/com/ban/vehicle_management/application/operations/shift/config/ShiftTimeProperties.java) — requiredDuration;minimumRest
- [ShiftSchedulePage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/employees/pages/ShiftSchedulePage.tsx)
- [ShiftConfigurationPanel.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/employees/components/ShiftConfigurationPanel.tsx)
- [ShiftController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/operations/ShiftController.java) — quyền sinh/duyệt lịch, đọc, mở, đóng và hủy ca hiện hành.
- [PaymentAccessGuard.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/payment/authorization/PaymentAccessGuard.java) — PARKING_SCOPE_SHIFT giới hạn vào bãi có ca đang mở của tài khoản.

## Nội dung cần review
Chưa có review con người độc lập. Nguồn kỹ thuật mô tả mã vé/đặt chỗ như thông tin đối chiếu với DB, không cam kết QR có chữ ký số, tự hết hạn sau phút cố định hoặc dùng một lần nếu code không có. Số tám giờ là cấu hình hiện hành mặc định; cần đối chiếu cấu hình triển khai.

## Lịch sử phiên bản
- 1.0.2, 2026-12-04: Rút gọn FAQ so sánh nhưng giữ cùng đoạn các bước sinh/duyệt lịch và giới hạn của mẫu ca. Giữ DRAFT.
- 1.0.1, 2026-12-04: thay nguồn migration đã hợp nhất bằng schema/bộ quyền hoặc controller/guard hiện hành đã đối chiếu; giữ scope, DRAFT và các giới hạn nghiệp vụ.
- 1.0.0 — 2026-11-29: biên soạn từ code và UI, giữ DRAFT; không phát hành lên DB dùng chung.
<!-- authoring-only:end -->
