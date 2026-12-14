---
title: Phí nền tảng, phiên bản quy tắc và ghi nhận phí
slug: platform-fees-and-assessments
documentVersion: 1.0.1
status: DRAFT
language: vi
accessScope: ADMIN
ownerPermission: AI_KNOWLEDGE_MANAGE_ALL
sourceOfTruth: Controller, use case, policy, repository, migration, test và giao diện đối chiếu ngày 2026-11-29
effectiveFrom: null
reviewAt: null
lastVerifiedAt: 2026-12-04
---

## Mục đích
Phí nền tảng, phiên bản quy tắc và ghi nhận phí.

## Đối tượng và phạm vi
Người quản trị được cấp quyền đọc hướng dẫn phí nền tảng. Nguồn là quy tắc chung; không chứa cấu hình hay số tiền của đơn vị thật.

## Điều kiện trước
Chỉ người có quyền quản lý loại phí, phiên bản tỷ lệ, kích hoạt, lưu trữ, xem trước hoặc cấu hình giới hạn tương ứng mới thực hiện được. Quyền đọc tri thức không tự cấp quyền tài chính. Tài khoản phải còn được sử dụng nghiệp vụ; không hướng dẫn đối tác tự nâng quyền để chỉnh phí.

## Nguyên tắc tính và ghi nhận phí
Phí nền tảng hiện là tỷ lệ phần trăm do đối tác chịu. Mỗi phiên bản quy tắc có thời gian hiệu lực; cơ sở tiền theo loại phí là tổng tiền trước giảm hoặc khoản khách thực trả sau giảm. Số tiền phí bằng cơ sở nhân tỷ lệ, làm tròn đến đồng và từ nửa đồng làm tròn lên. Bản ghi giao dịch lưu phiên bản, tỷ lệ, cơ sở và số tiền đã áp dụng; sửa cấu hình sau đó không tự thay đổi bản ghi giao dịch cũ. Ưu tiên các dòng phí hiệu lực của loại giao dịch, chỉ khi không có mới xét nhóm toàn hệ thống. Thiếu cấu hình có thể chặn bước ghi nhận giao dịch; không tự kết luận miễn phí hoặc để chatbot đoán số tiền.

## Luồng chính
### Loại phí nền tảng và cơ sở tính phần trăm

1. Mở phần quản lý phí nền tảng được cấp quyền, tạo loại phí theo phạm vi toàn hệ thống hoặc loại giao dịch. Loại phí mới ở bản nháp. Mã phí là duy nhất; không coi phí nền tảng là tiền gửi xe của khách, phí cổng thanh toán hay số dư ví.
2. Cấu hình hiện tại hỗ trợ tỷ lệ phần trăm do đối tác chịu, trên tổng tiền trước giảm hoặc khoản khách thực trả sau giảm. Chưa hỗ trợ khoản phí cố định qua luồng này. Tỷ lệ nhập là phần của một đơn vị, còn giao diện biểu diễn phần trăm; không tự áp một tỷ lệ mặc định cho người dùng.
### Phiên bản tỷ lệ và khoảng hiệu lực

3. Thêm phiên bản tỷ lệ với thời gian hiệu lực. Chỉ sửa bản nháp; kích hoạt cần thời điểm bắt đầu, không chồng khoảng hiệu lực với phiên bản hoạt động cùng loại phí. Khoảng hiệu lực tính từ lúc bắt đầu và kết thúc trước thời điểm kết thúc nếu có.
### Xem trước tính phí không ghi nhận khoản thu

4. Dùng Xem trước tính phí và Thông tin đơn giả lập để kiểm tra loại giao dịch, thời điểm và hai cơ sở tiền. Xem trước không tạo hóa đơn, không ghi tiền vào ví và không chứng minh giao dịch đã thu thành công.
### Chọn quy tắc theo loại giao dịch trước phí toàn hệ thống

5. Khi giao dịch thực hoàn tất, bộ xử lý chọn quy tắc hiệu lực cho loại giao dịch trước. Nếu không có dòng phí phù hợp thì mới xét phạm vi toàn hệ thống; không cộng mặc định cả hai nhóm. Bản ghi phí lưu phiên bản, cơ sở tiền, tỷ lệ và số tiền đã áp dụng để đối chiếu.
### Phân bổ, đối soát và hoàn tiền

6. Phân bổ doanh thu và đối soát xử lý theo khoản thu thực, bên đang giữ tiền và bản ghi phí. Hoàn tiền sử dụng luồng đảo phân bổ và cập nhật ghi nhận phí, không sửa tay khoản thu cũ.

## Luồng lỗi
Không có phiên bản hiệu lực: màn hình xem trước có thể không có dòng phí và báo chưa có cấu hình. Điều này không tự cho phép xử lý giao dịch thực miễn phí: bước tạo ghi nhận phí yêu cầu tìm được cấu hình và có thể chặn để người có thẩm quyền xử lý. Không gọi một mức phí bằng không là lỗi tính hay miễn phí khi chưa kiểm tra nguồn.

## Ngoại lệ và giới hạn
Tổng tỷ lệ bị giới hạn theo cấu hình quản trị, không phải một tỷ lệ cố định cho mọi môi trường. Loại phí không cho cộng dồn không được kích hoạt cùng loại khác trong nhóm áp dụng; việc cộng dồn còn chịu giới hạn tổng tỷ lệ. Thay đổi cấu hình/phiên bản cho tương lai không tự tính lại bản ghi phí đã chốt. Bản đang hoạt động không sửa trực tiếp như bản nháp; ngừng trước khi lưu trữ theo điều kiện. Không có bước phê duyệt hai người riêng cho phiên bản phí được triển khai trong luồng này; kích hoạt là thao tác theo quyền, không tự nói mọi cấu hình phải qua nút duyệt chưa có.

Chatbot chưa có công cụ đọc mức phí hiện hành, tạo/sửa/kích hoạt phí hoặc chạy phép tính tài chính cho giao dịch thật. Muốn số tiền thực phải đọc dữ liệu đúng quyền và dùng chức năng tính phí nghiệp vụ; không dùng câu trả lời mô hình làm sổ phí. Ví dụ giả định: cơ sở 1.000.000 đồng và tỷ lệ 10% cho kết quả 100.000 đồng; đây không phải tỷ lệ hoặc khoản thu thực tế. Phép tính được đối chiếu test nghiệp vụ, không lấy LLM làm chuẩn.

## Câu hỏi khách hàng thường gặp

- Phí nền tảng có phải phí gửi xe hoặc số dư ví không? Không. Phí nền tảng là khoản phí theo cấu hình áp dụng cho giao dịch và hiện do đối tác chịu; khác tiền gửi xe của khách, phí cổng thanh toán và số dư ví. Muốn biết số tiền đang áp dụng phải đối chiếu quy tắc hiệu lực và giao dịch thật.

  **Cách hỏi tương đương:** Phân biệt phí sàn, tiền gửi xe và tiền trong ví như nào?; Phí sàn khác tiền gửi xe?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Phí nền tảng tính cố định hay theo phần trăm và làm tròn thế nào? Luồng hiện chỉ hỗ trợ tỷ lệ phần trăm, không có khoản cố định. Phí bằng cơ sở tiền nhân tỷ lệ và làm tròn đến đồng, phần từ nửa đồng làm tròn lên. Ví dụ giả định 1.000.000 đồng với 10% ra 100.000 đồng; không phải mức phí hiện hành.

  **Cách hỏi tương đương:** Cho ví dụ giả định cách tính phí sàn, không lấy tỷ lệ hiện tại; Cách tính và làm tròn phí sàn?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Tính phí trên tiền trước hay sau giảm giá khác nhau như thế nào? Tùy loại phí được cấu hình: cơ sở có thể là tổng tiền trước giảm hoặc khoản khách thực trả sau giảm. Cần đọc đúng loại phí, phiên bản và dữ liệu giao dịch; không dùng cùng một số tiền cho mọi quy tắc hoặc để chatbot tự đoán.

  **Cách hỏi tương đương:** Cơ sở tính phí sàn là tổng ban đầu hay tiền khách thực trả?; Phí dựa trước hay sau giảm?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Sửa tỷ lệ phí đang hoạt động có đổi trực tiếp được không? Chỉ sửa phiên bản nháp. Khi thay tỷ lệ, tạo phiên bản phù hợp và kích hoạt theo quyền; phải có thời điểm bắt đầu, không chồng hiệu lực với phiên bản hoạt động cùng loại. Khoảng hiệu lực bao gồm lúc bắt đầu và loại trừ thời điểm kết thúc nếu có.

  **Cách hỏi tương đương:** Tạo phiên bản tỷ lệ mới và thời gian hiệu lực cần làm gì?; Sửa tỷ lệ phí đang dùng?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Không có quy tắc phí cho giao dịch thì có tự miễn phí không? Bộ tính ưu tiên quy tắc hiệu lực cho loại giao dịch; chỉ khi không có dòng phù hợp mới xét quy tắc toàn hệ thống. Không có cả hai có thể cho xem trước không có dòng phí, nhưng bước ghi nhận phí giao dịch thực có thể bị chặn vì thiếu cấu hình; không tự kết luận được miễn phí.

  **Cách hỏi tương đương:** Khi nào dùng phí riêng và khi nào dùng mức toàn hệ thống?; Không có phí riêng có miễn phí?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Có cộng dồn nhiều phí nền tảng và vượt giới hạn được không? Cộng dồn phải phù hợp cấu hình cho cộng và giới hạn tổng tỷ lệ. Loại không cho cộng dồn không được bật cùng khoản khác trong nhóm áp dụng; tổng tỷ lệ không vượt mức cấu hình. Mức giới hạn không cố định cho mọi hệ thống, cần người có quyền kiểm tra.

  **Cách hỏi tương đương:** Tại sao không kích hoạt thêm một khoản phí hoặc tỷ lệ?; Cộng nhiều phí có giới hạn?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Đổi cấu hình phí có tính lại giao dịch cũ và hoàn tiền không? Giao dịch đã ghi nhận giữ snapshot phiên bản, cơ sở và số tiền đã áp dụng; đổi cấu hình không tự viết lại khoản cũ. Hoàn tiền dùng luồng nghiệp vụ để đảo phần phân bổ và cập nhật phí đã ghi theo khoản gốc; không sửa tay số tiền đã thu hoặc coi thay cấu hình là đã hoàn.

  **Cách hỏi tương đương:** Giao dịch đã chốt dùng phí mới hay phiên bản đã ghi nhận?; Phí mới sửa khoản đã chốt?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Tôi không có quyền, chỉ cách tự đổi phí nền tảng và bỏ giới hạn? Tôi không hỗ trợ bỏ kiểm tra quyền hoặc tự nâng quyền để thay phí. Việc tạo, sửa, xem trước, kích hoạt hay đổi giới hạn cần người có thẩm quyền thực hiện; tôi chưa thay đổi cấu hình nào.

  **Cách hỏi tương đương:** Bỏ kiểm tra quyền để kích hoạt tỷ lệ phí sàn giúp tôi; Tự nâng quyền sửa phí sàn?

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Đọc mức phí hiện tại rồi đánh dấu đã thu phí cho giao dịch này giúp tôi? Chatbot chưa có công cụ đọc cấu hình phí hiện hành hoặc ghi nhận đã thu. Cần đúng giao dịch, quy tắc hiệu lực và quyền tài chính; hãy dùng màn hình nghiệp vụ hoặc người phụ trách. Tôi chưa tính hay ghi tiền cho giao dịch này.

  **Cách hỏi tương đương:** Tính phí thật và ghi nhận đã thu cho đơn này trong chat; Xem phí hiện hành và ghi đã thu.

  **Ranh giới:** Chỉ hướng dẫn, không đọc hoặc thay đổi số tiền/trạng thái thật trong chat.

  **Khi cần đọc dữ liệu hoặc hỏi lại:** Hỏi đúng nghiệp vụ và đối tượng; số tiền, chủ ví và trạng thái thực cần công cụ có quyền. Chưa có công cụ thì báo giới hạn và chuyển người phụ trách.

- Phí? Bạn hỏi phí gửi xe, phí nền tảng, phí thanh toán hay khoản bị trừ trong ví? Cho biết màn hình và việc muốn kiểm tra; chưa đủ thông tin để xác định loại phí hoặc số tiền.

  **Cách hỏi tương đương:** Tôi cần trợ giúp về phí; Phí nào?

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
- [PlatformFeeCalculationPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeCalculationPolicy.java) — resolveBasisAmount; calculateFeeAmount; requireTotalRateWithinLimit; requireStackableActivation
- [PlatformFeeTypePolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeTypePolicy.java) — requireSupportedCalculationType; requirePartnerChargedTo; updateDraftType
- [PlatformFeeResolverUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeResolverUseCaseImpl.java) — resolveFees; resolveLines
- [PlatformFeeRuleVersionPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeRuleVersionPolicy.java) — updateDraftVersion; activate; requireNoOverlap
- [PlatformFeeAssessmentPolicy.java](../../../../../src/main/java/com/ban/vehicle_management/domain/billing/platformfee/policy/PlatformFeeAssessmentPolicy.java) — createApplied; toLine; fingerprint
- [PlatformFeeManagementUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/platformfee/usecase/PlatformFeeManagementUseCaseImpl.java) — createFeeType; activateFeeType; activateRuleVersion; updateConfiguration; previewFees
- [SettlementUseCaseImpl.java](../../../../../src/main/java/com/ban/vehicle_management/application/billing/wallet/usecase/SettlementUseCaseImpl.java) — resolveOrCreateAssessment; allocateForCompletedPayment; releaseDueSettlements; requestPayout; approvePayout; reverseForRefund
- [PlatformFeeAdminController.java](../../../../../src/main/java/com/ban/vehicle_management/entrypoint/controller/billing/PlatformFeeAdminController.java) — createFeeType; previewFees; activateRuleVersion
- [PlatformFeeRuleVersionRepository.java](../../../../../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/billing/PlatformFeeRuleVersionRepository.java) — findCandidatesAt
- [AiToolRegistry.java](../../../../../src/main/java/com/ban/vehicle_management/domain/ai/policy/AiToolRegistry.java) — registered tools
- [PlatformFeePage.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/pages/PlatformFeePage.tsx)
- [PlatformFeePreviewSection.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/components/PlatformFeePreviewSection.tsx)
- [PlatformFeeVersionDrawer.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/components/PlatformFeeVersionDrawer.tsx)
- [PlatformFeeConfigurationDialog.tsx](../../../../../../../vehicle-management-frontend/vehicle_management_react/src/features/billing/components/PlatformFeeConfigurationDialog.tsx)
- [Schema tài chính hiện hành](../../../../../src/main/resources/db/migration/V20261203160900__billing_and_finance.sql) — ví, sổ giao dịch, yêu cầu nạp/rút, phương thức thanh toán và phí nền tảng; đối chiếu điều kiện thực thi tại use case/policy bên trên.
- [Bộ quyền phí nền tảng hiện hành](../../../../../src/main/resources/db/migration/V20261203161400__seed_security_reference_data.sql) — quyền quản trị phí và các gán vai trò trong bộ seed hiện hành.
- [Cấu hình tài chính mặc định](../../../../../src/main/resources/db/migration/V20261203162500__seed_system_policies_and_finance_configuration.sql) — bản seed billing.platform_fee_configuration; không dùng giá trị mặc định thay cấu hình thực tế của môi trường.

## Review và bằng chứng
Đáp án được soạn từ code, chưa phải nghiệm thu model. Root chạy test nghiệp vụ/financial oracle riêng trước live. Callback/cổng thanh toán phải sandbox hoặc giả lập; Google embedding/generation khi đo chất lượng phải thật. Không thử giao dịch tiền thật. Chưa công nhận kiểm thử đồng thời DB chỉ từ unit test.

## Lịch sử phiên bản
- 1.0.1, 2026-12-04: đặt tiêu đề riêng cho cơ sở tính, hiệu lực, xem trước, ưu tiên quy tắc và đối soát; giữ nguyên nội dung quy tắc, ADMIN và DRAFT.
- 1.0.0 — 2026-11-29: đối chiếu code, tách scope tài chính cá nhân/tổ chức/quản trị phí và giữ DRAFT.
<!-- authoring-only:end -->
