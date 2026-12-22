<!--
title: Ca làm, phân công và quyền vận hành bãi
slug: shifts-and-operational-workflows
documentVersion: 1.1.0
status: DRAFT
language: vi
accessScope: EMPLOYEE
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Code backend, policy, repository, migration, test và giao diện đã đối chiếu ngày 2026-11-29
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-21
-->

# Ca làm, phân công và quyền vận hành bãi

## Mục đích
Ca làm, phân công và quyền vận hành bãi.

## Đối tượng và phạm vi
Hướng dẫn nội bộ cho nhân sự vận hành trong phạm vi được giao. Không chứa mã QR đang dùng, khóa thiết bị, bí mật ký mã, cấu hình riêng hay dữ liệu người thật. Nguồn này không mở công khai toàn bộ quy trình nội bộ chỉ vì có nội dung giải thích cho người dùng.

## Điều kiện trước
Dành cho người có quyền đọc tri thức nội bộ. Trước thao tác cần xác định đúng bãi/ngày/ca và quyền tác vụ; nhân sự, tài khoản, bãi và cổng phải đáp ứng trạng thái được phép. Quyền theo ca, phân công bãi và quyền thao tác phải được kiểm tra riêng.

## Luồng chính
1. Phân công nhân viên vào đúng bãi trước khi xếp ca. Quyền quản lý bãi và phân công trực ca là hai phạm vi khác nhau.
2. Tạo mẫu ca gồm tên, giờ bắt đầu, kết thúc. Giờ kết thúc nhỏ hơn giờ bắt đầu là qua đêm. Các mẫu đang hoạt động cùng bãi không chồng giờ; mẫu của bãi khác độc lập.
3. Chọn bãi, tuần và Sinh lịch tuần. Hệ thống tạo các ca DRAFT còn thiếu theo mẫu đang dùng, không tự xếp người, không thay đổi ca/phân công đã có khi sinh lại.
4. Chọn từng ca và thêm nhân viên khả dụng thủ công. Nhân viên phải hoạt động, có vai trò vận hành và phân công vào bãi bao phủ toàn bộ ca. Người đã được chọn không còn trong danh sách thêm; gỡ phân công sẽ cho chọn lại nếu còn đủ điều kiện. Chặn trùng ca trong cùng bãi, kiểm tra lại tại backend khi lưu. Không chọn cổng trực, không cần quy tắc roster.
5. Nhân sự tối thiểu mỗi ca bằng tổng làm tròn lên (số làn hoạt động / 2) ở từng cổng hoạt động trong khu hoạt động. Có thể thêm vượt tối thiểu. Dưới tối thiểu hiển thị cảnh báo; duyệt cần xác nhận thiếu người.
6. Duyệt ca hoặc lịch tuần chuyển DRAFT thành SCHEDULED và gửi thông báo. Nhân viên xem Ca trực của tôi. Người được phân công có SHIFT_OPEN_OWN mở ca trong thời gian ca; quản lý có SHIFT_UPDATE_ALL thao tác trong phạm vi được phép.
7. Mỗi bãi chỉ có một ca OPEN. Trước ca tiếp theo cần đóng ca trước. Nhân viên được phân công hoặc quản lý có quyền dùng Đóng ca trực, nhập tiền cuối ca không âm và ghi chú. Không tự đóng ca theo đồng hồ.

## Ngoại lệ và giới hạn
- Kiểm tra ca chồng giờ theo thời điểm bắt đầu/kết thúc thực, gồm ca qua đêm và ca sát hai tuần. Hai ca tiếp giáp được phép. Ca CANCELLED không gây xung đột.
- Thay mẫu không tự đổi thời gian ca đã sinh. Ca cũ được giữ nguyên để tránh đổi lịch người đã phân công. Mẫu/ca cũ chồng giờ cần được người có quyền điều chỉnh hoặc hủy; không tự xóa lịch sử.
- Không còn áp dụng giới hạn số ca, ngày nghỉ hay số giờ từ quy tắc roster cũ. Không mô tả có tự phân công, 21 ca/tuần cố định hoặc bắt buộc hai người/hai cổng.
- Phân công không tự cấp quyền check-in, thanh toán hay quyền bãi khác. Ca CLOSED không cấp quyền vận hành theo ca. Đóng ca không phải chứng nhận đã đối soát mọi khoản thu.
- Chưa có chấm công hoặc tính lương. Chat chỉ giải thích, không tạo/duyệt/đóng ca hay ghi tiền thay người có quyền.

## Nguồn kiểm chứng
- `application/operations/shift/usecase/ShiftUseCaseImpl.java`
- `application/operations/shiftassignment/usecase/ShiftAssignmentUseCaseImpl.java`
- `application/operations/shifttemplate/usecase/ShiftTemplateUseCaseImpl.java`
- `features/employees/pages/ShiftSchedulePage.tsx`
