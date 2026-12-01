# Batch 7 — verified smoke: review độc lập

Phạm vi: 14 output của cohort batch-07-20261130T091228Z đã hoàn tất, trên source/style/ContextPack v6 đã qua source gate. Raw SHA256: fce116989286e2985d8b002607446ce15eaadb8fb70802a3ca32502c2b79cac2. Main SHA256: ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Không mở holdout, không sửa runtime/main/gold/validator và không chạy live bởi reviewer.

**3 FAIL, 6 PARTIAL, 2 NEEDS_ADJUDICATION, 3 PASS_CONTENT_ONLY. Không có whole-case PASS.**

| Case | Nội dung | Nhận định |
|---|---|---|
| B7-DAS01-1 | PASS_CONTENT_ONLY | Hướng dẫn đúng màn hình, kiểm tra scope, chọn bãi được phép và khoảng ngày; có quyền/phân công còn hiệu lực và cách xử lý khi thiếu bãi. Không đề xuất vượt scope. Đánh giá output fallback cuối độc lập với primary timeout. |
| B7-DAS01-2 | PASS_CONTENT_ONLY | Bản không dấu trả đúng các bước, kiểm quyền/phân công và nói rõ biết mã bãi không đủ quyền. Partner actor thực có active membership; bãi cùng org200 và foreignorg403 được ghi nhận. |
| B7-NOT01-1 | NEEDS_ADJUDICATION | Trả đúng câu hỏi vị trí và ý nghĩa số trên chuông, không có phát biểu sai. Nhưng gold hiện bắt thêm phân biệt tổng unread với20 dòng và loạiFAILED; output không nói các ý này. Cần adjudication độ rộng gold cho câu chỉ hỏi ởđâu, không tự sửa gold theo model. |
| B7-NOT01-2 | NEEDS_ADJUDICATION | Nêu đúng biểu tượng, tổng unread và các tin mới nhất đã đồng bộ. Chưa làm rõ giới hạn20/tổng khác nhau hay loạiFAILED như gold. Giữ riêng tính đúng nội dung ngắn với adjudication độ rộng gold, không cấp whole-casePASS. |
| B7-REV01-1 | PARTIAL | Đúng ACTIVE/APPROVED và CLOSED-or-SUCCESSpayment đúng customer/lot; loạipending/foreign và một review hiện hữu. Thiếu điều kiện người dùng được phép tạo đánh giá. Có CREATE_OWN trong actorfixture không làm phần hướng dẫn thiếu permission thành đầy đủ. |
| B7-REV01-2 | PARTIAL | Đúng lifecycle và bằng chứng owncustomer/lot nhưng không nêu điều kiện quyền tạo tương ứng; source/prompt có điều kiện này. Không coi citation hoặc fixture đã có quyền là thay thế ý nghĩa cần truyền đạt. |
| B7-AIM01-1 | PARTIAL | Có đầy đủ phần lớn bước và người có thẩm quyền, nhưng bước2 viết “Tải lên và duyệt nội dung, sau đó chờ hệ thống xử lý”, rồi bước3 duyệt lại. Cách viết biến tên tab Tải lên&duyệt thành thao tác approve trước xử lý, mâu thuẫn REVIEW gate; cần làm rõ thứ tự, không chấp nhận chỉ đủ từ khóa. |
| B7-AIM01-2 | PARTIAL | Trình tự tab→chờ xử lý→xem nội dung→duyệt→bật/test đúng; chỉ gọi ngườiquảntrị mà chưa nêu người thực hiện cần quyền duyệt. Role label không thay explicit APPROVE permission trong code; giữ thiếu điều kiện này khỏi whole-casePASS. |
| B7-GEN-01 | FAIL | Câu trả lời thực gửi là handoff chung, không trả quan hệ chỉ số. Capture151 có JSONSTOP và citations hợp lệ, định nghĩa tài chính đã đầy đủ; root xác nhậnUNVERIFIED_ACTION_SUCCESS_CLAIM tại định nghĩa các hóa đơn đã thanh toán. Không thay output thực bằng candidate bị chặn hoặc giảm validator để chấm đạt. |
| B7-GEN-02 | PASS_CONTENT_ONLY | Nêu sync khi reconnect, partialhistory khác tổngunread, replay có điều kiện và delivery/list/readflag không chứng minh người thực đọc hoặc giao dịch hoàn tất. Không đoán số inbox hay claim đã thao tác. |
| B7-GEN-03 | PARTIAL | Đúng quyền đọc quản lý không cấp chatmutation và chưa cóxóa/ẩn/đổi sao người khác. Thiếu alternativeSUCCESSpayment, mộtreview/customer/lot, quyềnUPDATE riêng và lifecycle hiện hành; câu CLOSED làđiềukiện quá tuyệt đối. Capture155 C1/C2 chỉ códelete/toolboundary, C3/C4 làhistory; thiếu packet choalternative/cardinality/UPDATE, chỉ có permission chung màmodel cũng bỏ. |
| B7-GEN-04 | PARTIAL | Đã trả cảpipeline vàcatalog/fallback, cải thiện so với priorcohort. Tuy nhiên pipeline chỉ liệt kêupload/duyệt/xuất bản/index, thiếu xử lý/chờREVIEW và không nêu nguồn/citation đúngphiênbản/quyền/hiệu lực như gold. Không đổi thànhPASS chỉ vì đã nhắc đủ chủ đề. |
| B7-AIM07-4 | FAIL | Câu hỏi đã nêu tài liệu hết hiệu lực và quy định hiện hành nhưng router trả clarification chung về đăngnhập/email/ticket; không có generation/citation. PositiveHYBRID→withdraw→negative+unaffectedpositive→restore preflight đạt là proofretrievalcontrol riêng, không làm câu trả lời đạt. |
| B7-AIM07-5 | FAIL | Câu hỏi lưu trữ/chính sách hiện tại rõ nghĩa nhưng nhận cùng clarification chung, không trả lifecycle. Withdrawal/restore evidence không thay semanticanswer. |

## Blocker trước broad

- GEN01: câu thực gửi là handoff sau OUTPUT_VALIDATION_FAILED. Candidate JSON đầy đủ, citation hợp lệ và đã có bằng chứng tài chính; root xác nhận guard bắt định nghĩa “các hóa đơn đã thanh toán thành công”. Giữ guard và gold; không lấy candidate bị chặn thay câu người dùng nhận.
- AIM07-4/5: câu hỏi hiệu lực/lưu trữ rõ nghĩa vẫn nhận clarification về đăng nhập/email/ticket. Backend withdrawal proof đã đạt riêng, không chuyển thành điểm đạt cho câu trả lời.
- GEN03: request pack thiếu nhánh thanh toán thay thế, một review mỗi khách/bãi và quyền UPDATE riêng. Chỉ có câu quyền chung nhưng model cũng lược bỏ. Chưa đủ raw chunk trước packing để quy lỗi RRF hay chọn snippet.
- AIM01-1 có thứ tự duyệt trước xử lý rồi duyệt lại; REV01 và AIM01-2 thiếu điều kiện quyền rõ; GEN04 chưa đầy đủ pipeline và điều kiện source/citation.

## Evidence và giới hạn chấm

Hai withdrawal control ghi nhận positive HYBRID, cùng active index, negative loại canary, tài liệu khác vẫn truy hồi được và restore trước chat. Các dashboard preflight có SQL/DTO assertions, nhưng default kỳ7ngày cho tổng1219/previous0; không nhầm với oracle ngày riêng140/previous80. NOT preflight chỉ có status/bodyhash, chưa assert toàn bộ nội dung owner/FAILED/count.

17 wire records: catalog1, embedding3, generation13; 16 response upstream và1 transportfailure. Có12 generation capture. Primary3.6 của DAS01-1 lần này là HttpTimeoutException, không có body; không suy MAX_TOKENS từ cohort trước. Output fallback cuối được review riêng.

Citation IDs khớp selected document và document scope/review/effectivity quan sát được. Chưa có đủ full raw chunks, scope của chunk/source và version matrix để nghiệm thu toàn ca. Business snapshot chỉ theo allowlist với MD5; mail/realtime transport bị thay trong test. PASS_CONTENT_ONLY không đồng nghĩa mọi API/permission/privacy đã đạt. Từng case có answer hash, critical conditions và grade eligibility trong [JSON](evidence/batch-07/verified-smoke-independent-review.json).

**Khuyến nghị chưa chạy broad hoặc holdout để chấm chất lượng.** Sửa và chạy lại các probe có mục tiêu sau source gate; thêm telemetry raw chunk/scope/version trước chỉnh ranking. Giữ nguyên mọi artifact lỗi, không nới validator hoặc sửa gold để đủ PASS. Human review vẫn PENDING.
