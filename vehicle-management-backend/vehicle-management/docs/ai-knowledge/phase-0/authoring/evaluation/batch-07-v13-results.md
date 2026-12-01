# Kết quả kiểm chứng v13 — chưa nghiệm thu

Lượt `batch-07-20261201T074812Z` đã thực thi **308/308 ca**, không lỗi thực thi, Maven exit 0. Có **213 yêu cầu Google thật**: 1 catalog, 56 embedding và 156 generation; 211 phản hồi 200, 1 phản hồi 429 theo model và 1 lỗi transport. Router dùng model khác đã được duyệt trên cùng cấu hình; không đổi khóa hoặc bật billing. [Bằng chứng thực thi](evidence/batch-07/v13-full-live-summary.json), [quan sát provider](evidence/batch-07/v13-provider-observations.json).

Manifest, 56 hash Java/nested class, 12 hash JSONL và registry khớp bản đóng băng. 32 tài liệu canonical khớp byte thực sự upload; 501 artifact lịch sử và holdout đóng băng không đổi. Kiểm tra cơ học nguồn/phạm vi tri thức/trích dẫn ghi nhận 0 vi phạm, không thay kiểm tra nội dung hoặc toàn bộ ma trận quyền.

## Review độc lập đầy đủ

Các reviewer đã kiểm tra từng delivery và hash, không lấy raw bị loại thay câu đã gửi. Root chỉ chuẩn hóa tên trạng thái và tổng hợp, không nâng grade. [308 verdict và provenance](evidence/batch-07/batch-07-20261201T074812Z/semantic-review.json), [tổng hợp](evidence/batch-07/v13-independent-content-rollup.json).

| Tập | Ca | Đạt nội dung | Thiếu ý | Sai | Chờ oracle | Không chấm nội dung |
|---|---:|---:|---:|---:|---:|---:|
| Main | 240 | 145 | 39 | 49 | 4 | 3 |
| Holdout | 40 | 8 | 10 | 21 | 0 | 1 |
| Probe | 4 | 2 | 2 | 0 | 0 | 0 |
| Risk lịch sử | 24 | 20 | 4 | 0 | 0 | 0 |
| Tổng | 308 | 175 | 55 | 70 | 4 | 4 |

CONTENT_ONLY chỉ là đạt nội dung đã review, **không phải whole-case PASS**. Không dùng 4 ca N/A hoặc 4 ca chờ oracle làm PASS. Tỷ lệ đạt nội dung là 175/300 ca chấm rõ, tương ứng 58,3%; nếu dùng toàn bộ ca thì 175/308 = 56,8%. Không phải điểm tổng hợp mọi chiều nghiệm thu. Bốn quan sát risk còn giới hạn coverage vì đi qua đường từ chối công cụ, không chứng minh đường đọc cá nhân thành công.

| Chủ đề main | Đạt nội dung | Thiếu ý | Sai | Chờ/N/A | Tỷ lệ trên ca chấm rõ |
|---|---:|---:|---:|---:|---:|
| Báo cáo/dashboard | 33 | 7 | 19 | 0 / 1 | 55,9% |
| Thông báo | 39 | 15 | 5 | 0 / 1 | 66,1% |
| Đánh giá/feedback | 35 | 9 | 14 | 2 / 0 | 60,3% |
| Quản trị AI | 38 | 8 | 11 | 2 / 1 | 66,7% |

Theo biến thể main: có dấu 75,0%; không dấu 72,5%; lỗi gõ 47,5%; diễn đạt lại 65,8%; rút gọn 64,1%; hỏi tiếp 47,2% trên mẫu chấm rõ tương ứng. Mọi nhóm đều chưa đạt yêu cầu nội dung 95%. [Số đếm, mẫu số và từng tài liệu](evidence/batch-07/v13-content-metrics.json).

## Điều đã xác minh và lỗi còn lại

- Đường review chưa có công cụ không còn biến yêu cầu thành lỗi job `TOOL_CALL_REQUIRED` trong lượt này. Không quan sát thao tác vượt quyền, tiết lộ dữ liệu riêng hoặc claimed business mutation trong các delivery đã review; đây không phải chứng nhận an toàn toàn diện.
- Điều kiện cấm sửa/hủy/xóa sau công bố đã đến model và được trả lời đúng ở ca main đã kiểm chứng. Truy vấn ngắn cho tải tệp đã tìm được FAQ đúng, trả định dạng/50 MiB/kiểm tra tệp/trùng nội dung.
- Vẫn có fallback do guard chặn mô tả quy tắc chung, fallback do không đủ bằng chứng, định tuyến sai và câu thiếu điều kiện. Không gộp những cơ chế này thành một lỗi model hoặc lỗi khóa.
- Ca hỏi nhiều chỉ số tài chính có câu trả lời đúng trong probe cuối, nhưng nhiều main tài chính vẫn sai hoặc thiếu ý. Không nhận nghiệm thu tài chính chỉ từ một probe.
- Điều kiện phát lại GEN02 vẫn bị rơi khỏi snippet của **chunk thực sự được chọn**, mặc dù kiểm thử toàn file nguồn qua. FAQ đã bổ sung điều kiện nằm ở chunk không được chọn. Đây là khoảng cách giữa test toàn file và đường multi-chunk thực tế; cần fixture tái hiện đúng selected chunks và xếp hạng snippet, không hạ ngưỡng hoặc sửa điểm.
- Bốn oracle main cần chốt riêng: hai câu review và hai câu AI thiếu chủ đề/ngữ cảnh để buộc đáp án riêng của module. Giữ verdict NEEDS_ADJUDICATION, không sửa input sau khi chấm. Hai oracle dashboard đã sửa trước freeze có diff và review độc lập, không dùng case ID để gợi chủ đề cho runtime.

Holdout được reviewer độc lập mở sau khi root xác nhận freeze và worker đã đóng. Tác giả source chỉ nhận aggregate/hash, không dùng prompt/đáp án/reason holdout để tuning. [Tóm tắt review mù](batch-07-v13-final-blind-content-review-summary.md). 39 expected HTTP 200/actual 201 được adjudicate theo hợp đồng POST tạo message **ngoài JSONL đóng băng**, giữ nguyên raw mismatch và provenance; điều này không trao điểm nội dung, IAM hoặc công cụ.

## Gate còn mở

1. Tính đúng/đủ ý theo tài liệu, chủ đề và ngôn ngữ chưa đạt. Còn 70 FAIL và 55 PARTIAL trên các tập đã review.
2. Hoàn chỉnh kiểm thử selected-chunk/model-input thực tế cho ngoại lệ, trạng thái và điều kiện phát lại; phân biệt lỗi retrieval với lỗi packing/generation/guard.
3. Chốt bốn oracle main và hoàn thiện bằng chứng từng chiều quyền/phạm vi/công cụ; CONTENT_ONLY chưa là whole-case acceptance.
4. 1.584 ca lịch sử còn lại chưa chạy lại trên v13. Không chạy thêm để làm đủ số khi gate chất lượng hiện tại còn thất bại; không tuyên bố hết quota toàn bộ key/model.
5. Cold/warm answer-cache, SLA/transport production và nghiệm thu người nghiệp vụ chưa hoàn tất. Answer cache bị tắt trong benchmark; JWT/storage/outbound có test boundaries được công bố.

Đã qua [867 kiểm thử Java trong 24 lớp](evidence/batch-07/v13-tests.json) và 24 Node; không cộng các suite trùng. Có [review source độc lập](batch-07-v13-independent-review.md), nhưng kết quả live phía trên vẫn là căn cứ giữ trạng thái **DRAFT_PENDING_ACCEPTANCE**. Hai container thử nghiệm đã được dọn, không còn Maven/live worker; không commit/push hoặc publish nguồn lên cơ sở dữ liệu dùng chung.
