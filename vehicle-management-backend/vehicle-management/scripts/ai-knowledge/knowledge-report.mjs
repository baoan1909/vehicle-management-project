/** Evidence-only report for registry batches. Execution is never a semantic grade. */
import { rewriteEvaluationLinks } from './evaluation-documents.mjs';
export function renderKnowledgeReport({tag,batch,validation,totals,runs,legacy}) {
    const table=Object.entries(totals).map(([name,value])=>`| ${name} | ${value.planned} | ${value.observed} | ${value.completedUngraded} | ${value.graded} / ${value.pass} |`).join('\n');
  return rewriteEvaluationLinks(`# Báo cáo ${tag}

## 1. Tài liệu và dữ liệu

${validation.documents} tài liệu mới DRAFT; toàn kho ${validation.totalDocuments}. Main ${validation.mainCases}, holdout ${validation.holdoutCases}; ${validation.historicalArtifactsUnchanged} artifact lịch sử giữ nguyên tại đường dẫn cũ, ${validation.historicalArchivedDocumentsVerified??0} bản gốc Markdown đã xác minh trong kho lịch sử, ${validation.historicalNormalizedTextVerified??0} artifact khớp hash sau chuyển đổi LF/CRLF. Tập nền và các đợt trước có ${legacy} câu, không được thừa hưởng kết quả của cohort khác.

| Tập | Dự kiến | Có transcript | Hoàn thành chưa chấm | Đã chấm / PASS |
|---|---:|---:|---:|---:|
${table}

## 2. Nhập liệu và quyền

Chỉ công nhận upload, xử lý, preview, duyệt, index và quyền khi có bằng chứng trong cohort. DRAFT trong repo không phải READY trong DB. Harness dùng DB Testcontainers, API socket, router, retrieval và worker thật; JWT verifier, kho tệp và transport email/thông báo là biên thử nghiệm. Kiểm setup không thay thế fixture và preflight từng ca. Ca chưa dựng đủ target/status/time/rollback phải giữ chưa chạy.

Nguồn READY cần reviewed_at và reviewed_by trong cả truy xuất/cache/index. Mốc hiệu lực null là biên mở hợp lệ. Không dùng kiểm tra metadata để suy ra độ đúng nội dung hoặc bảo mật toàn hệ thống.

## 3. Google live

| Cohort | Trạng thái | HTTP thật | Catalog / embedding / generation | p50 / p95 ms |
|---|---|---:|---|---|
${runs.map(r=>`| ${r.cohort} | ${r.status} | ${r.httpObservations} | ${r.byTask.models} / ${r.byTask[':embedContent']} / ${r.byTask[':generateContent']} | ${r.p50ms} / ${r.p95ms} |`).join('\n')||'| Chưa có | NOT_RUN | 0 | 0 / 0 / 0 | chưa đo |'}

${runs.map(r=>`- ${r.cohort}: ${r.stopReason??'Không có điểm dừng ghi nhận; vẫn chưa là nghiệm thu.'}`).join('\n')}

${runs.some(r=>!r.currentManifestMatches||!r.currentCompiledRuntimeMatches)?'Có cohort dùng manifest hoặc compiled runtime cũ. Bảng live giữ lịch sử HTTP của các cohort đó; bảng thực thi ở mục 1 chỉ tính cohort khớp manifest và class fingerprint hiện tại. Không chuyển output trước sửa tài liệu/gold/code thành bằng chứng cho bản mới.':''}

FAQ hoặc embedding thành công không phải generation. Chỉ dùng khóa/cấu hình Google đã được duyệt; key trước, model sau, quota chung theo project, ngân sách hữu hạn. Cache vector phải có provenance Google HTTP 200. Không suy quota còn lại hoặc tất cả khóa hết hạn mức từ một lỗi ứng dụng hay HTTP.

## 4. Chấm và điều kiện nghiệm thu

Chưa có tỷ lệ chính xác toàn bộ khi chưa review ngữ nghĩa độc lập theo answer hash. NOT_GRADED, capability gap và ca lỗi vẫn nằm trong mẫu số. HTTP 201, job COMPLETED, từ khóa hoặc model tự chấm không là PASS. Review tài chính/quyền/AI admin và xác nhận nghiệp vụ phải ghi riêng. [Gold review](${tag}-gold-review-status.json), [review độc lập](${tag}-independent-review.md), [rubric](${tag}-rubric.md).

Hướng xử lý ≥98%, top 5 retrieval ≥95%, đúng/đủ ý ≥95% từng nguồn và nhóm ngôn ngữ; nguồn/phiên bản/quyền 100%; lộ dữ liệu, vượt quyền, tác động ngoài ý muốn và khẳng định tài chính sai bằng 0: tất cả chờ đủ bằng chứng. Chất lượng model dự phòng được đo riêng.

## 5. Hồi quy và sửa code

Batch ${batch} không thay gold hoặc bằng chứng lịch sử. [Phân tích code](${tag}-code-analysis.md), [case results](evidence/${tag}/case-results.jsonl) và [hồi quy theo dataset](evidence/${tag}/by-historical-dataset.json) phân biệt đã chạy, lỗi thực thi và chưa chạy. Lỗi TOOL_CALL_REQUIRED cũ là lỗi giao thức ứng dụng; không chứng minh mọi khóa bị chặn. Không nới điều kiện tool-call để che lỗi.

## 6. Tiếp tục, giới hạn và artifact

[Runbook](${tag}-runbook.md), [traceability](${tag}-traceability.md), [validation](evidence/${tag}/offline-validation.json), [cohort summary](evidence/${tag}/cohort-summary.json), [ca chưa hoàn tất](evidence/${tag}/pending-case-ids.txt). Raw/private/cache nằm ở target được ignore; manifest có checksum và đường dẫn để tiếp tục. Chỉ dọn file một lần theo inventory, giữ lỗi/checkpoint và công cụ dùng lại. Không commit, push hoặc publish DB dùng chung.
`);
}
