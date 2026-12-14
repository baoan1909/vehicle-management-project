# Bàn giao chatbot Google API — 30/11/2026

## Chạy dự án

Backend cần JDK 21, Maven Wrapper, Docker cho hạ tầng/test. Frontend cần Node/npm. Tạo cấu hình từ .env.example, điền key Google riêng và không đưa .env thật lên Git. Dự án không còn cần LM Studio hay model tải về máy.

Giữ nguyên GEMINI_API_KEY, GEMINI_PROJECT_ID và các cặp dự phòng _1 đến _4, GEMINI_BASE_URL. Luồng đổi model/key, giới hạn quota, timeout, circuit breaker và quyền dùng dữ liệu vẫn được giữ. Không có key hợp lệ hoặc hết quota thì báo lỗi có kiểm soát; không gọi nhà cung cấp local.

## Kho tri thức

Kho hiện có 32 tài liệu: 21 nguồn đợt 1–5, 5 nguồn đợt 6 và 6 nguồn đợt 7. Mốc đợt 5 tách đăng ký công khai khỏi quản trị tổ chức nội bộ được giữ. Bản xuất ở phase-0/knowledge và bản soạn thảo ở phase-0/authoring/knowledge. Tài liệu vẫn DRAFT cho đến khi được rà soát và duyệt qua luồng quản trị. Tài liệu upload cần đúng source, scope, phiên bản, hiệu lực và dấu duyệt.

Bốn đợt có 984 câu (240/240/240/264), bộ nền 120 câu; 24 câu bổ sung ở additional-evaluation.jsonl, tách khỏi runtime. Các kết quả cũ không phải nghiệm thu Google live.

Chạy từ backend:

```powershell
node --test scripts/test-sync-ai-knowledge.mjs
node scripts/sync-ai-knowledge.mjs
.\mvnw.cmd test
```

Frontend: npm ci, npm run lint, npm run build, npm run dev. Chạy từng pha để giảm tải; không vừa compile vừa mở nhiều test DB/browser. Không tự gọi Google live để kiểm key hoặc tăng độ phủ khi chưa được yêu cầu.

## Chuyển DB cũ sang Google-only

Migration V20261126120000__retire_local_ai_provider.sql chạy bởi Flyway khi backend khởi động. Dừng bản backend cũ trước khi nâng cấp, sao lưu DB theo quy trình của team. Không sửa/xóa migration đã áp dụng.

Migration lưu snapshot dữ liệu AI local và audit điều phối cũ vào ai.retired_provider_records, rồi loại cấu hình/model/vector/index local khỏi các bảng đang dùng. Không đổi vector local thành vector Google. Tác vụ assistant local chưa hoàn tất bị dừng với AI_PROVIDER_REMOVED, không tự gửi câu hỏi cũ sang Google. Tài liệu/tác vụ xử lý local chưa hoàn tất được dừng để quản trị viên chủ động xử lý lại, không tự tải nội dung sang Google. Các cột/bảng chuyển chế độ và trigger không dùng nữa được gỡ.

Tài liệu, hội thoại, tin nhắn, trích nguồn và dữ liệu Google được giữ. Google index đã ACTIVE vẫn được giữ; nếu chưa có thì cần dựng/bật bằng model embedding Google. Tài liệu chờ duyệt từng chỉ có staged vector local cần xử lý lại bằng Google trước khi duyệt.

Bảng lưu lịch sử không được ứng dụng dùng để sinh câu trả lời. Không gọi model, đăng ký cấu hình hoặc kích hoạt index tự động từ dữ liệu này. Việc gỡ source không đồng nghĩa migration đã chạy trên DB dev của người dùng.

## Giới hạn nghiệm thu

Google live còn cần kiểm bằng đáp án chuẩn qua API chatbox; kết quả offline, FAQ hoặc nhà cung cấp cũ không chứng minh Google đạt các ngưỡng. Báo riêng câu FAQ, câu Google sinh, tool và hỏi lại. Không dùng HTTP 200 làm điểm đúng nghiệp vụ. Xem ALL_BATCHES_REVIEW_STATUS.vi.md.

## Đợt 5 — quản trị đối tác

Thêm 240 câu chính (60/chủ đề), 40 holdout đóng băng riêng và 4 probe tổng hợp generation. Tập cũ 1.104 câu cùng 24 câu bổ sung giữ riêng và nguyên hash. Registry chính gồm 1.344 câu; không cộng holdout/probe/bổ sung vào đó. Nguồn vẫn DRAFT; duyệt trong DB kiểm thử không phê duyệt DB dùng chung.

Xem [báo cáo đợt 5](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-05-report), [runbook DB sạch](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-05-runbook) và [rubric](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-05-rubric). Trạng thái live, checkpoint, lỗi harness/provider và gate còn thiếu nằm trong báo cáo, không suy từ kết quả các đợt cũ.

## Đợt 6 — vận hành, 29/11/2026

Thêm 5 nguồn DRAFT cho thiết bị/QR/OCR, ca làm, phí nền tảng, ví cá nhân và ví đối tác/đối soát. Registry chính có 1.584 câu, gồm 1.344 câu cũ và 240 câu mới; 40 holdout, 4 probe và 24 câu hồi quy rủi ro giữ riêng. Không nghiệm thu đợt 5 từ kết quả đợt 6.

Runner đã tổng quát thành KnowledgeChatboxGoogleLiveIT, chạy bằng scripts/ai-knowledge/run-google-live.ps1 -Batch 6; script run-batch05-google-live.ps1 vẫn là entrypoint tương thích. Xem [báo cáo đợt 6](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-06-report), [runbook](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-06-runbook) và [review đáp án](phase-0/authoring/evaluation/batch-06-gold-review-status.json). Không thêm provider local, không tự publish DB dùng chung.

Cohort `batch-06-20261129T013450Z` đã thu thập đủ 1.652 ID trên DB kiểm thử riêng: 240 câu chính mới, 40 holdout, 4 probe và 1.368 câu lịch sử/bổ sung, khử trùng 24 ID rủi ro. Có 13 lỗi thực thi; các ca hoàn thành còn NOT_GRADED. Nguồn seed hỗ trợ cũ thiếu review/hiệu lực xuất hiện trong 124 dòng retrieval của 111 ca, nên gate nguồn hợp lệ chưa đạt. Còn review nội dung, chốt gold và human signoff; không coi đây là nghiệm thu hoặc phê duyệt publish.

## Đợt 7

Main mới 240, holdout40 đã freeze, probe4 và risk24 có provenance; toàn registry1.824. [Báo cáo](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-report), [runbook](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-runbook), [phân tích và điều tra đợt6](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-code-analysis). Nguồn chưa duyệt bị loại ở cache/retrieval/index; head archived không quay về bản cũ READY. Không tự duyệt source seed. Null effectivity là biên mở hợp lệ. Chưa nghiệm thu Google hoặc semantic từ các sửa này.
