# Phân tích lỗi mô tả quy tắc bị chặn nhầm

Cohort batch-07-20261130T135528Z hoàn tất 7 ca với 9 HTTP Google thật. Cả hai raw generation GEN01 (capture142) và GEN03 (capture146) có finishReason STOP và JSON đầy đủ; delivered answer là handoff do UNVERIFIED_ACTION_SUCCESS_CLAIM. Không phải lỗi quota, truncation hoặc thiếu JSON. Raw và lỗi cũ được giữ nguyên trong target/ai-knowledge-live và manifest.

GEN01 mô tả doanh thu là tổng tiền của tập hóa đơn đã thanh toán; GEN03 mô tả điều kiện cần có lượt kết thúc hoặc hóa đơn thanh toán hợp lệ trước đánh giá lần đầu. Nguồn dashboard và reviews xác nhận hai quy tắc này. Không câu nào xác nhận giao dịch của tài khoản hiện tại, hoàn tiền hoặc thao tác bot đã thực hiện. Đây là sai phân loại của guard, tách khỏi đánh giá đủ ý: GEN03 vẫn bỏ điều kiện quyền và chủ thể trong candidate, và delivered của cả hai vẫn FAIL.

Bản sửa guard v5 chỉ nhận hai cấu trúc mô tả tập hóa đơn/điều kiện bắt buộc, xét riêng từng span. Không miễn theo STATIC_KNOWLEDGE, không miễn toàn câu, không cấp toolSucceeded. Chủ thể tôi/hệ thống, suffix quy về người dùng, và claim nối tiếp trong cùng mệnh đề vẫn phải bị chặn. Dấu phẩy/chấm/xuống dòng tiếp tục tạo boundary; claim thứ hai nối bằng “và/đồng thời” không thừa hưởng miễn trừ vì đã có success span trước đó. Citations, secrets, identifier checks và yêu cầu business tool giữ nguyên.

Suite tái hiện trước sửa gồm 44 ca có đúng 3 lỗi: hai mô tả bị chặn nhầm và một selector chọn nhầm loại đoạn. Log rule-description-guard-red.log được giữ để đối chiếu. Sau sửa phải lưu riêng green-suite và cohort mới; không đổi gold/main/holdout hoặc biến output cũ thành PASS.

Selector v2 dùng term-set của câu gốc cùng các facet, tránh việc alias chung “tài liệu lưu trữ” chọn FAQ thao tác thay cho nguyên tắc nguồn chính sách. Điểm DB không bị thay; cache policy v6 bỏ payload v5. Giới hạn ba facet còn nguyên, chưa khẳng định coverage toàn corpus.

Review còn phát hiện GEN01 khai báo ngày 28/11 nhưng preflight thiếu date nên API chọn tuần mặc định. Harness bổ sung declared fromDate/toDate khi đường dẫn dashboard chưa có tham số ngày; giữ nguyên explicit range và negative một phía. Financial oracle phải xác nhận đúng cửa sổ khai báo ở cohort mới. Không sửa fixture scope hoặc oracle để hạ lỗi.

Trạng thái: chờ green suite, source security review và live mới; chưa nghiệm thu.

## Kiểm chứng sau sửa
115 kiểm thử trong 10 lớp qua, không lỗi; [red/green evidence](evidence/batch-07/rule-description-guard-tests.json). Review source độc lập chưa thấy bypass mới: [guard/selector v6](batch-07-guard-selector-v6-code-review.md). 61 fixture tài chính đã hoàn tất bằng API socket thật, GoogleHTTP0; GEN01 dùng đúng ngày 28/11, SQL oracle doanh thu140, kỳ trước80, phí14, hiện gửi2, occupancy20%, và hai bãi ngoài quyền403. [Bằng chứng](evidence/batch-07/financial-temporal-fixture-proof.json). Đây chưa là semantic PASS.

## Policy v7 sau review bảo mật
Cohort 141307Z dùng cách diễn đạt công thức khác và vẫn bị chặn; giữ kết quả 1 CONTENT_ONLY, 5 PARTIAL, 1 FAIL. Bản thử nghiệm mở rộng regex bị reviewer phát hiện có thể miễn một claim nối sau “nhân viên đã tính lại và…”. Ba counterexample làm suite security thất bại trước sửa; bản này chưa chạy live. Đã thay wildcard bằng grammar có neo cho chủ thể aggregate, toán tử, đại lượng và loại bản ghi; eligibility cũng dùng cấu trúc cụ thể. [126 kiểm thử](evidence/batch-07/policy-v7-tests.json) qua và [review source](batch-07-policy-v7-code-review.md) đóng blocker ở mức source.
Context pack v7 ưu tiên các dòng nguồn đầy đủ cho từng khía cạnh trước khi chọn thêm dòng theo term hiếm, giữ điều kiện phủ định và giới hạn ký tự/token ước lượng. Đây không phải bảo đảm mọi phần đều đủ; model vẫn có thể bỏ ý có trong pack. Kết quả runtime mới phải được review riêng.

## Cấu trúc công thức “chỉ cộng”
Raw152 của cohort144720Z vẫn là JSON đầy đủ với STOP; lời giải dùng “Doanh thu chỉ cộng số tiền cuối cùng của hóa đơn đã thanh toán”. Grammar nhận “chỉ tính” nhưng thiếu “chỉ cộng”, nên delivered bị handoff dù không xác nhận giao dịch của người dùng. Validator v7 cho phép trạng từ chỉ/được trước các toán tử aggregate đã có, giữ nguyên grammar có neo và toàn bộ kiểm tra actor, ownership, amount, claim nối tiếp. Thêm positive từ raw152 và negative “chỉ cộng lại và hóa đơn đã thanh toán”. Không sửa gold, scope hoặc grading cũ.
