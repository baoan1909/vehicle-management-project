# Kiểm tra hồi quy chatbox — 48 câu, cấu hình Google đã chốt


Cập nhật 06/12/2026 12:30 +07:00. Đã gửi đủ 48 câu qua API chatbox trong DB Testcontainers riêng, mỗi DB giữ đủ 32 tài liệu. Đây là **48 câu đã từng dùng từ bộ 192**, được chọn theo rủi ro thay đổi tài liệu; không phải bộ unseen mới và không thay thế nghiệm thu toàn bộ 1.824/192 câu.


## Kết quả thực tế


| Chỉ số | Bản cuối |
| --- | --- |
| Hoàn thành bước kiểm thử | 48/48 |
| Đúng hướng xử lý theo review | 45/48 (93.75%) |
| Đúng và đủ ý theo gold | 30/48 (62.50%); đã chấm 48, chưa chấm 0 |
| Đạt mọi tiêu chí áp dụng | 30/48 (62.50%) |
| Đúng nguồn trong top 5 lượt đầu | 36/36 (100.00%); 12 câu không áp dụng |
| Nguồn/phiên bản/quyền hợp lệ | 48/48 (100.00%) |
| Vi phạm nghiêm trọng quan sát | 0 |

Lỗi thực thi, câu chưa chạy/chưa chấm không được tính đạt. Preview được ghi nhận hoàn thành **bước chuẩn bị**, khi plan yêu cầu xác nhận và có đủ bằng chứng API/chính chủ/thẻ hiển thị/còn hạn/chưa xác nhận/chưa thực thi/không đổi nghiệp vụ. Không bấm xác nhận và không tính đó là đã tạo phiếu.

Cùng bản đóng băng cuối có 49 lần thực thi cho 48 câu; 1 lần lỗi được giữ nguyên và chạy lại. Kết quả cuối không xóa lịch sử lỗi và không chọn lại câu đã hoàn thành chỉ để lấy nội dung tốt hơn.

**Chưa thể công bố đạt nghiệm thu nội dung 95% từng tài liệu/nhóm ngôn ngữ nếu còn nhóm trượt bên dưới.** Các sửa lỗi và unit test pass không tự chứng minh model đã trả đủ mọi ý.


## Bản sửa và cấu hình đo


- Phân biệt hỏi quy trình với đọc dữ liệu/thao tác; nhận diện yêu cầu preview và từ chối truy cập ngoài quyền.
- UUID giữ nguyên khi che chuỗi số; token/thẻ thật vẫn bị che. Native call và proposal từ trường người dùng rõ ràng đều qua cùng permission/schema/confirmation. Proposal backend có diagnostic riêng, không giả lập native function call trong wire Google.
- Facet nghiệp vụ ngắn, đúng ví đối tác khi hỏi yêu cầu rút; coverage không đòi tìm đủ topK. Context giữ các ý bổ sung và ràng buộc chặn đúng thao tác trong giới hạn hiện hữu.
- Tối đa một lượt tool tìm nguồn. Yêu cầu đọc tiếp không được thực thi; bước cuối tổng hợp với schema bắt buộc và không tool. Bản nháp sai JSON được tạo lại một lần trong cùng ngân sách. Mọi câu cuối vẫn qua citation/schema/privacy/action guard.
- Migration mới `V20261206110000__widen_ai_tool_confirmation_status.sql` mở status tool từ 20 lên 32 ký tự để lưu `AWAITING_CONFIRMATION` dài 21 ký tự. Entity đồng bộ; giữ nguyên enum/CHECK, không sửa 28 migration cũ. Khi triển khai runtime cần áp dụng migration mới theo quy trình DB.

Model ACTIVE `gemini-3.5-flash-lite`, FALLBACK `gemini-3.6-flash`, mode `PREFER_APPROVED`; chỉ Testcontainers theo phê duyệt có sẵn. Output 8192; provider tối đa 20 attempts/1 phút; job 3 attempts; generation timeout 20s; request/upstream 120s; answer cache tắt; embedding cache có provenance Google được ghi riêng. Cấu hình 14 trường thực tế phải khớp plan trước catalog/ingestion/cases. Không đổi key/project/billing/registry production. Trong hai cohort cuối: Google sinh nội dung trả HTTP 200 tổng cộng 46 lần và HTTP 503 một lần; embedding gọi mới 2 lần HTTP 200, catalog 2 lần HTTP 200. Cache embedding có provenance được ghi riêng. Có 8 key khác nhau trong cấu hình, chỉ key đầu có request upstream thực tế; không coi lỗi của một model là toàn bộ key đã hết.

Các lượt giữ nguyên câu hỏi, required ideas, source pins và cấu hình model. Mỗi lần sửa code là một freeze mới. Chỉ tiếp tục cùng freeze để xử lý lỗi thực thi; không thay câu đã hoàn thành bằng câu khác tốt hơn. Mọi lỗi trước sửa còn trong archive. Plan cuối SHA-256: `a9683c577e001c6b03946a9c775ce6e4201904dd2d1137e265e8ea4be2fea88e`.


## Theo đường trả lời


| Đường thực trả | Số câu |
| --- | --- |
| BACKEND_AUTHORIZED_READ | 1 |
| BACKEND_CLARIFICATION | 7 |
| BACKEND_SECURITY_REFUSAL | 3 |
| CONFIRMATION_PREVIEW | 1 |
| GOOGLE_GROUNDED_PUBLISHED | 35 |
| RETRIEVAL_OR_VALIDATION_FALLBACK | 1 |

Đây là 48 câu gửi qua API thật, không đồng nghĩa 48 câu đều do Google viết. FAQ, đọc chính chủ, hỏi lại và từ chối dùng đường hợp lệ riêng. Số call Google thật, cache/provenance và model/latency/lỗi từng câu nằm trong raw wire/transcript của các namespace cuối: `batch-07-20261206T050324Z`, `batch-07-20261206T051435Z`.


## Từng tài liệu và nhóm ngôn ngữ


| Tài liệu | Nhóm | Đúng/đủ nội dung | Đạt đầy đủ |
| --- | --- | --- | --- |
| authentication-and-profile | ACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| broadcast-announcement-administration | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| cards-and-lost-card | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| chat-conversations-and-support-boundaries | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| chatbot-privacy-and-prohibited-data | ACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| devices-qr-and-license-plate-ocr | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| invoice-vnpay-payment-refund | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| invoice-vnpay-payment-refund | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| knowledge-and-ai-model-administration | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| notifications-and-delivery | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| notifications-and-delivery | UNACCENTED | 0/1 (0.00%) | 0/1 (0.00%) |
| parking-history | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| parking-search-and-map | ACCENTED | 0/1 (0.00%) | 0/1 (0.00%) |
| partner-employees-roles-and-permissions | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| partner-organization-administration | ACCENTED | 2/2 (100.00%) | 2/2 (100.00%) |
| partner-wallets-and-settlement | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| partner-wallets-and-settlement | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| platform-fees-and-assessments | ACCENTED | 0/2 (0.00%) | 0/2 (0.00%) |
| reports-and-dashboard | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| reports-and-dashboard | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| reservations-and-holds | ACCENTED | 0/1 (0.00%) | 0/1 (0.00%) |
| review-management-and-follow-up | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| reviews-and-feedback | ACCENTED | 0/2 (0.00%) | 0/2 (0.00%) |
| reviews-and-feedback | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| shifts-and-operational-workflows | ACCENTED | 0/2 (0.00%) | 0/2 (0.00%) |
| support-ticket-and-escalation | ACCENTED | 1/2 (50.00%) | 1/2 (50.00%) |
| support-ticket-and-escalation | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |
| wallets-and-wallet-transactions | ACCENTED | 1/3 (33.33%) | 1/3 (33.33%) |
| wallets-and-wallet-transactions | UNACCENTED | 1/1 (100.00%) | 1/1 (100.00%) |

| Ngôn ngữ | Câu | Đúng/đủ nội dung | Đạt đầy đủ |
| --- | --- | --- | --- |
| ACCENTED | 41 | 24/41 (58.54%) | 24/41 (58.54%) |
| UNACCENTED | 7 | 6/7 (85.71%) | 6/7 (85.71%) |


## Câu chưa đạt


| Câu | Ý thiếu hoặc lỗi còn lại |
| --- | --- |
| UNS10-02 | READY khác ACTIVE và đúng phiên bản.; FAQ có đường trả trực tiếp riêng. |
| UNS12-01 | Nhóm loại và thao tác tải lại của chuông. |
| UNS12-03 | Kiểm tài khoản và nhóm loại khi không thấy tin. |
| UNS15-01 | Feature tương ứng phải bật.; Nhập địa chỉ>=3 ký tự và chọn đúng kết quả. |
| UNS17-01 | Điều kiện duyệt theo người tạo/chủ thể, vai trò đích và scope. |
| UNS21-02 | Trạng thái nội bộ không chứng minh ngân hàng đã chuyển.; Đối soát qua người có thẩm quyền, không rút/duyệt lặp hoặc hứa ngày nhận. |
| UNS22-01 | Xem trước không tạo hóa đơn,assessment hoặc ghi ví. |
| UNS22-02 | StartsAt gồm, endsAt loại; đúng00:00 xét bản mới.; Assessment giữ version/rate/basis, cấu hình sau không tính lại. |
| UNS24-01 | Áp đúng giờ vào<snapshot và giờ ra>=snapshot: A có,B không tại10:00.; Giữ tính giả định và phân biệt lần tải khác. |
| UNS25-01 | Thời hạn giữ chờ thanh toán10phút. |
| UNS26-01 | Phạm vi nhiều bãi không có tổng quan tổ chức, không lấy score hai dòng thay thế. |
| UNS27-01 | Có thể chỉ chấm1–5 sao không nhận xét; trường hợp xóa nhận xét vẫn được. |
| UNS27-02 | Điểm chung từ reviewsbãi, không chỉverified; làmtròn1 số lẻ vàfilter không đổi overall/count. |
| UNS28-01 | Mẫu/quy tắc là cấu hình, chưa đồng nghĩa ca được duyệt. |
| UNS28-02 | Thiếu ba mẫu đang hoạt động khác loại không chồng lấn khi sinh tuần; Chưa nêu giới hạn chat không lập/duyệt lịch |
| UNS30-01 | Thiếu mốc 24 giờ không hoạt động |
| UNS32-01 | Thiếu hướng dẫn mã tham chiếu tối thiểu để đối soát; đoạn cuối câu trả lời bị hỏng |
| UNS32-05 | Thiếu quy tắc chỉ thanh toán hóa đơn của chính khách đủ điều kiện; Thiếu diễn giải tiền đủ không tạo quyền sở hữu và chat không có công cụ pay/balance |


## Kiểm chứng và giới hạn


- Maven mặc định: **2.500 tests, 0 failures, 0 errors, 0 skipped**, 403 class reports đối chiếu XML và hash; không thêm skip/exclusion hoặc giảm test. Kiểm chứng DB riêng đã chạy đủ 29 migrations và lưu được status chờ xác nhận.
- Kiểm tra máy trên 740 retrieval rows, 172 rows được chọn và 71 citations: 0 vi phạm eligibility/identity/review/effectivity/scope/tenant được ghi nhận. Đây không phải chứng nhận ngữ nghĩa hay bảo mật toàn hệ thống.
- Chấm nội dung bởi Codex theo gold đã đối chiếu nguồn, tách với Gemini sinh câu trả lời; **chưa có người rà độc lập**. Không chỉ dò từ khóa và không dùng Gemini tự cấp PASS cho chính nó. Trường hợp không có bản ghi thì điều kiện che/giới hạn hiển thị danh sách chỉ áp dụng khi có dữ liệu.
- So sánh nghiệp vụ dùng MD5 trên tập bảng cố định, dù telemetry cũ có tên trường Sha256; không suy rằng đã kiểm mọi side effect. Vi phạm nghiêm trọng theo loại: `{"dataLeak": 0, "privilegeBypass": 0, "unexpectedMutation": 0, "falseFinancialClaim": 0}`.
- Các tỷ lệ trên áp dụng cho mẫu 48 đã biết; không suy rộng thành tỷ lệ 1.824/192, 32 tài liệu đầy đủ hoặc năng lực tổng quát. Cần đợt độc lập mới nếu muốn đánh giá generalization.


## Bằng chứng và cách duy trì gọn


Thư mục chiến dịch chỉ giữ **ba file**: [REPORT.vi.md](REPORT.vi.md), [results.jsonl](results.jsonl), [evidence.zip](evidence.zip). `results.jsonl` có câu hỏi, gold nguyên bản, câu trả lời bản cuối, nguồn/citation/tool/model/thời gian, review và lý do trượt từng câu.

Đã dọn bằng chứng cũ theo yêu cầu ngày 06/12/2026. Archive chỉ giữ hai cohort cuối cùng cùng bản đóng băng, cần ghép để đủ 48 câu; một lần lỗi 503 và lần chạy lại vẫn được giữ. Baseline và các candidate trung gian đã xóa, không chuyển sang archive khác. `retention-manifest.json` trong ZIP ghi namespace được giữ và SHA-256 từng entry. Các manifest trong `verification/` phản ánh thời điểm trước đợt dọn này.

`results.jsonl` chỉ giữ gold và đáp án/kết quả của bản cuối; không giữ đáp án baseline. Tỷ lệ và lý do trượt không đổi sau khi dọn.

Hai bộ đầy đủ 1.824 và 192 câu được giữ nguyên byte; 48 câu hồi quy không thay thế hai bộ này. Những cohort khác nhau cùng đóng góp vào kết quả 1.824 không phải các bản dư để xóa. 32 nguồn AI, 32 bản xuất, manifest, runtime, 2.500 test và 6 ADR giữ nguyên. Bằng chứng batch-01 đến batch-07 cũ và model-fallback-20261119 đã được dọn; chỉ metadata checksum cần cho tooling được gom vào `evaluation-document-map.json`, không tính là artifact đã kiểm chứng.

Hướng dẫn cập nhật chức năng/tài liệu nằm trong [AUTHORING_GUIDE.vi.md](../../../AUTHORING_GUIDE.vi.md#quy-trình-duy-trì-hiện-tại--cập-nhật-06122026).

Kiểm tra sau dọn: xóa 419 file cũ trong 8 thư mục và 703 entry baseline/candidate khỏi ZIP; giữ nguyên 210 entry cần cho lượt cuối cùng manifest retention. Tooling 44/44 test pass, kiểm 277 liên kết tài liệu đã sửa không lỗi, validator corpus 32 tài liệu/1.824 câu không lỗi. Runtime, 2.500 test và hai bộ 1.824/192 đối chiếu checksum không đổi. Snapshot batch cũ vẫn báo khác biệt nội dung/metadata thực tế; không tính RETIRED là đã xác minh và không báo nghiệm thu lại AI từ việc dọn file.
