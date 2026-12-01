# Đợt7 — review độc lập sau sửa

Đã đối chiếu120 biến thể/20 scenario của REPORTS_DASHBOARD và AI_ADMINISTRATION cùng2 source docs theo code, trước khi mở raw smoke. Trạng thái: **còn findings; chưa đủ whole-case acceptance hoặc broad run acceptance**. Không mở lại câu/gold holdout, không sửaJava/main/source, không compile/DB/Google.

Đã xác nhận sửa đúng ở source: tổng0 không suy rỗng; requiredIdeas biến thể hẹp DAS02-4/DAS05-4; phân biệt publish/reject/reindex AIM05-4; bỏ rollout100% ngoài câu hỏi AIM08-1..3; phần lớn ideaAI chuyển thành mệnh đề. History helper hiện đọc được string và object.content. Quyềnadmin *_ALL quản lý là global-by-contract; AIM09-6 cho phépGET tài liệu khác tổ chức200 là đúng source, không được tự đổi thành403.

| ID | Mức | Finding còn mở |
|---|---|---|
| PF-01 | P2 | requiredIdeas was split at periods inside .docx/.txt, leaving fragments “Hỗ trợ PDF, .” and “txt, tối đa 50 MiB.” and omitting the complete supported-format proposition. |
| PF-02 | P1 | Helper has notification/review/dashboard records only; AI document/index/config/sentinel aliases are not bound. Root states only14 HTTP preflights proven, not all cases. |
| PF-03 | P2 | Target.id is DOC_A while question and route identify DOC_ORG_B; current metadata normalizer erased the foreign-specific alias. |
| PF-04 | P1 | Seeded dashboard values (100000 revenue,5000 applied fee,active-zone capacity8,lot capacity10) do not implement canonical 140/14 revenue-fee and20/10 occupancy oracles. fixturePreflights only comparesHTTP and hashes response, not DTO values. |
| PF-05 | P3 | Top-level expectedChatHttpStatus403 is correct but fixtureRequirements.expectedChatHttpStatus is absent; selected active cases carry201. Intentional top-level authority should be documented or alias added. |

PF-01 tại batch-07-questions.jsonl:193; PF-03 tại dòng233. PF-02 ở KnowledgeLiveActorFixture:84–86/bind:100–104; PF-04 ở dashboardRecords:155–186 và fixturePreflights:547–561. Root đã được báo blockers trước broad; số14 preflightHTTP đã chứng minh không bị suy thành full coverage.

Các hash input, từng trạng thái sửa và giới hạn nằm trong [postfix-independent-review.json](evidence/batch-07/postfix-independent-review.json). Báo cáo này chốt source review riêng; review nội dung12 output nếu thực hiện sẽ ghi artifact khác và không thay gold/validator theo output. Không có human signoff.
