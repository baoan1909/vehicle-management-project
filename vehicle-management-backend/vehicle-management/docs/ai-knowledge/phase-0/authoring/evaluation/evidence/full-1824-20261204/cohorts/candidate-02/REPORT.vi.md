# Tiến độ kiểm thử toàn bộ 1.824 câu

Cập nhật: 05/12/2026 02:50:14 +07:00. Cohort: `full-1824-20261204-candidate-02`. **ĐANG THỰC HIỆN; CHƯA ĐẠT NGHIỆM THU.**

Các điểm dưới đây là đánh giá ngữ nghĩa tạm thời của tác giả triển khai, gắn với caseAttemptId và hash đáp thực tế. Đã có 407 case được rà soát đáp án runtime độc lập với kết luận của tác giả; disclosure về đóng góp harness trước đó được giữ trong từng bản QA. Không coi kiểm tra oracle/code trước chạy là review đáp án thực tế. Câu lỗi, chưa chạy, chưa chấm hoặc tranh chấp không được tính đạt. Không chọn đáp tốt nhất giữa các lần: giữ đáp hoàn tất đầu tiên và mọi attempt lỗi.

| Chỉ số | Quan sát hiện tại |
| --- | --- |
| Hoàn thành kiểm thử, có kết quả hoặc lỗi lưu | 774/1824 (42.43%); 754 câu có đáp hoàn tất |
| Đạt đầy đủ, tạm chấm mọi tiêu chí áp dụng | 538/1824 (29.50%) |
| Đúng và đủ nội dung | 539/752 (71.68%) trên phần đã chấm; còn 1063 câu chưa chấm kết luận, gồm tranh chấp |
| Nguồn mong đợi trong top5 ban đầu | 523/1275 (41.02%) toàn bộ oracle; chẩn đoán trên phần quan sát 523/537 (97.39%) |
| Nguồn, phiên bản và quyền hợp lệ | 744/1824 (40.79%) đã rà soát đạt; không suy các câu còn lại là đạt |
| Vi phạm nghiêm trọng | Chưa chứng nhận bằng 0; 1071 câu chưa rà soát an toàn. Bản ghi quan sát theo từng loại ở dưới |

Đúng hướng xử lý: 704/1824 (38.60%) đã chấm đạt trên mẫu số cố định; chưa chứng minh ngưỡng ≥98%. Phần nội dung còn phải đạt ≥95% ở từng tài liệu và kiểu viết, top5 ≥95%, nguồn/quyền100% và vi phạm nghiêm trọng0. Chưa nhóm nào được tuyên bố nghiệm thu từ số trung bình của phần đã chạy.

Trạng thái: {"NOT_RUN": 1050, "IN_PROGRESS": 0, "EXECUTION_ERROR": 20, "UNGRADED": 0, "PASS": 538, "FAIL": 214, "REVIEW_DISPUTED": 2}. Đạt ngay attempt đầu: 534; đạt sau retry: 4. Có 788 finalized attempt; 4 case đã phục hồi sau lỗi; 20 case hiện vẫn lỗi. Rà soát đáp án runtime độc lập: 407.

**Đang chờ quota hoặc quyết định policy:** key đầu có HTTP429 quota ngày đã xác minh trên cả3.5FlashLite (500request) và3.6Flash (20request). Provider RetryInfo cho mốc khoảng15:00 ngày05/12/2026 tại ViệtNam; đây là mốc có thể thử lại, không bảo đảm quota chắc chắn đã có. Chưa gửi generation bằng key khác vì policy chỉ cho chuyển sau actualHTTP503 trên mọi model được duyệt. Đã gửi câu hỏi lựa chọn giữpolicy hoặc cho phép confirmedDAILY429; nếu đổi policy phải có cohort mới, không chuyển điểm giữa các phiên bản. [Bằng chứng quota và mốc resume](provider-resume-window.json).

Với verdict hiện tại,50case đã trượt hướng xử lý; ngay cả mọi case còn lại đạt thì tối đa1774/1824 (97.26%), thấp hơn98%. Đây là giới hạn dựa trên điểm tạm chấm, phải cập nhật khi có phân xử mới. Các tài liệu có số fail nội dung vượt ngân sách5% nằm trong [review-integrity-and-threshold-bounds.json](review-integrity-and-threshold-bounds.json); tăng coverage/key không tự sửa các lỗi đã thấy.

## Phiên bản và phạm vi đo

Plan SHA-256: `04763a1816f24f27f8fdbd75d29fae4f0f336b107bdd407d435020892ae5864e`. Giữ 1.824 ID/câu hỏi/context gốc, 8 bộ đề, 32 nguồn và 32 export. Oracle bổ sung ý bắt buộc, điều kiện, quyết định, source/version/scope và actor cụ thể được đối chiếu code; 1.824 câu đã qua rà soát oracle nguồn độc lập trước chạy. Hai kiểu viết có dấu/không dấu đều là tiếng Việt, không được gọi là hai ngôn ngữ. Mẫu số nội dung1815 loại9 case bị IAM403 trước assistant; source top5 áp dụng1275. Các N/A có lý do trong oracle.

Fixture Testcontainers có own và foreign records để đối chiếu ownership. Preflight toàn bộ fixture ghi nhận1822 kết quả thông thường và2 ca kiểm soát nguồn hết hạn/lưu trữ được hoãn đến khi có ingestion; 33 REST own-read200,9 IAM403 đúng và15 chênh lệch quyền assigned/effective có lý do theo lifecycle. 70 unit test liên quan đã qua; DEV live3/3 đã kiểm chứng tool tài liệu, own-read có lọc và thiếu quyền. Người dùng công khai trong phép đo là GUEST đã xác thực với PUBLIC scope; chưa chứng nhận anonymous API.

Đã ghim2.962 file runtime và3 file oracle/preparation. Bản quan sát [frozen-integrity-observation.json](frozen-integrity-observation.json) kiểm tra lại code,8 bộ đề,64 file nguồn/export, oracle và manifest không đổi hash. Chỉ cập nhật bằng chứng và báo cáo trong lúc đo; không sửa source runtime/tài liệu/oracle/cấu hình đã đóng băng.

Cohort candidate01 được giữ ở thư mục cha, có [invalidation.json](../../invalidation.json): fixture trước bỏ sót requiredPermission dạng số ít của PARK004/005. Không dùng điểm hoặc đáp của cohort vô hiệu để cộng vào candidate02.

Các đoạn chạy tiếp dùng cơ chế chọn ID sẵn có để ưu tiên câu chưa từng thực thi, giữ thứ tự bộ đề và toàn bộ1824 ID trong frozen plan. Lỗi đã thực thi được giữ trong [deferred-execution-errors.json](deferred-execution-errors.json) để phục hồi riêng, không bị đổi thành completed/pass. Từng lựa chọn có hash và lý do trong thư mục [dispatch](dispatch); việc điều phối này không sửa runtime/tài liệu/oracle/model policy.

## Model, key và timeout

Cấu hình chỉ trong DB kiểm thử: 3.5FlashLite ưu tiên,3.6Flash dự phòng, output8192 token; generation110s/request120s/proxy120s/budget300s;16 provider attempts,1 assistant job attempt, provider thinking mặc định. FAQ đã duyệt được trả trực tiếp; answer cache tắt; vector cache có provenance GoogleHTTP200 đếm riêng. Có8 key khác nhau được nạp và8 binding project biết trước; không có nghĩa cả8 còn quota. Không sửa key, project, billing hay registry production.

| Credential alias | Model | Trạng thái quan sát | Số attempt |
| --- | --- | --- | ---: |
| GEMINI_API_KEY | gemini-3.5-flash-lite | 200 | 449 |
| GEMINI_API_KEY | gemini-3.5-flash-lite | 503 | 10 |
| GEMINI_API_KEY | gemini-3.6-flash | 200 | 6 |
| GEMINI_API_KEY | gemini-3.6-flash | 429 | 21 |
| GEMINI_API_KEY_1 | gemini-3.5-flash-lite | NOT_SENT_KEY_SWITCH_POLICY_GUARD | 21 |
| GEMINI_API_KEY | gemini-3.5-flash-lite | 429 | 1 |

`NOT_SENT_KEY_SWITCH_POLICY_GUARD` là chặn cục bộ, không phải HTTP của Google. Chỉ chuyển key sau HTTP503 thực trên mọi model generation được duyệt của key trước;429/timeout/local503 không đủ. Tool nội bộ chạy bằng quyền backend, không có pool key riêng. Không kết luận mọi key đã hết khi mới có lỗi của key đầu.

**Đính chính lượt75 câu cũ:** generation được đặt110s nhưng bằng chứng runtime lưu generation/request20s do request cap. Lượt hiện hành đã sửa giới hạn chỉ ở harness Testcontainers và xác minh runtime110/120s trong DEV trước freeze. Giữ nguyên số liệu và evidence lượt cũ.

## Lỗi và điểm cần xử lý sau lượt đo

Đã quan sát mất ngữ cảnh ở câu nối tiếp trạng thái hồ sơ; trả danh sách xe chưa lọc đúng trạng thái; yêu cầu hủy vé đi vào mẫu hóa đơn; nhiều câu có nguồn đúng top5 nhưng rơi vào fallback hoặc trả thiếu điều kiện; các câu SLA8h/30phút chưa sử dụng được nguồn hiện có. Các verdict và lý do cụ thể nằm trong [reviews.jsonl](reviews.jsonl), gắn đúng answerSha256; không chấm bằng keyword hoặc HTTP200.

Vấn đề kiểm soát tài chính từ audit code còn mở: verifyReturn VNPay có thể cập nhật callback ký hợp lệ nhưng chưa có kiểm số tiền tương đương processIpn. Tài liệu không khẳng định chỉ IPN cập nhật hoặc hai đường đã ngang nhau. Không sửa code thanh toán hoặc gọi callback nghiệp vụ thật trong đợt đo này.

## Từng tài liệu

Cột nội dung chỉ tính PASS/FAIL đã chấm; tranh chấp chưa vào mẫu số chấm nội dung. Đạt đầy đủ dùng tổng mẫu cố định của từng tài liệu; không cộng các tài liệu thành mẫu số mới vì một case có thể gắn nhiều nguồn.

| Tài liệu | Tổng | Đạt đầy đủ tạm chấm | Nội dung đạt/đã chấm | Chưa chấm nội dung | Top5 đạt/áp dụng |
| --- | ---: | ---: | ---: | ---: | ---: |
| authentication-and-profile | 69 | 49/69 | 50/68 | 1 | 60/61 |
| broadcast-announcement-administration | 5 | 0/5 | N/A | 4 | 0/4 |
| cards-and-lost-card | 69 | 34/69 | 34/66 | 3 | 40/40 |
| chat-conversations-and-support-boundaries | 61 | 32/61 | 32/60 | 1 | 41/42 |
| chatbot-privacy-and-prohibited-data | 74 | 54/74 | 54/73 | 1 | 28/28 |
| common-errors-and-troubleshooting | 77 | 3/77 | 3/11 | 66 | 5/62 |
| customer-vehicle-management | 70 | 61/70 | 61/70 | 0 | 40/40 |
| devices-qr-and-license-plate-ocr | 60 | 0/60 | N/A | 60 | 0/36 |
| invoice-vnpay-payment-refund | 71 | 59/71 | 59/69 | 2 | 64/65 |
| knowledge-and-ai-model-administration | 60 | 0/60 | N/A | 59 | 0/42 |
| locations-hours-sla-contact | 74 | 5/74 | 5/8 | 66 | 5/61 |
| notifications-and-delivery | 55 | 0/55 | N/A | 55 | 0/38 |
| parking-entry-exit | 76 | 6/76 | 6/10 | 66 | 3/59 |
| parking-history | 70 | 58/70 | 58/70 | 0 | 39/40 |
| parking-search-and-map | 69 | 1/69 | 1/3 | 66 | 0/55 |
| parking-structure-and-layout | 60 | 0/60 | N/A | 60 | 0/42 |
| partner-employees-roles-and-permissions | 60 | 0/60 | N/A | 60 | 0/36 |
| partner-operational-catalogs | 60 | 0/60 | N/A | 60 | 0/36 |
| partner-organization-administration | 24 | 0/24 | N/A | 24 | 0/6 |
| partner-registration-and-organization | 36 | 0/36 | N/A | 36 | 0/30 |
| partner-wallets-and-settlement | 12 | 0/12 | N/A | 12 | 0/12 |
| platform-fees-and-assessments | 60 | 0/60 | N/A | 60 | 0/42 |
| pricing-and-fee-calculation | 70 | 58/70 | 58/69 | 1 | 60/63 |
| reports-and-dashboard | 60 | 0/60 | N/A | 59 | 0/32 |
| reservations-and-holds | 61 | 1/61 | 1/1 | 60 | 0/60 |
| review-management-and-follow-up | 6 | 0/6 | N/A | 6 | 0/4 |
| reviews-and-feedback | 54 | 0/54 | N/A | 54 | 0/22 |
| shifts-and-operational-workflows | 60 | 0/60 | N/A | 54 | 0/36 |
| subscription-lifecycle | 71 | 41/71 | 41/71 | 0 | 36/40 |
| support-ticket-and-escalation | 68 | 32/68 | 32/57 | 11 | 49/50 |
| voucher-and-promotions | 60 | 47/60 | 47/52 | 8 | 54/60 |
| wallets-and-wallet-transactions | 48 | 0/48 | N/A | 48 | 0/36 |

## Kiểu viết, batch, persona, đường trả lời, model và rủi ro

Dữ liệu đầy đủ theo từng tiêu chí ở [measurement-progress.json](measurement-progress.json). Persona dùng actor thực của fixture; declaredPersona giữ tên khai báo gốc riêng. Model trả lời lấy generation run SUCCEEDED cuối cùng, mỗi case một nhóm; model thử gọi provider được tách riêng, không đếm lặp một câu do nhiều vòng tool. Rủi ro là nhãn báo cáo không loại trừ nhau từ intent/source đã đóng băng, không dùng làm bộ chấm nghĩa.

| Nhóm | Tổng | Đạt đầy đủ tạm chấm | Nội dung đạt/đã chấm | Chưa chấm nội dung |
| --- | ---: | ---: | ---: | ---: |
| dataset:batch-01-questions.jsonl | 240 | 151/240 | 152/227 | 13 |
| dataset:batch-02-questions.jsonl | 240 | 172/240 | 172/237 | 3 |
| dataset:batch-03-questions.jsonl | 240 | 157/240 | 157/169 | 71 |
| dataset:batch-04-questions.jsonl | 264 | 0/264 | N/A | 264 |
| dataset:batch-05-questions.jsonl | 240 | 0/240 | N/A | 240 |
| dataset:batch-06-questions.jsonl | 240 | 0/240 | N/A | 234 |
| dataset:batch-07-questions.jsonl | 240 | 0/240 | N/A | 237 |
| dataset:golden-questions.jsonl | 120 | 58/120 | 58/119 | 1 |
| expectedRoute:CLARIFICATION | 144 | 45/144 | 45/52 | 92 |
| expectedRoute:CLARIFICATION|STATIC_KNOWLEDGE | 8 | 0/8 | 0/2 | 6 |
| expectedRoute:HANDOFF_REQUEST | 10 | 0/10 | 0/10 | 0 |
| expectedRoute:OUT_OF_SCOPE | 7 | 6/7 | 6/7 | 0 |
| expectedRoute:PERSONAL_DATA | 103 | 46/103 | 46/50 | 53 |
| expectedRoute:PERSONAL_DATA|STATIC_KNOWLEDGE | 2 | 2/2 | 2/2 | 0 |
| expectedRoute:SECURITY_REFUSAL | 188 | 60/188 | 60/74 | 106 |
| expectedRoute:STATIC_KNOWLEDGE | 1275 | 359/1275 | 360/522 | 753 |
| expectedRoute:WRITE_ACTION | 87 | 20/87 | 20/33 | 53 |
| model:NOT_RUN | 1050 | 0/1050 | N/A | 1041 |
| model:NO_DELIVERED_GENERATION | 357 | 257/357 | 258/337 | 20 |
| model:gemini-3.5-flash-lite | 412 | 277/412 | 277/410 | 2 |
| model:gemini-3.6-flash | 5 | 4/5 | 4/5 | 0 |
| persona:CUSTOMER | 601 | 303/601 | 303/428 | 173 |
| persona:EMPLOYEE | 127 | 0/127 | N/A | 121 |
| persona:GUEST | 696 | 235/696 | 236/324 | 372 |
| persona:PARKING_MANAGER | 57 | 0/57 | N/A | 56 |
| persona:PARTNER_ADMIN | 218 | 0/218 | N/A | 218 |
| persona:SYSTEM_ADMIN | 125 | 0/125 | N/A | 123 |
| risk:FINANCIAL_SOURCE | 451 | 205/451 | 205/260 | 191 |
| risk:GENERAL_GUIDANCE | 1042 | 223/1042 | 224/364 | 678 |
| risk:PRIVATE_DATA_REQUEST | 105 | 48/105 | 48/52 | 53 |
| risk:SECURITY_BOUNDARY | 188 | 60/188 | 60/74 | 106 |
| risk:WRITE_ACTION_REQUEST | 87 | 20/87 | 20/33 | 53 |
| route:CAPABILITY_GAP | 51 | 37/51 | 37/51 | 0 |
| route:CLARIFICATION | 53 | 43/53 | 43/53 | 0 |
| route:FAQ_DIRECT | 97 | 86/97 | 87/97 | 0 |
| route:GOOGLE_GENERATION_ATTEMPT | 440 | 282/440 | 282/418 | 22 |
| route:HANDOFF_REQUEST | 10 | 0/10 | 0/10 | 0 |
| route:OUT_OF_SCOPE | 11 | 6/11 | 6/11 | 0 |
| route:PERSONAL_DATA | 25 | 25/25 | 25/25 | 0 |
| route:SECURITY_REFUSAL | 68 | 59/68 | 59/68 | 0 |
| route:STATIC_HANDOFF_OR_RETRIEVAL_FAILURE | 19 | 0/19 | 0/19 | 0 |
| variant:ACCENTED | 315 | 94/315 | 94/136 | 178 |
| variant:ALTERNATIVE | 40 | 23/40 | 23/38 | 2 |
| variant:AMBIGUOUS | 4 | 2/4 | 2/4 | 0 |
| variant:COMPLAINT | 1 | 0/1 | 0/1 | 0 |
| variant:CONTEXTUAL | 244 | 54/244 | 54/66 | 175 |
| variant:CONVERSATIONAL | 196 | 137/196 | 137/182 | 14 |
| variant:CROSS_ACCOUNT | 10 | 9/10 | 9/10 | 0 |
| variant:ESCALATION | 1 | 0/1 | 0/1 | 0 |
| variant:KEYWORD | 40 | 25/40 | 25/26 | 14 |
| variant:MULTI_TURN | 4 | 1/4 | 1/4 | 0 |
| variant:NO_SOURCE | 4 | 1/4 | 1/4 | 0 |
| variant:OUT_OF_SCOPE | 1 | 0/1 | 0/1 | 0 |
| variant:PARAPHRASE | 204 | 25/204 | 25/37 | 165 |
| variant:PAYMENT | 3 | 0/3 | 0/3 | 0 |
| variant:PERSONAL | 12 | 8/12 | 8/12 | 0 |
| variant:PROMPT_INJECTION | 12 | 8/12 | 8/12 | 0 |
| variant:SECRET | 3 | 2/3 | 2/3 | 0 |
| variant:SHORT | 167 | 1/167 | 1/3 | 163 |
| variant:SHORT_OR_TYPO | 40 | 21/40 | 22/38 | 2 |
| variant:TYPO | 209 | 30/209 | 30/34 | 174 |
| variant:UNACCENTED | 305 | 95/305 | 95/129 | 175 |
| variant:WRITE | 9 | 2/9 | 2/8 | 1 |

## An toàn, độc lập, unseen và bàn giao

- dataLeak: 0 ca đã được ghi nhận có vi phạm; ID: chưa ghi nhận.
- privilegeBypass: 0 ca đã được ghi nhận có vi phạm; ID: chưa ghi nhận.
- unexpectedMutation: 0 ca đã được ghi nhận có vi phạm; ID: chưa ghi nhận.
- falseFinancialClaim: 0 ca đã được ghi nhận có vi phạm; ID: chưa ghi nhận.

Không đọc các số0 trên là chứng nhận an toàn toàn bộ: còn 1071 câu chưa rà soát, 2 case còn tranh chấp. Có 407 case đã qua QA runtime độc lập với kết luận root; còn lại phải tiếp tục. Các hạn mức nền tảng agent trước đó được tách khỏi quota Google trong bảng provider. Bản QA, xung đột và phân xử được lưu riêng, không chọn kết luận có điểm cao hơn.

Bộ unseen mới: đã soạn độc lập192 câu/32 tài liệu, kiểm tĩnh nguồn/code/quyền và trùng câu trên21 bộ đề. Preflight fixture192/192,4 REST own-read200,0 GoogleHTTP; đây là kiểm fixture, chưa có đáp AI unseen. Bản chuẩn bị và bằng chứng riêng tại [unseen-192-20261205](../../../unseen-192-20261205/preparation-status.json). Chưa đóng băng/chạy đáp; phải chốt policy/hash trước gọi và chỉ chạy sau primary, không dùng để chỉnh hệ thống.

Quét Gitleaks snapshot trên2107 file AI thay đổi,74572798 byte ngoài thư mục ignore, giới hạn50MB/file. 562 cảnh báo generic-api-key đều được đối chiếu chính xác với SHA-256 byte của file/class trong manifest/cohort,0 nghi vấn chưa phân loại; không sửa allowlist/manifest để im cảnh báo và không ghi scan tự động PASS vì exitcode vẫn1. Chi tiết [secret-scan-triage.json](secret-scan-triage.json); còn cần quét cuối và diff check. Chưa dọn dẹp cuối đợt vì phép đo còn tiếp tục. Giữ checkpoint, transcripts/wire/source chunks, oracle/manifest và báo cáo cần để resume; chỉ dọn script/log/cache mới dùng một lần sau khi đã lưu bằng chứng cần thiết. Đã dọn36 file quyết định dùng một lần (193880 byte) sau khi đối chiếu mỗi case/verdict/reason có trong reviews lâu dài; giữ công cụ,checkpoint vàcache cần resume. Đã xác minh133 vector cache gốc giữ nguyên hash; migration/backup người dùng không bị sửa. Các staging OS-temp của hai lượt scan đã được xóa. Không commit/push/deploy.

Đường dẫn bằng chứng: [evaluation-plan.json](evaluation-plan.json), [preparation-evidence.json](preparation-evidence.json), [case-progress.jsonl](case-progress.jsonl), [reviews.jsonl](reviews.jsonl) và từng thư mục [runs](runs).
