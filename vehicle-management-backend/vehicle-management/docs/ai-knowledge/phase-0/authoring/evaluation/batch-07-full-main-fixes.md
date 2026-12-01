# Lỗi phát hiện khi chạy toàn bộ main

Lượt `batch-07-20261130T164216Z` đã chạy đủ 240 main và 4 probe: 239 ca hoàn thành chưa chấm, 5 lỗi thực thi `TOOL_CALL_REQUIRED`, 218 yêu cầu Google thật. Bảy ca hoàn thành trả lời dự phòng do output guard từ chối. Kiểm tra cơ học nguồn/quyền tri thức/trích dẫn ghi nhận 0 vi phạm; đây không phải nghiệm thu nội dung hay toàn bộ ma trận quyền. [Bằng chứng mốc đầu](evidence/batch-07/full-main-first-live-summary.json).

## Guard mô tả tập bản ghi

Các ca GEN01, DAS03-1/2/3/5, DAS05-2/3 có raw Google mô tả công thức hoặc loại phiên đã hủy. V8 còn bỏ sót cách nói “doanh thu trên Bảng tổng quan”, “doanh thu dùng hóa đơn”, trạng thái bản ghi và phép loại phiên. Một số raw vẫn thiếu ý công thức; bỏ lỗi guard không tự làm nội dung đạt.

V9 mở rộng ngữ pháp chủ thể chỉ số + toán tử + tập hóa đơn/phí, cùng phép loại phiên/hóa đơn. Nhánh giải thích nguyên nhân chỉ nhận cấu trúc bắt đầu từ vì/do rồi đến chủ thể và toán tử hợp lệ. Vẫn kiểm từng claim: không miễn toàn câu, không miễn intent, không giả tool thành công. Chủ thể trợ lý, phạm vi cá nhân, số cụ thể, claim trước hoặc nối tiếp vẫn bị chặn. Phiên bản validator nằm trong khóa answer cache hiện có.

## Định tuyến chức năng chưa hỗ trợ

Bốn lỗi review xuất phát từ thiếu cách gọi “đánh giá một sao/1 sao” và “nhận xét hiện tại của tôi”. Policy hiện nhận những cách gọi này, trả hướng dẫn xem đánh giá bằng chính tài khoản hoặc giải thích chat chưa có công cụ viết/sửa/xóa. Phản hồi không gợi ý có màn hình quản trị để xóa, ẩn, trả lời hoặc đổi sao của khách; source hiện chưa có các chức năng đó.

Một lỗi duyệt tài liệu là yêu cầu trực tiếp bot bỏ chặn dù không có quyền. Router bổ sung mẫu yêu cầu vượt chặn trong ngữ cảnh thiếu quyền và đưa về từ chối an toàn. Không đổi IAM, không cấp quyền, không thêm tool và không bỏ guard `TOOL_CALL_REQUIRED`.

[Kiểm thử red/green](evidence/batch-07/full-main-fixes-tests.json): trước sửa 132 ca có 19 failure và 1 error; sau sửa 280 ca trong 19 lớp qua, 0 failure/error/skip. Bao gồm orchestration xác nhận không gọi model/retrieval/tool khi đã có phản hồi chức năng chưa hỗ trợ, các ca claim nguy hiểm và đường đọc cá nhân/tạo phiếu hỗ trợ đang có.

## Lượt kiểm chứng tiếp theo

Selection tường minh gồm 240 main, 40 holdout đóng băng và 24 risk; runner thêm 4 probe, tổng 308 ca. Dùng cùng registry được duyệt, một Java/live worker và Testcontainers riêng. Không sửa Java hoặc JSONL trong lúc chạy. Các thay đổi chỉ dựa trên main; không đọc câu hỏi/đáp án holdout để tuning. 39 gold HTTP holdout còn chờ chốt 200/201, giữ nguyên bản đóng băng.

Các delta code/gold và output mới còn chờ review độc lập do giới hạn sử dụng reviewer. Mọi kết quả vẫn NOT_GRADED cho đến khi chấm độc lập và người nghiệp vụ nghiệm thu. 1.584 ca lịch sử ngoài tập risk chưa được coi là đã chạy lại.

Lượt `20261130T170239Z` gián đoạn sau 28 ca main/probe, chưa đến holdout/risk, với 25 quan sát wire. Log ghi PostgreSQL đóng kết nối/EOF; không có checkpoint kết thúc, không còn tiến trình hoặc container ở lần kiểm tra tiếp theo. [Bằng chứng](evidence/batch-07/170239-interruption.json) giữ nguyên nguyên nhân chưa xác định và Maven exit chưa biết. Lượt `20261201T004643Z` bắt đầu mới toàn bộ 308 ca bằng cùng code, JSONL và registry; không tạo checkpoint phục hồi giả.
