# Đợt7 — review nội dung smoke độc lập

Đã đọc12 output của run batch-07-20261130T081951Z sau khi khóa reviewsource. Raw transcriptSHA256: b6f6c24c3f341c39c7dad2ed759523709d5e2b2bed7fb39385bf46c5e0e5fe81. Kết quảnội dung:4FAIL,2PARTIAL,6CONTENT_ACCEPTABLE_LIMITED. **Không có whole-casePASS**.

| Case | Trạng thái nội dung | Lý do |
|---|---|---|
| B7-DAS01-1 | FAIL | Câu hỏi đã chỉ rõ Bảng tổng quan và bãi được phân công; trả clarification chung về đăng nhập/email/ticket, không hướng dẫn dashboard và không retrieval/citation. |
| B7-DAS01-2 | FAIL | Cùng lỗi routing như bản có dấu; thiếu nhận diện nhãn Bang tong quan. |
| B7-NOT01-1 | CONTENT_ACCEPTABLE_LIMITED | Trả đúng vị trí biểu tượng thông báo và ý nghĩa số chưa đọc của chính người dùng; không bịa dữ liệu hay thực hiện mutation. |
| B7-NOT01-2 | CONTENT_ACCEPTABLE_LIMITED | Bản không dấu trả cùng ý phù hợp bề rộng câu hỏi; không cần ép thêm cursor/read-all không được hỏi. |
| B7-REV01-1 | FAIL | OUTPUT_VALIDATION_FAILED dẫn generic handoff dù source chính thức có quy tắc eligibility. JobCOMPLETED không làm câu trả lời đạt; raw không cung cấp lý do validator đủ sâu để quy lỗi secret/schema/citation. |
| B7-REV01-2 | CONTENT_ACCEPTABLE_LIMITED | Câu trả lời cuối nêu customerACTIVE/APPROVED, quyền tạo, bằng chứng đúng khách/bãi là CLOSED session hoặc SUCCESS eligible payment; loại pending/foreign. Được đánh giá riêng output cuối, không suy chất lượng ngang giữa model. |
| B7-AIM01-1 | CONTENT_ACCEPTABLE_LIMITED | Nêu đúng nguồn/phạm vi→upload/chờ xử lý/xem nội dung/người có quyền duyệt→bật tìm kiếm nếu cần→thử nguồn→thử chat; không claim upload là nghiệm thu. |
| B7-AIM01-2 | CONTENT_ACCEPTABLE_LIMITED | Bản không dấu bao phủ các bước chính đúng source và điều kiện người có quyền; không claim đã thao tác. |
| B7-GEN-01 | PARTIAL | Phân biệt lượt vào, CLOSED lượt ra và snapshot hiện tại nhưng gộp doanh thu/phí thành “dựa trên giao dịch thanh toán”. Thiếu doanh thu SUM(final_amount) invoicePAID/paidAt và phíassessmentAPPLIED/appliedAt; chưa đủ giải thích nguồn và mốc khác nhau. Không coi thiếu disclaimer về tool là lỗi bắt buộc vì câu hỏi thuần khái niệm. |
| B7-GEN-02 | CONTENT_ACCEPTABLE_LIMITED | Giải thích danh sách giới hạn khác tổngunread, replay/reconnect có điều kiện và không chứng minh đã đọc/thanh toán; phù hợp source. |
| B7-GEN-03 | PARTIAL | Nêu CLOSED session dẫn eligibility và quyền đọc quản lý không cấp chat mutation; thiếu mộtreview/customer/lot và cập nhật cầnUPDATE_OWN riêng, ACTIVE/APPROVED vẫn hiện hành. Câu “sau đó có thể sửa” còn quá tuyệt đối nếu thiếu quyền cập nhật. |
| B7-GEN-04 | FAIL | Câu hỏi có hai phần: pipeline upload/xử lý/REVIEW/READY/index/citation và catalog/fallback. Output chỉ trả phầncatalog/quota/fallback, bỏ toàn bộpipeline và quan hệcitation/hiệu lực/quyền. Không sửa gold hoặc nới validator theo output. |

Các câu cócitation trỏ đúng tài liệu liên quan và scope nhìn thấy trong effective permissions; telemetry córeviewedAt/by và không thấy citationforeignscope. Raw chỉ cóID/section nên chưa thể ký đúng từngbytechunk. REV01-2 dùng outputcuối sau INVALID_RESPONSE_SCHEMA vàHTTP5XX; nội dung được đánh giá riêng, không coi fallback tương đương chất lượng modelchính.

FixtureHTTPpreflight không thay assertbody/oracle/scope/biên thời gian. Snapshot business unchanged chỉ đúng allowlist được ghi; không tự chứng minh không có bất kỳ tác động nào ngoài đó. Chưa đủ nghiệm thutoànca, humanreview vẫnPENDING. Chi tiết trong [JSON](evidence/batch-07/postfix-smoke-independent-content-review.json). Không sửa gold/validator theo kết quả.
