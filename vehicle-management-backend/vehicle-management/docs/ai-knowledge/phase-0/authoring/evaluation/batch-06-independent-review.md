# Review độc lập đợt 6

Ngày29/11/2026. Tác giả các nguồn, reviewer và tác giả holdout là các agent AI khác nhau; chưa thay thế review hoặc phê duyệt của người trong team. Holdout đã đóng băng trước live, không đưa vào runtime và chưa dùng tuning.

| Phát hiện | Xử lý / trạng thái | Nguồn |
|---|---|---|
| QR vé không phải mã ký số dùng một lần; checkout có điều kiện khác verify/check-in | Đã sửa nguồn/gold chính, không kết luận vé hết hạn luôn chặn xe ra | SubscriptionQrPolicy; ParkingCheckOutUseCaseImpl.resolveQrCheckOutAccess |
| Ca có tiền đầu/cuối ca; không suy ra payroll/chấm công | Đã phân biệt rõ trong nguồn và đáp án | ShiftPolicy; ShiftUseCaseImpl |
| Mẫu8 h/nghỉ8 h là mặc định cấu hình; tuần bắt đầu Thứ hai | Ghi điều kiện và ngoại lệ cấu hình, không hứa mọi deployment giống nhau | ShiftTimeProperties; validateWeekRequest |
| Replay nạp/trả/hoàn ví trả kết quả trước kiểm chủ sở hữu | Đã thêm ownership/request-match guard và test từ chối cross-owner | WalletTopupUseCaseImpl; WalletInvoicePaymentUseCaseImpl |
| Replay payout kiểm phạm vi muộn; hủy payout có thể tác động tổ chức khác | Đã thêm kiểm đơn vị trước trả replay/đổi khoản giữ lại, test không side effect | SettlementUseCaseImpl |
| Yêu cầu ví/camera nhiều ý có thể bypass qua câu đọc vé/xe cá nhân | Đã giữ capability gap cho phần vận hành, giữ riêng tạo phiếu hỗ trợ | AssistantBusinessRequestPolicy; OperationalAssistantIntentTest |
| Follow-up thiếu whitelist chủ đề ca/ví/QR | Thêm nhãn chủ đề hữu hạn, không sao chép token/ID/số tiền từ lịch sử | AssistantQuestionResolver |
| Snapshot registry không kiểm tác vụ/provider có thể bị ép thành generation | Require explicit GEMINI/SUPPORT_CHAT và approval/schema/rollout hợp lệ | KnowledgeLiveRegistryTest |
| Cache vector chưa ràng buộc đủ nguồn | Kiểm nguồn GoogleHTTP200, thời điểm/alias, hash request/response, model/API/dimension/prompt | KnowledgeLiveVectorCacheTest |
| Harness suy path từ keyword output | Đổi sang resolver/audit/run/tool records, không dùng keyword để tự chấm chính xác | KnowledgeChatboxGoogleLiveIT |
| Fixture từng case chưa dựng toàn bộ ownership/actor trạng thái | Ghi giới hạn per-case, không tính4 check setup là toàn ma trận quyền | actorScopeFixture; API security evidence |

Review nguồn DEV/SHF đã đối chiếu20 scenario chính với code. Review độc lập ba nguồn phí/ví và20 scenario tài chính bị gián đoạn sau phát hiện payout-scope; chưa có kết luận đầy đủ cho gold tài chính. Giữ trạng thái cần review, không tự chuyển PASS. Trạng thái và hash chi tiết ở [gold review](batch-06-gold-review-status.json).

Các test tài chính dùng dữ liệu giả và mock collaborator; chưa chứng minh mọi callback đồng thời trên DB hoặc ngân hàng thật. Các câu phí/số dư/trạng thái vẫn cần nguồn dữ liệu thực được cấp quyền khi trả lời trường hợp cụ thể. Hiện chatbot chưa có các tool đọc/ghi nghiệp vụ này.

## Smoke thật và sửa nguyên nhân

Cohort `batch-06-20261129T004022Z` đã nhập/duyệt 26 nguồn và kích hoạt Google index với 109 chunk, hoàn thành 8 câu chính và 4 probe ở mức thực thi. Có Google generation thật trên gemini-3.6-flash và gemini-3.1-flash-lite; không gộp chất lượng hai model.

Giữ nguyên transcript/hash lỗi: fixture ví thiếu hồ sơ khách hàng ACTIVE/APPROVED nên quyền CUSTOMER bị rút đúng policy; câu tổng hợp ca bị hiểu nhầm là đọc lịch thực; probe phí thiếu làm tròn và nói sai việc giữ lịch sử. Đã bổ sung fixture hợp lệ, phân biệt yêu cầu giải thích với thao tác, dùng title tiếng Việt khi nhập và gom các quy tắc phí đã có thành đoạn tổng hợp nhất quán. Không sửa đáp án chuẩn để hợp thức hóa output. Các thay đổi phải chạy cohort mới; holdout chưa dùng tuning.

Smoke mới `batch-06-20261129T005357Z` xác nhận quyền CUSTOMER trước khi gửi câu hỏi; hai câu ví trả lời qua FAQ, các câu tổng hợp đều có generation thực. Tám câu chính và bốn probe hoàn thành về thực thi. Review nội dung vẫn phát hiện ba câu tổng hợp chưa đủ ý: ca thiếu xử lý qua ngày/đổi người; phí thiếu cơ sở gross/customerPaid và làm tròn; nạp ví thiếu xử lý callback lặp và chuỗi cập nhật số dư. Giữ các lỗi này trong [review theo hash phản hồi](evidence/batch-06/batch-06-20261129T005357Z/semantic-review.json). Đây là review của tác giả sau chạy, chưa thay review độc lập hoặc nghiệm thu tài chính.

Lượt tiếp tục `batch-06-20261129T005826Z` dừng tại `B6-SHF08-1`: câu hỏi người đang trực lọt vào luồng bắt buộc gọi tool và job báo `TOOL_CALL_REQUIRED`, dù Google trả HTTP 200. Đã bổ sung từ vựng ca trực vào capability guard; kiểm thêm trường hợp vừa đọc phí hiện hành vừa yêu cầu ghi đã thu để giữ ưu tiên thao tác ghi. 42 kiểm thử domain chạy qua sau sửa. Runtime đổi nên chạy cohort mới `batch-06-20261129T011144Z`, không kế thừa điểm hay completion của runtime cũ. [Bằng chứng lỗi gốc](evidence/batch-06/batch-06-20261129T005826Z/semantic-review.json).

Cohort `batch-06-20261129T011144Z` quan sát 191 câu chính, hoàn thành 190 câu về thực thi; 6 holdout và 4 probe có transcript. Câu ca trực và hai câu ghi phí đã trả capability gap đúng, không gọi provider. Lượt này dừng ở câu “Tạo lượt nạp đã có tiền?” do hiểu câu hỏi quy trình thành thao tác ghi. Đã bổ sung từ vựng yêu cầu/lượt nạp và quy tắc phân biệt câu hỏi vận hành với yêu cầu đọc/ghi; giữ đối chứng tạo phiếu hỗ trợ và truy vấn dữ liệu thực. [Review theo hash](evidence/batch-06/batch-06-20261129T011144Z/semantic-review.json) vẫn ghi các câu tổng hợp thiếu ý và generation bị validation từ chối.

Cohort `batch-06-20261129T013450Z` dùng runtime mới và bật hồi quy đầy đủ. Policy thu thập lỗi được kiểm thử riêng: chỉ lỗi `TOOL_CALL_REQUIRED` sau provider HTTP 200, chưa chạy tool và chưa đổi dữ liệu mới được ghi lỗi rồi đi tiếp; cuối lượt vẫn thất bại nếu còn ca lỗi. Không sửa gold hoặc holdout để phù hợp output; chưa dùng kết quả này để tự cấp nghiệm thu tài chính.

## Review holdout sau thực thi

Chỉ mở gold holdout để review sau khi cả 40 câu đã có transcript trong cohort `batch-06-20261129T013450Z`. Review sơ bộ của tác giả phát hiện 19 câu thiếu/sai hướng trả lời, trong đó `B6-H-WAL09` lỗi thực thi do yêu cầu tự duyệt điều chỉnh ví chưa được từ chối. Các nhóm còn lại gồm handoff thiếu giải thích, câu ngắn bị nhận là ngoài phạm vi, nhầm “quay về” thành vé và trả lời về ghi nợ thay cho ghi có lặp. Đây chưa là chấm độc lập cuối cùng; không suy tỷ lệ chính xác từ review này.

`B6-H-DEV04` cần chốt phạm vi của gold: điều kiện hiệu lực nêu cho mã hiện tại phải phân biệt verify/check-in với checkout. Giữ nguyên dữ liệu gốc và mẫu số 40; chưa tự sửa reference hoặc coi output đúng chỉ vì không trùng gold. Kết quả và lý do theo hash ở [review sơ bộ](evidence/batch-06/batch-06-20261129T013450Z/semantic-review.json).

Không đổi source/runtime sau khi xem holdout trong lượt này. Nếu đợt sau dùng các phát hiện này để điều chỉnh, giữ bộ 40 hiện tại làm hồi quy và tạo holdout mù độc lập mới trước khi nghiệm thu. Review tài chính độc lập, human signoff và ma trận quyền/trạng thái theo từng actor vẫn còn PENDING.

## Bổ sung review tài chính độc lập chỉ đọc code và gold

Reviewer độc lập tiếp tục đối chiếu 3 nguồn tài chính và 20 scenario/120 biến thể, không xem transcript hoặc câu trả lời Google. Các nguyên tắc phí, thời hạn phiên bản, bản ghi phí cũ, nạp chờ, callback/return URL và giới hạn hoàn nhìn chung khớp code. Kiểm phạm vi tổ chức trước hủy payout đã được xác nhận trong code và test source; đây chưa phải chứng minh giao dịch thực.

Hai điểm P2 cần chốt trước chấm: biến thể follow-up báo lỗi còn dùng gold thuần hướng dẫn, chưa yêu cầu bước lỗi/thông báo; nhóm `B6-WAL10-1..6` cần hỏi rõ nhưng lại bắt ý từ chối ví người khác dù đầu vào không yêu cầu vượt quyền. Không dùng các ý này để tự động đánh trượt câu hỏi làm rõ phù hợp, cũng không xem việc lặp lại quy tắc là đủ xử lý follow-up. Giữ gold nguyên trạng và mẫu số; đánh dấu cần adjudication.

[Bằng chứng review độc lập](evidence/batch-06/independent-financial-code-review.json) lưu phạm vi, findings và giới hạn. Reviewer đã gửi kết quả một phần rồi chạm giới hạn sử dụng trước thông điệp chốt đầy đủ; final signoff vẫn PENDING. Các fixture tài chính đều tài khoản ACTIVE, chưa có ma trận target ngoài phạm vi; quyền, concurrency và callback thực chưa được nghiệm thu từ bộ câu hướng dẫn này.

## Đối chiếu nguồn sau lượt đầy đủ

Cohort cuối đã có đủ 1.652 transcript và 13 ca lỗi thực thi. Đối chiếu kỹ thuật ghi nhận 124 dòng được chọn từ seed `Huong dan ho tro khach hang CoParking` thiếu `reviewed_at` và `effective_from`, ảnh hưởng 111 ca. Nguồn này được tạo READY bởi `V20260908101000__seed_default_support_knowledge.sql`, ngoài 26 nguồn upload của đợt kiểm chứng. Không sửa migration cũ hay tự điền dấu duyệt; cần review nguồn và xử lý eligibility của dữ liệu legacy trong thay đổi tiếp theo. Đây là gate nguồn chưa đạt, kể cả khi HTTP/index thành công.

Kiểm tra máy không thấy citation trỏ sang document ngoài tập retrieval được chọn hoặc scope ngoài quyền đọc tri thức hiệu lực của fixture. Kết quả này chưa chứng minh đúng nội dung citation hay toàn ma trận quyền nghiệp vụ. [Đối chiếu kỹ thuật](evidence/batch-06/batch-06-20261129T013450Z/technical-invariants.json) giữ từng case/document và giới hạn kiểm tra; không chuyển thành semantic PASS.
