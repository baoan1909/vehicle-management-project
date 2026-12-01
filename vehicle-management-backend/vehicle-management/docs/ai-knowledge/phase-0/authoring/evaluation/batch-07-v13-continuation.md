# Đóng băng và kiểm chứng v13 — 01/12/2026

Lượt đóng băng đã hoàn thành và được review nội dung đủ 308 ca. [Kết quả cuối v13 — chưa nghiệm thu](batch-07-v13-results.md): 175 CONTENT_ONLY, 55 PARTIAL, 70 FAIL, 4 chờ oracle, 4 N/A. Các đoạn “đang đóng băng” phía dưới là mô tả protocol tại thời điểm bắt đầu, không phải trạng thái còn worker đang chạy.

V13 đã qua [867 kiểm thử trong 24 lớp](evidence/batch-07/v13-tests.json), 0 fail/error/skip; bộ Node có 24 ca qua. [Review độc lập](batch-07-v13-independent-review.md) không có P1/P2 mở trong phạm vi source đã xem. Kết quả unit hoặc review code không thay nghiệm thu câu trả lời thật.

## Bằng chứng trước khi sửa

| Cohort smoke | Ca | Google HTTP | CONTENT_ONLY | PARTIAL | FAIL |
|---|---:|---:|---:|---:|---:|
| 20261201T013527Z — v10 | 16 | 21 | 4 | 7 | 5 |
| 20261201T015134Z — v11 | 16 | 17 | 7 | 5 | 4 |
| 20261201T020654Z — v12 | 16 | 17 | 9 | 4 | 3 |

Mỗi dòng dùng cùng 12 main và 4 probe, có review độc lập theo hash câu trả lời. Lỗi thực thi bằng 0 không biến các câu dự phòng thành đúng. Ba FAIL v12 là các câu tài chính bị output guard chặn. GEN02 còn mất điều kiện phát lại trước khi gửi model; nguyên nhân được xác minh từ retrieval và request thực tế. [Review v12](batch-07-v12-smoke-independent-content-review.md).

## Thay đổi v13

- Guard nhận hẹp thêm cách diễn đạt phép cộng và phủ định tương đương của khoản phí; phản ví dụ tổng bằng 0 vẫn dùng hai nửa câu có cấu trúc cố định và số 0 literal. Các trường hợp cá nhân, ID, số tiền khác hoặc claim nối tiếp vẫn bị chặn. Không giả tool thành công hoặc miễn toàn intent.
- Dàn ý chỉ nhắc giữ ngoại lệ/điều kiện loại trừ liên quan từ bằng chứng; không chứa công thức, status hoặc đáp án nghiệp vụ.
- Chọn dòng trong context tính thêm độ khớp cụm 2–3 từ liền nhau theo trọng số sẵn có. Cụm “kết nối lại” không bị lấn bởi các từ rời rải trong đoạn xử lý lỗi. Vẫn tối đa 4 dòng hoàn chỉnh, 1.500 ký tự mỗi chunk và ngân sách 3.000 token; không thay ngưỡng retrieval, nguồn, quyền hoặc số query.
- FAQ thông báo ghi đủ ba điều kiện phát lại vốn đã có trong luồng chính: chưa đọc, chưa được ghi nhận chuyển tới kết nối và còn trong cửa sổ phát lại. Giữ giới hạn không bảo đảm phát lại toàn bộ hoặc đúng một lần.
- Hai oracle DAS02-4/DAS06-4 đổi sang hỏi rõ màn hình/chức năng vì câu hỏi và lịch sử không xác định dashboard. [Diff và backup](evidence/batch-07/dashboard-missing-module-oracle-correction.json), [xác minh độc lập](batch-07-dashboard-oracle-independent-verification.md). Không đổi câu hỏi, context, actor, quyền, fixture hoặc điểm lịch sử; 238 dòng main còn lại giữ nguyên byte.

Kiểm thử từ chính file canonical đã tái hiện lỗi mất điều kiện phát lại rồi qua sau bản sửa. Reviewer đọc độc lập XML và hash; vẫn cần đối chiếu request và câu trả lời live nhiều chunk để xác nhận hành vi thực tế.

## Lượt 308 ca đang đóng băng

`batch-07-20261201T074812Z`: 240 main + 40 holdout + 24 risk + 4 probe. [Freeze](evidence/batch-07/v13-full-run-freeze.json) ghi 56 hash Java/nested class, 12 hash JSONL, manifest và registry Google. Không sửa source/Java/JSONL trong lúc chạy; không đổi key hoặc model approval. Các model chỉ được dùng trong danh sách đã duyệt, với fallback/cooldown thực tế được ghi riêng.

Main SHA `df9c1cf3fdaf807472a939d35f3015a0b95ed89170fad8c24e30b0c64aaecc66`; probe `6c29abea4855d94abed9d59ade99a80f17cb5b80508413bc598ba93bc098cb61`; holdout `8effc06c368291b03f50d16c307b088248e17dcf20170da0e8a9ac983324467a`. Holdout không dùng tuning. Chỉ mở review nội dung holdout sau khi lượt chạy đóng và fingerprint khớp; giữ review tách tác giả.

Reviewer đã lập [adjudication hợp đồng HTTP](evidence/batch-07/chat-message-http-contract-independent-adjudication.json) theo controller/use case: POST tạo message thành công trả 201. Bản holdout đóng băng vẫn giữ expected 200; nếu áp dụng adjudication phải ghi riêng expected gốc, actual, nguồn và verdict, không sửa JSONL hoặc coi đó là nội dung/IAM đúng.

Chưa kế thừa PASS từ lượt 308 cũ. 1.584 ca lịch sử ngoài risk chưa được coi là chạy lại trên runtime mới. Kết quả cuối vẫn cần đủ review nội dung, quyền/phạm vi, tài chính và human signoff; trạng thái hiện tại là DRAFT_PENDING_ACCEPTANCE.
