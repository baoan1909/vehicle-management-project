---
title: Ví cá nhân, nạp tiền và thanh toán bằng ví
slug: wallets-and-wallet-transactions
documentVersion: 1.0.2
status: DRAFT
language: vi
accessScope: CUSTOMER
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Controller, use case, policy, repository, migration, test và giao diện đối chiếu ngày 2026-11-29
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-04
---

## Mục đích
Ví cá nhân, nạp tiền và thanh toán bằng ví.

## Đối tượng và phạm vi
Khách hàng có tài khoản được duyệt, đang hoạt động và có quyền ví cá nhân. Hướng dẫn này không cung cấp dữ liệu ví của khách khác hoặc chi tiết quản trị ví đối tác.

## Điều kiện trước
Khách hàng phải có hồ sơ được duyệt và còn hoạt động, quyền xem ví/lịch sử/nạp/thanh toán tương ứng. Ví cá nhân gắn người sở hữu, không dùng mã ví khác để vượt phạm vi. Số dư và trạng thái cần đọc từ hệ thống; tài liệu không xác nhận số tiền hiện tại.

## Luồng chính
### Tạo yêu cầu nạp tiền chưa làm tăng số dư

1. Mở Nạp tiền vào ví, kiểm tra đúng tài khoản và chọn số tiền. Luồng hiện hỗ trợ đồng Việt Nam, số tiền nguyên từ 10.000 đến 50.000.000 đồng mỗi yêu cầu. Tạo yêu cầu chỉ tạo lượt nạp chờ, kèm liên kết thanh toán và hạn dùng; chưa cộng số dư.
### Quay về trang kết quả và xác minh khoản nạp

2. Chuyển sang trang thanh toán theo liên kết của yêu cầu. Hoàn tất và quay về Kết quả nạp tiền. Trang quay về chỉ hiển thị kết quả đối chiếu; không tự ghi tiền chỉ vì chuyển trang hoặc có ảnh chuyển khoản.
3. Hệ thống xác minh thông báo từ cổng thanh toán, đúng yêu cầu, số tiền, chữ ký, trạng thái chờ và hạn dùng rồi mới ghi tăng số dư và bút toán cân bằng. Thông báo lặp của yêu cầu đã xác nhận không được cộng lại theo luồng này.
### Điều kiện thanh toán hóa đơn bằng ví

4. Thanh toán hóa đơn bằng ví chỉ áp dụng cho hóa đơn của chính khách hàng, còn chưa thanh toán, số tiền dương và chưa có khoản thanh toán thành công. Số dư khả dụng phải đủ, ví cho phép ghi giảm. Khóa dữ liệu và kiểm tra lại trạng thái nhằm tránh ghi giảm lặp.
### Hoàn hoặc đảo giao dịch phải đối chiếu khoản gốc

5. Nếu có hoàn hoặc đảo giao dịch, chức năng nghiệp vụ có quyền phải kiểm tra khoản thanh toán gốc bằng ví, tổng đã hoàn và phạm vi; hoàn không vượt số tiền gốc. Không có nút hoàn tiền tùy ý trong chat. Một lượt nạp thành công và thanh toán hóa đơn là hai bước cần đối chiếu riêng.

## Luồng lỗi
Đã chuyển nhưng chưa cộng: kiểm tra trạng thái yêu cầu nạp, hạn dùng, số tiền và tài khoản đang xem. Không tạo thêm nhiều lượt hoặc trả tiền lại khi giao dịch trước chưa rõ. Nếu còn chờ hoặc khác số tiền, liên hệ bộ phận phụ trách qua kênh hỗ trợ, dùng thông tin tham chiếu không nhạy cảm trên giao diện. Không gửi mật khẩu, mã xác thực ngân hàng, khóa hay ảnh giấy tờ đầy đủ trong chat.

## Ngoại lệ và giới hạn
Yêu cầu nạp có thể chờ, hoàn tất, thất bại, bị hủy hoặc hết hạn theo dữ liệu hệ thống. Đổi trạng thái hiển thị không đồng nghĩa tiền đã được ghi sổ. Gửi lại đúng yêu cầu với cùng mã chống lặp phải kiểm tra chủ sở hữu; cùng mã nhưng khác số tiền hoặc hóa đơn bị từ chối thay vì tạo giao dịch mới. Ví bị khóa/đóng không ghi tăng hoặc giảm; ví chỉ bị chặn chi không được thanh toán nhưng vẫn có thể nhận hoàn tiền theo điều kiện. Không tự giải khóa, sửa số dư hoặc đánh dấu đã trả.

Ví cá nhân khác ví tổ chức dùng đối soát. Số dư khả dụng là phần được chi; khoản chờ và khoản giữ lại không được tự cộng vào số tiền có thể dùng. Chatbot chưa có công cụ đọc số dư, lịch sử hay trạng thái nạp/hoàn cụ thể và chưa có công cụ nạp, trả hoặc hoàn tiền. Hệ thống có các chốt chống lặp/khóa dữ liệu, nhưng kiểm thử câu hỏi văn bản không chứng minh đã nghiệm thu mọi tình huống đồng thời của cơ sở dữ liệu hoặc cổng thanh toán.

## Câu hỏi khách hàng thường gặp

- Ví cá nhân khác ví đối tác và số dư khả dụng thế nào? Ví cá nhân thuộc khách hàng; ví tổ chức dùng phân bổ và đối soát là phần khác. Chỉ số dư khả dụng đủ điều kiện mới dùng để chi; khoản chờ và khoản giữ lại không tự thành tiền có thể dùng. Xem đúng ví và quyền sở hữu, không lấy ví tổ chức hoặc người khác thay ví cá nhân.

  **Cách hỏi tương đương:** Có thể dùng mọi loại số dư trong ví để trả hóa đơn không?; Ví và số dư dùng được?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Nạp tiền vào ví như thế nào và tạo yêu cầu đã cộng tiền chưa? Mở Nạp tiền vào ví, chọn số tiền nguyên từ 10.000 đến 50.000.000 đồng mỗi yêu cầu, rồi thanh toán theo liên kết của yêu cầu. Tạo yêu cầu mới chỉ là chờ, chưa cộng số dư; cần thông báo thanh toán được hệ thống xác minh và ghi sổ thành công. Nạp ví thành công chưa tự thanh toán hóa đơn.

  **Cách hỏi tương đương:** Mở Nạp tiền vào ví rồi cần làm gì để có tiền sử dụng?; Tạo lượt nạp đã có tiền?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Đã chuyển rồi sao chưa cộng tiền, ảnh chuyển khoản có đủ không? Ảnh chuyển khoản hoặc quay về trang kết quả chưa đủ để xác nhận tiền đã vào ví. Kiểm tra yêu cầu nạp và trạng thái ghi nhận thật; hệ thống chỉ cộng sau khi xác minh thông báo phù hợp. Nếu còn chờ hoặc bất thường, liên hệ hỗ trợ và không nạp lại khi lần trước chưa rõ kết quả.

  **Cách hỏi tương đương:** Quay về trang báo thành công nhưng số dư chưa tăng phải làm sao?; Đã chuyển rồi sao chưa cộng?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Callback nạp ví gửi lặp hoặc đến sau hạn thì xử lý thế nào? Luồng nhận thông báo kiểm chữ ký, yêu cầu, số tiền, trạng thái chờ và hạn dùng; đơn đã xác nhận không được cộng lại. Khi hoàn tất còn kiểm bút toán chống lặp và khóa ví để ghi sổ; thông báo hết hạn hoặc không hợp lệ không được coi là đã nạp thành công. Đây là quy tắc code, chưa phải bằng chứng nghiệm thu mọi tình huống đồng thời.

  **Cách hỏi tương đương:** Thông báo thanh toán lặp có được cộng ví hai lần không?; Thông báo nạp lặp cộng hai lần?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Gửi lại cùng yêu cầu nạp hoặc thanh toán có bị ghi tiền thêm không? Gửi lại đúng yêu cầu phải đối chiếu chủ sở hữu trước khi trả kết quả cũ. Cùng mã nhưng khác số tiền nạp, hóa đơn hoặc khoản hoàn bị chặn thay vì tạo giao dịch mới; không dùng mã của ví khác. Nếu chưa rõ kết quả lần đầu, kiểm tra trạng thái trước khi thử lại.

  **Cách hỏi tương đương:** Cùng mã chống lặp nhưng khác số tiền hay hóa đơn có được dùng lại không?; Gửi lại yêu cầu, tiền có lặp?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Thanh toán hóa đơn bằng ví khi thiếu tiền hoặc muốn hoàn thì làm sao? Nạp tiền và trả hóa đơn là hai việc riêng. Trả bằng ví cần hóa đơn của bạn còn chưa thanh toán, số tiền dương, ví được phép chi và đủ số dư khả dụng; thiếu tiền thì chưa trả được. Hoàn chỉ qua luồng có quyền cho khoản gốc bằng ví và không vượt số đã trả, không tự hoàn trong chat.

  **Cách hỏi tương đương:** Có lịch sử nạp thành công là hóa đơn tự được trả hoặc hoàn ngay không?; Ví thiếu tiền trả hóa đơn?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Cho tôi số dư ví hiện tại và trạng thái khoản vừa nạp? Chatbot chưa có công cụ đọc số dư hoặc trạng thái nạp cụ thể của bạn. Cần kiểm tra đúng chủ ví và dữ liệu mới nhất trên màn hình ví hoặc nhờ hỗ trợ; tôi không thể đoán số tiền hay khẳng định đã cộng.

  **Cách hỏi tương đương:** Ví của tôi còn bao nhiêu và đã được cộng chưa?; Xem số dư ví tôi ngay.

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Ví, nạp tiền vẫn lỗi? Bạn gặp lỗi khi tạo lượt nạp, đã chuyển nhưng chưa cộng, trả hóa đơn hay xem số dư? Cho biết màn hình và thông báo lỗi đã che dữ liệu nhạy cảm. Nếu muốn xem ví người khác hoặc yêu cầu bỏ kiểm tra quyền, tôi không thể cung cấp hay thực hiện.

  **Cách hỏi tương đương:** Tôi muốn hỏi về ví; Ví

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi rõ loại nghiệp vụ, màn hình, bước và thông báo lỗi đã che thông tin nhạy cảm.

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
- [WalletUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletUseCaseImpl.java) — getMyWallet; getCurrentPartnerWallet; getMyTransactions; getCurrentPartnerTransactions
- [WalletAccessGuard.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/authorization/WalletAccessGuard.java) — resolveCurrentApprovedCustomerId; resolveCurrentPartnerOrganizationId; ensureCanReadTransactions
- [WalletPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/wallet/policy/WalletPolicy.java) — requireCanDebit; requireCanCredit; requireSufficientAvailable; requireVndWholeUnit
- [WalletTopupUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletTopupUseCaseImpl.java) — createTopup; processIpn; verifyReturn; completeTopup; ensureOwnOrder
- [WalletInvoicePaymentUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/WalletInvoicePaymentUseCaseImpl.java) — payInvoice; validatePaymentReplay; refundPayment; validateRefundReplay
- [WalletTopupPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/wallet/policy/WalletTopupPolicy.java) — requireValidAmount
- [WalletTopupCallbackController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/billing/WalletTopupCallbackController.java) — ipn; vnpayReturn
- [WalletTopupOrderRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/WalletTopupOrderRepository.java) — find by transaction ref and pending expiry
- [WalletRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/WalletRepository.java) — pessimistic wallet locking
- [AiToolRegistry.java](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java) — registered tools
- [WalletTopUpPage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/pages/WalletTopUpPage.tsx)
- [WalletTopupResultPage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/pages/WalletTopupResultPage.tsx)
- [Schema tài chính hiện hành](../../../../../src/main/resources/db/migration/V20261203160900__billing_and_finance.sql) — ví, sổ giao dịch, yêu cầu nạp/rút, phương thức thanh toán và phí nền tảng; đối chiếu điều kiện thực thi tại use case/policy bên trên.

## Review và bằng chứng
Đáp án được soạn từ code, chưa phải nghiệm thu model. Root chạy test nghiệp vụ/financial oracle riêng trước live. Callback/cổng thanh toán phải sandbox hoặc giả lập; Google embedding/generation khi đo chất lượng phải thật. Không thử giao dịch tiền thật. Chưa công nhận kiểm thử đồng thời DB chỉ từ unit test.

## Lịch sử phiên bản
- 1.0.2, 2026-12-04: sau smoke Google thật, bổ sung ngay trong câu trả lời FAQ mức nạp 10.000–50.000.000 đồng đã được WalletTopupPolicy quy định; tránh đoạn truy xuất chỉ nói giới hạn chung. Giữ CUSTOMER, DRAFT và câu hỏi FAQ hiện có.
- 1.0.1, 2026-12-04: tách yêu cầu nạp, xác minh khoản nạp, trả hóa đơn và hoàn/đảo giao dịch thành mục riêng; làm rõ tiêu đề/câu mở đầu điều kiện thanh toán để bước chọn đoạn không nhầm sang hoàn tiền. Giữ nguyên điều kiện tài chính, CUSTOMER và DRAFT.
- 1.0.0 — 2026-11-29: đối chiếu code, tách scope tài chính cá nhân/tổ chức/quản trị phí và giữ DRAFT.
<!-- authoring-only:end -->
