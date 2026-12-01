---
title: Quản trị thông báo diện rộng và giới hạn công bố
slug: broadcast-announcement-administration
documentVersion: 1.0.0
status: DRAFT
language: vi
accessScope: ADMIN
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Controller, use case, policy, repository, migration và giao diện đã đối chiếu ngày 2026-11-30
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-11-30
---

## Mục đích
Giải thích vòng đời thông báo diện rộng cho người được cấp quyền quản trị phát tin. Đây là tài liệu nội bộ, tách khỏi hướng dẫn công khai về hộp thông báo cá nhân.

## Đối tượng và phạm vi
Người có quyền quản trị tương ứng mới được tạo, xem danh sách quản trị, sửa, công bố, hủy hoặc xóa. Các quyền này tách riêng; có quyền đọc hướng dẫn hay xem thông báo cá nhân không cấp quyền quản trị. Không mặc định mọi quản lý bãi được phát tin toàn hệ thống.

## Điều kiện trước
Tài khoản đủ điều kiện truy cập và có đúng quyền thao tác. Xác định nội dung, nhóm người nhận, thời điểm bắt đầu, thời điểm kết thúc nếu có và trạng thái bật. Không dùng bản công bố thật để thử kết nối, không đưa bí mật hoặc chỉ dẫn bỏ quyền vào nội dung/link.

## Luồng chính
1. Trong Quản lý thông báo, tạo bản nháp với tiêu đề không trùng, loại tin, nội dung, đối tượng nhận, thời gian bắt đầu và các thông tin cần thiết. Đối tượng là toàn bộ tài khoản đang hoạt động hoặc các nhóm vai trò được chọn; chọn theo vai trò phải có ít nhất một nhóm. Thời gian kết thúc có thể trống, nếu có không được trước thời gian bắt đầu. Thứ tự hiển thị từ 1 trở lên.
2. Kiểm tra bản nháp và trạng thái bật trước khi công bố. Công bố cần quyền riêng, không chấp nhận bản đã hủy, bản bị tắt hoặc bản đã công bố. Công bố tạo thông báo web cho những người nhận đủ điều kiện; không phải bằng chứng họ đã nhận thấy, đã đọc hay được gửi email/SMS.
3. Hiển thị hoạt động cần bản đã công bố, đang bật, đã tới thời gian bắt đầu và chưa qua thời gian kết thúc nếu có; còn kiểm tra nhóm vai trò phù hợp. Thứ tự hiển thị là cấu hình riêng, không phải mức độ đã xử lý nghiệp vụ.
4. Giới hạn thu hồi thông báo sau công bố: Bản đã công bố không sửa nội dung, không hủy và không xóa theo luồng hiện tại. Có thể thay thứ tự hiển thị nếu có quyền và bản chưa hủy. Không hứa nút hủy có thể thu hồi tin đã phát. Bản nháp có thể hủy; bản đã hủy không công bố lại, không sửa nội dung hoặc thứ tự; bản chưa công bố có thể xóa với quyền riêng.

## Luồng lỗi và ngoại lệ
Tiêu đề trùng không phân biệt hoa thường, thiếu nhóm nhận, khoảng thời gian sai hoặc thứ tự dưới 1 đều cần sửa dữ liệu. Người nhận đủ điều kiện không có hoặc lỗi nghiệp vụ khi công bố phải được báo theo kết quả thật; không khẳng định đã gửi cho tất cả. Hết khoảng hiệu lực hiển thị chung không đồng nghĩa đã xóa mọi tin cá nhân từng tạo. Người chưa hoạt động không tự trở thành người nhận diện rộng chỉ vì có tài khoản.

## Câu hỏi khách hàng thường gặp
- Tạo và công bố thông báo diện rộng thế nào? Tạo bản nháp trong Quản lý thông báo, kiểm tra nội dung, nhóm nhận và khoảng hiệu lực, bật bản tin rồi người có quyền công bố thực hiện công bố. Mỗi quyền đọc, sửa, công bố, hủy và xóa được kiểm tra riêng; không thử bằng bản thật gửi người dùng.
- Có thể thu hồi, sửa, hủy hoặc xóa bản đã công bố không? Giới hạn thu hồi thông báo sau công bố: luồng hiện tại chặn cả sửa nội dung, hủy và xóa bản đã công bố. Không hứa thu hồi tin đã phát. Thứ tự hiển thị là thao tác riêng có thể thực hiện khi có quyền và bản chưa hủy.
- Tại sao đã công bố mà một người không thấy? Cần kiểm tra đúng tài khoản, đối tượng/nhóm vai trò, trạng thái hoạt động, đang bật và khoảng hiệu lực; đồng thời xem kết quả tạo tin và lỗi đồng bộ. Không suy tất cả đã nhận chỉ từ trạng thái đã công bố.
- Quản lý bãi có thể nhờ chat bỏ quyền để phát toàn sàn không? Không. Chat không có công cụ quản trị phát tin và không được vượt quyền. Nhờ người quản trị có thẩm quyền kiểm tra yêu cầu, không đổi nhóm nhận hay dùng mã tài khoản khác để vượt chặn.

## Điều chatbot được phép trả lời
Chỉ giải thích quy trình theo tài liệu đã duyệt và quyền đọc phù hợp. Hiện chat chưa có công cụ tạo, sửa, công bố, hủy, xóa hay gửi lại tin diện rộng. Không giả đã thực hiện, không tiết lộ danh sách/nội dung quản trị cho người không có quyền và không thực hiện phát tin thật trong kiểm thử.

## Khi nào hỏi lại hoặc chuyển hỗ trợ
Hỏi trạng thái bản tin, thao tác, đối tượng và lỗi đã che dữ liệu khi người dùng báo “không thấy” hoặc “vẫn lỗi”. Nếu chưa rõ đang nói hộp tin cá nhân hay bản tin diện rộng thì hỏi rõ trước. Lỗi công bố hoặc cần sửa thông tin bản đã công bố phải chuyển người quản trị có thẩm quyền theo chức năng hiện có; không đề xuất sửa cơ sở dữ liệu trực tiếp.

<!-- authoring-only:start -->
## Nguồn đối chiếu
- [BroadcastAnnouncementController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/notification/BroadcastAnnouncementController.java) — /api/notifications/broadcast-announcements; CREATE/READ/UPDATE/PUBLISH/CANCEL/DELETE permissions checked per endpoint; /active is current-view query, not admin CRUD grant.
- [BroadcastAnnouncementUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/notification/broadcastannouncement/usecase/BroadcastAnnouncementUseCaseImpl.java) — create/get/update/publish/cancel/delete, title uniqueness, sendBroadcastWebNotification.
- [BroadcastAnnouncementPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/notification/broadcastannouncement/policy/BroadcastAnnouncementPolicy.java) — state transition restrictions, disabled publishing blocked, audiences/time/displayOrder validation.
- [BroadcastAnnouncementRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/notification/BroadcastAnnouncementRepository.java), [BroadcastAnnouncementPersistenceAdapter.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/adapter/notification/BroadcastAnnouncementPersistenceAdapter.java) — PUBLISHED+enabled, startAt<=now, endAt null or>=now; ALL_ACTIVE_ACCOUNTS or matching role; deterministic display order.
- [NotificationUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/notification/notification/usecase/NotificationUseCaseImpl.java) — active fanout, eligible criteria, after-commit delivery; list/count materialization for active matching account.
- [AnnouncementManagementPage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/notifications/pages/AnnouncementManagementPage.tsx), [notificationApi.ts](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/notifications/api/notificationApi.ts) — actual UI/API integration.
- [V20260818110000__baseline_schema.sql](../../../../../src/main/resources/db/migration/V20260818110000__baseline_schema.sql) — schema and enums.
- [AiToolRegistry.java](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java) — no administrative notification tool.

## Fixture và oracle tác giả
Use isolated DB only, outbound recorder/no-op for realtime and mail. Separate administrator with exact action permission from reader-only/employee/customer/disabled actors. Business probes: permitted create201; unauthorized action403; valid enabled DRAFT publish200 plus persisted recipient records (no external sends); repeated publish409; disabled/cancelled publish409; PUBLISHED content update/cancel/delete409; cancelled display-order409; permitted PUBLISHED display-order200; invalid range/displayOrder400; foreign notification owner404. Broadcast scope is active accounts/role selection, not implicit organization/lot filtering, so do not invent a per-lot broadcast feature.

## Review và bằng chứng
New DRAFT source only; code paths read, no service execution or delivery performed by author. Pending independent review, isolated business probes and true chatbox Google evaluation. Protect ADMIN document from PUBLIC/CUSTOMER/EMPLOYEE-only retrieval; do not downgrade scope to make retrieval pass.
<!-- authoring-only:end -->
