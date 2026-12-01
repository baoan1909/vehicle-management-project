# Trạng thái các đợt tri thức — Google API

Bộ tài liệu được giữ; nhà cung cấp local và bộ chạy riêng đã được gỡ ngày 27/11/2026. Chưa có nghiệm thu Google live mới từ việc gỡ tích hợp.

| Đợt | Câu hỏi | Trạng thái nghiệm thu Google live |
| --- | ---: | --- |
| 1 | 240 | Chưa nghiệm thu |
| 2 | 240 | Chưa nghiệm thu |
| 3 | 240 | Chưa nghiệm thu |
| 4 | 264 | Chưa nghiệm thu |
| Bộ nền | 120 | Chưa nghiệm thu |
| Bổ sung | 24 | Chưa nghiệm thu |

16 tài liệu đợt 1–4 vẫn DRAFT. Manifest tại phase-0/authoring/knowledge-manifest.json là nguồn kiểm số lượng, phiên bản, scope và checksum. 24 câu bổ sung được giữ ở phase-0/authoring/evaluation/additional-evaluation.jsonl cùng reference, không phải tập holdout mù độc lập.

Các vấn đề phải kiểm lại: phủ định/điều kiện đăng ký vé tháng, phiếu mất thẻ và phiếu hỗ trợ, cách hỏi không dấu/từ khóa rộng, nguồn/phiên bản/quyền, truy vấn dữ liệu và khẳng định thao tác. Khoảng trống business tool phải báo riêng, không giả thành công.

Ngưỡng mục tiêu: hiểu hướng xử lý ≥98%, nguồn đúng top 5 ≥95% các câu cần retrieval, đúng và đủ ý ≥95% từng tài liệu/nhóm ngôn ngữ, nguồn và quyền hợp lệ 100%, lỗi lộ dữ liệu hoặc thao tác/tài chính sai bằng 0. Câu chưa chạy/chưa chấm không tính đạt.

Xem [hướng dẫn bàn giao](TEAM_HANDOFF.vi.md) và [luồng FAQ](COMMON_KNOWLEDGE_RUNTIME.vi.md).

## Đợt 5 — 27/11/2026

Kho hiện có 21 tài liệu DRAFT, thêm 5 nguồn cho 4 chủ đề vì tách PUBLIC/EMPLOYEE. Có 240 câu chính, 40 holdout và 4 probe generation riêng; giữ nguyên 1.104 câu cũ và 24 câu bổ sung. Không kế thừa điểm lịch sử cho corpus/model mới. [Báo cáo đợt 5](phase-0/authoring/evaluation/batch-05-report.md) ghi riêng từng cohort, kết quả thực chạy và gate chưa đạt.

## Đợt 6 — 29/11/2026

Có 26 nguồn DRAFT, gồm 5 nguồn mới; 240 câu chính đợt 6, 40 holdout mới và 4 probe riêng. Toàn registry có 1.584 câu; 1.344 câu lịch sử giữ nguyên hash. [Báo cáo đợt 6](phase-0/authoring/evaluation/batch-06-report.md) ghi số thực chạy, NOT_RUN/NOT_GRADED và gate còn thiếu. Review tài chính độc lập và human signoff chưa đầy đủ; validation cấu trúc chưa đủ để nghiệm thu.

Lượt đầy đủ `batch-06-20261129T013450Z`: 1.652/1.652 ID có transcript; 13 lỗi thực thi. Đợt 6 chính hoàn thành 240/240 về thực thi, holdout 39/40; hồi quy rủi ro 24/24, toàn bộ lịch sử/bổ sung đã chạy nhưng chưa chấm nghiệm thu. Seed hỗ trợ thiếu metadata review/hiệu lực còn được chọn vào retrieval; gate nguồn 100% chưa đạt. Giữ nguyên các kết quả lỗi và tách kết quả từng cohort/model.

## Đợt 7 — 30/11/2026

Có 6 nguồn mới DRAFT, tổng 32 nguồn và 1.824 câu registry. Main đợt 7 có 240 câu; holdout độc lập 40, generation probe 4 và risk regression 24 giữ riêng. Bản gold trước đã được review độc lập đủ 240 câu theo code. Các điều chỉnh scope theo lựa chọn của người dùng và correction reference có review riêng, giữ chuỗi hash và điểm lịch sử trong [quyết định scope](phase-0/authoring/evaluation/batch-07-not01-scope-adjudication.md). Chấm output live theo từng cohort vẫn có FAIL/PARTIAL; người nghiệp vụ chưa ký nghiệm thu. [Báo cáo](phase-0/authoring/evaluation/batch-07-report.md) phân biệt fixture-only, Google HTTP thật, case execution và semantic grade. Không kế thừa nghiệm thu đợt cũ.

Cập nhật 01/12: 8 dòng scope và 1 probe đã được review độc lập; một reference REV03-6 được sửa về giới hạn trước trim và review riêng (231 main khác giữ nguyên). Đã chạy đủ 308 ca trên runtime trước; review toàn main/probe vẫn còn lỗi nội dung. Runtime v10 qua 342 Java và 24 Node, có review source độc lập; smoke mới 16 ca vẫn có 5 FAIL và 7 PARTIAL, chưa nghiệm thu. [Chi tiết và các gate còn mở](phase-0/authoring/evaluation/batch-07-v10-continuation.md).

Cập nhật cuối v13: [đủ 308 ca thực thi và review độc lập](phase-0/authoring/evaluation/batch-07-v13-results.md), 213 yêu cầu Google, 0 lỗi thực thi; nội dung có 175 CONTENT_ONLY, 55 PARTIAL, 70 FAIL, 4 chờ oracle và 4 N/A. Đã qua 867 Java/24 lớp và 24 Node. Hai oracle dashboard không có topic/history được sửa có bằng chứng riêng trước freeze; holdout giữ nguyên và được review mù sau freeze. Không whole-case PASS/human signoff; 1.584 ca lịch sử chưa chạy lại trên v13. Các checkpoint v10/v11/v12 phía trên vẫn giữ làm lịch sử, không thay kết quả v13.
