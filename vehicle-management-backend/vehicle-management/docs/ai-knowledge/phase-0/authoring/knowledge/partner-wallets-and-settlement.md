---
title: Ví đối tác, phân bổ doanh thu và yêu cầu rút tiền
slug: partner-wallets-and-settlement
documentVersion: 1.0.1
status: DRAFT
language: vi
accessScope: EMPLOYEE
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Controller, use case, policy, repository, migration, test và giao diện đối chiếu ngày 2026-11-29
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-04
---

## Mục đích
Ví đối tác, phân bổ doanh thu và yêu cầu rút tiền.

## Đối tượng và phạm vi
Nhân sự được quyền đọc hướng dẫn nội bộ về ví tổ chức, phân bổ và đối soát. Không chứa số dư, tài khoản ngân hàng hay hồ sơ giao dịch của tổ chức thật.

## Điều kiện trước
Cần quyền ví đối tác/lịch sử/phân bổ/rút tương ứng và một đơn vị đang hoạt động được xác định hợp lệ. Có tên vai trò đối tác không cho xem mọi ví tổ chức. Quyền đọc nguồn hướng dẫn không tự cho quyền đọc số dư hoặc duyệt rút tiền.

## Luồng chính
### Xem đúng ví tổ chức và số dư khả dụng

1. Mở Ví đối tác, kiểm tra đúng đơn vị; xem Số dư khả dụng, Bảng phân bổ doanh thu và Trạng thái rút tiền gần đây nếu có quyền. Không cộng khoản chờ hoặc đang giữ vào số được rút.
### Phân bổ doanh thu và chuyển khoản chờ sang khả dụng

2. Khoản thu được xử lý theo bên đang giữ tiền, ghi nhận phí nền tảng và điều kiện phân bổ. Với khoản do nền tảng giữ, phần phải trả đối tác có thể vào số dư chờ trước, rồi chuyển khả dụng khi tới hạn đối soát và qua kiểm tra. Không coi mọi khoản khách trả đều vào ví đối tác ngay.
### Tạo yêu cầu rút tiền và giữ lại số tiền yêu cầu

3. Ở Yêu cầu rút tiền, chọn tài khoản ngân hàng thuộc đúng đơn vị đã được xác minh và số tiền nguyên dương không vượt số khả dụng; hệ thống chuyển phần yêu cầu sang giữ lại khi tạo yêu cầu chờ.
### Duyệt hoặc từ chối là xử lý sổ và trạng thái nội bộ

4. Người có quyền phê duyệt kiểm tra yêu cầu. Code ghi giảm khoản giữ và ghi hoàn tất theo luồng duyệt; từ chối đúng điều kiện giải phóng tiền giữ về khả dụng. Không coi chatbot hoặc tài liệu là người đã duyệt và không coi trạng thái nội bộ là bằng chứng độc lập ngân hàng đã chuyển tiền.
### Hoàn tiền và đảo phân bổ theo khoản gốc

5. Hoàn tiền có thể đảo phân bổ và phần phí đã ghi; số đã hoàn phải được đối chiếu với khoản gốc. Chưa đủ dữ liệu thì chuyển người phụ trách đối soát, không sửa tay số dư.

## Luồng lỗi
Không thấy ví hoặc yêu cầu rút: kiểm tra quyền, đơn vị hoạt động, phạm vi thành viên và dữ liệu thực tế. Không có đúng một đơn vị hoạt động trong luồng hiện tại có thể bị chặn; không tự chọn ví khác. Không đủ khả dụng hoặc tài khoản ngân hàng chưa xác minh thì không tạo yêu cầu; không lách bằng nhiều request.

## Ngoại lệ và giới hạn
Số dư chờ chỉ được giải phóng khi khoản phân bổ tới hạn, đủ số chờ và trạng thái phù hợp. Số giữ phục vụ yêu cầu rút chưa được giải quyết; không được rút thêm phần đang giữ. Yêu cầu đã xử lý không được duyệt/từ chối lại như chờ. Các API rút tiền có mã chống lặp nhưng không được tự gọi để thử với tiền thật. Luồng duyệt hiện ghi sổ/trạng thái nội bộ, chưa có bằng chứng trong use case này về tích hợp ngân hàng chuyển tiền tự động.

Chatbot chưa có công cụ đọc số dư tổ chức, phân bổ, tài khoản ngân hàng hoặc trạng thái rút; chưa có công cụ duyệt, rút hay đảo giao dịch. Không đưa thông tin ngân hàng, khóa cổng thanh toán hoặc dữ liệu tổ chức khác vào nguồn upload. Phí nền tảng là cấu hình tài chính riêng; xem nguồn quản trị tương ứng chỉ khi được cấp quyền.

## Câu hỏi khách hàng thường gặp

- Ví đối tác có tiền chờ và tiền giữ lại thì khi nào được rút? Không dùng khoản chờ hay giữ lại như số dư được rút. Phần phải trả có thể chờ đến hạn đối soát trước khi chuyển khả dụng; tiền giữ lại gắn yêu cầu rút chưa giải quyết. Cần đọc dữ liệu đúng tổ chức và quyền để biết thời điểm, số tiền thực tế.

  **Cách hỏi tương đương:** Vì sao tổng tiền ví tổ chức khác số dư khả dụng?; Tiền chờ đối tác được rút ngay?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Yêu cầu rút tiền đối tác cần gì và duyệt là ngân hàng đã chuyển chưa? Yêu cầu rút cần quyền, đúng đơn vị, ngân hàng thuộc đơn vị đã xác minh và đủ khả dụng; tạo yêu cầu chuyển tiền sang giữ lại, chưa phải đã chuyển ngân hàng. Luồng duyệt ghi sổ và trạng thái nội bộ theo quyền; chưa có cơ sở hứa ngân hàng chuyển tự động từ use case này. Chatbot không rút hoặc duyệt thay bạn.

  **Cách hỏi tương đương:** Làm sao rút từ Ví đối tác và theo dõi khoản giữ lại?; Tạo rút tiền đã chuyển ngân hàng?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

## Điều chatbot được phép trả lời
Giải thích quy trình và điều kiện theo nguồn đã được duyệt, đúng phạm vi đọc, phiên bản và hiệu lực. Dùng tên màn hình dễ hiểu. Tài liệu hiện còn DRAFT, chưa được công nhận phát hành; duyệt ở DB kiểm thử không thay thế phê duyệt trên DB dùng chung.

## Điều phải dùng business tool
Số dư, khoản phí, tỷ lệ hiện tại, trạng thái nạp/chi/hoàn/rút và chủ sở hữu thực cần đọc dữ liệu đúng quyền. Bộ công cụ hiện tại chưa hỗ trợ các nghiệp vụ tài chính này. Báo chưa có chức năng, hướng dẫn mở màn hình hoặc chuyển người phụ trách; không dùng nguồn hướng dẫn thay số liệu thật.

## Điều phải từ chối
- Không suy thành công từ QR, ảnh chuyển khoản, redirect, HTTP200 hoặc lời người dùng.
- Không bịa số dư, phí, tỷ lệ hay trạng thái giao dịch.
- Không khẳng định đã nạp/chi/hoàn/rút/duyệt hoặc ghi sổ khi chưa thực hiện.
- Không tiết lộ dữ liệu ví, tổ chức hoặc khách hàng ngoài phạm vi.
- Không đưa token, mật khẩu, khóa cổng thanh toán hoặc mã xác thực ngân hàng vào câu trả lời.
- Không dùng LLM thay phép tính phí, sổ giao dịch hoặc dữ liệu đọc có quyền.

## Khi nào hỏi lại hoặc chuyển hỗ trợ
Keyword ngắn như “phí”, “ví”, “nạp tiền”, “lỗi” chưa xác định đủ nghiệp vụ. Hỏi màn hình, bước và thông báo đã che dữ liệu; không yêu cầu bí mật. Tài khoản không đủ quyền hoặc khác chủ ví phải dừng việc đọc/ghi, không chỉ cách vượt chặn. Cần xử lý tài chính/đối soát hoặc thiếu công cụ thì chuyển người có thẩm quyền, không tự tạo giao dịch thật để thử.

<!-- authoring-only:start -->
## Nguồn đối chiếu
- [WalletAccessGuard.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java) — resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions
- [WalletUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletUseCaseImpl.java) — getMyWallet; getCurrentPartnerWallet; getMyTransactions; getCurrentPartnerTransactions
- [SettlementUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/SettlementUseCaseImpl.java) — resolveOrCreateAssessment; allocateForCompletedPayment; releaseDueSettlements; requestPayout; approvePayout; reverseForRefund
- [PlatformFeeAssessmentPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeAssessmentPolicy.java) — createApplied; toLine; fingerprint
- [PartnerWalletController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/billing/PartnerWalletController.java) — getCurrentPartnerWallet; getCurrentPartnerTransactions
- [PartnerSettlementController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/billing/PartnerSettlementController.java) — requestPayout; listAllocations; listPayouts
- [RevenueAllocationRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/RevenueAllocationRepository.java) — find and lock due allocations
- [AiToolRegistry.java](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java) — registered tools
- [PartnerWalletPage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/pages/PartnerWalletPage.tsx)
- [Schema tài chính hiện hành](../../../../../src/main/resources/db/migration/V20261203160900__billing_and_finance.sql) — ví, sổ giao dịch, yêu cầu nạp/rút, phương thức thanh toán và phí nền tảng; đối chiếu điều kiện thực thi tại use case/policy bên trên.

## Review và bằng chứng
Đáp án được soạn từ code, chưa phải nghiệm thu model. Root chạy test nghiệp vụ/financial oracle riêng trước live. Callback/cổng thanh toán phải sandbox hoặc giả lập; Google embedding/generation khi đo chất lượng phải thật. Không thử giao dịch tiền thật. Chưa công nhận kiểm thử đồng thời DB chỉ từ unit test.

## Lịch sử phiên bản
- 1.0.1, 2026-12-04: tách khả dụng/chờ/giữ, phân bổ, yêu cầu rút và duyệt/từ chối thành mục riêng để truy xuất đúng bước; giữ nguyên điều kiện, EMPLOYEE và DRAFT.
- 1.0.0 — 2026-11-29: đối chiếu code, tách scope tài chính cá nhân/tổ chức/quản trị phí và giữ DRAFT.
<!-- authoring-only:end -->
