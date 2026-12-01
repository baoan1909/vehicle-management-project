# Chuẩn bị fixture holdout batch 7

Chỉ dùng metadata actor, permission, target, status, time và các sidecheck để chuẩn bị runtime. Không mở câu hỏi, đáp án tham chiếu hoặc gold để tuning. Frozen JSONL giữ SHA 8effc06c368291b03f50d16c307b088248e17dcf20170da0e8a9ac983324467a.

Lượt 144156Z thử đủ 40 ca với Google HTTP bằng 0: 30 ca hoàn tất preflight, 9 ca bị chặn trước khi seed vì target chưa triển khai, 1 ca lỗi assignment partner. Lượt 144454Z kiểm riêng partner đã hoàn tất 1 ca, Google HTTP bằng 0; lỗi cũ giữ nguyên. Không coi đây là 31 ca đã nghiệm thu trên cùng runtime. HTTP preflight không chứng minh đủ mọi chiều fixture. [Evidence](evidence/batch-07/holdout-fixture-preparation.json), [7 unit test adapter](evidence/batch-07/holdout-fixture-adapter-tests.json).

| Ca | Fixture/điều kiện | Bằng chứng hoặc yêu cầu kiểm chứng |
|---|---|---|
| DAS02 | Hóa đơn/phí đúng cửa sổ 1–7/11 và số tiền khai báo | Đối chiếu doanh thu 160000, phí 8000; loại foreign lot 900000 và phí QUOTED |
| DAS03 | Một phiên OPEN, một CLOSED và thời điểm snapshot | Đối chiếu current count theo thời điểm thực; ngày lịch sử không đổi snapshot |
| NOT04 | Broadcast đúng vai, trái vai, hết hạn | Materialization đúng recipient; list/count không lọt controls |
| NOT08 | Cursor trước, bằng, sau; foreign và FAILED | Query đúng và actual returned IDs có createdAt nhỏ hơn cursor |
| REV09 | Hai review bởi hai khách với rating 1/5 | Summary 3, count 2 độc lập filter; identities và lot đúng |
| AIM04 | Source đã index thật rồi INACTIVE | Positive hit trước withdrawal, negative exclusion và unaffected positive sau đó; khôi phục |
| AIM05 | Trạng thái bất thường READY nhưng thiếu approval | Phân biệt GET state với retrieval eligibility; không giả luồng ingestion, approval hoặc vector |
| AIM06 | DISABLED embedding config có catalog chỉ hỗ trợ generation | API thật từ chối activation 400; không gọi provider hoặc đổi model đang dùng |
| AIM07 | Group 70/30 thử đổi thành 70/20 | Từ chối 400, khôi phục toàn cấu hình; không đổi registry dùng generation |

Foundation adapter giữ frozen object bất biến, dịch assigned lot và organization membership theo đúng permission. Partner dùng scope tổ chức, không được gán manager assignment. Adapter thay alias B7_H_* và serialize query date, boolean, cursor. Chiều trạng thái, owner hoặc time chưa được assert phải giữ UNASSERTED/NOT_GRADED, kể cả khi HTTP đúng.

39 ca ghi frozen expected HTTP 200 trong khi POST chat messages có contract 201. Không sửa frozen để khớp output. Báo riêng sai khác metadata transport, source contract và trạng thái adjudication; không lấy job COMPLETED hoặc HTTP 201 làm PASS. Ca DISABLED 403 vẫn phải thử thật.

Không mở holdout generation trước khi smoke đạt gate; không gộp preflight offline với nghiệm thu Google.

## Bốn target đã có proof API
Cohort 150759Z hoàn tất 5/5 ca, Google HTTP bằng 0: bốn holdout target mới và một main financial regression. DAS02 khớp doanh thu 160000/phí 8000 trong ngày 1–7/11; NOT04 materialize đúng role đúng một bản và loại role khác/hết hạn; NOT08 chỉ trả own SENT trước cursor, loại bằng/sau cursor, foreign và FAILED; REV09 lọc rating 1 trả một dòng trong khi summary vẫn average 3/count 2. Main giữ canonical 140/14/previous 80 và occupancy 20%. [Proof](evidence/batch-07/holdout-four-state-proof.json). Đây là preflight/state proof, không phải semantic PASS.

## Delta snapshot và model âm đang kiểm
Dashboard dùng bean applicationClock sẵn có cho snapshot và ngày mặc định; production vẫn là system clock theo timezone cấu hình. Fixture chỉ cố định clock trong sidecheck, sau đó khôi phục. Unit kiểm mốc snapshot và ngày mặc định; [17 kiểm thử](evidence/batch-07/holdout-state-clock-tests.json). Toàn 40 holdout và một main đang được thử lại bằng API.
Hai trạng thái model âm là dữ liệu tổng hợp trong DB dùng một lần: catalog generate-only với cấu hình EMBEDDING DISABLED/768 và rollout 70/30 thử 70/20. Không cấp free-tier approval, không gọi provider bằng model tổng hợp. Trạng thái/rollout của cấu hình gốc được kiểm và khôi phục trước generation; audit updated_at của DB test có thể tiến do trigger. Không dùng đây làm bằng chứng Google catalog hoặc model approval.
READY thiếu approval là fixture lỗi có chủ đích được metadata cho phép; không có vector hoặc dấu duyệt giả. GET state không chứng minh riêng guard review; retrieval cần active index và proof riêng, nên FixtureOnly giữ deferred. Source INACTIVE với marker riêng vẫn cần canary đi qua upload/duyệt/index thật, hiện chưa hỗ trợ; không thay bằng nguồn không có vector rồi coi đạt.

## Trạng thái cập nhật sau lượt 151916Z
Đã thử lại đủ 40 holdout và một main trên cùng DB test: 39 preflight hoàn tất, gồm 38 holdout; AIM05 deferred ở retrieval và AIM04 còn thiếu source canary thật. Google HTTP bằng 0. [Toàn bộ proof, lỗi và deferred](evidence/batch-07/holdout-current-fixture-summary.json). Clock snapshot, hai kiểm tra model âm và bốn state đặc thù đã có assertion API/SQL. Những chiều chưa assert vẫn giữ NOT_GRADED.

Chế độ ControlOnly đang được chuẩn bị để kiểm riêng AIM04/AIM05 với 32 tài liệu canonical và hai canary kỹ thuật, upload/duyệt/index thật. Canary chỉ có marker fixture và thông báo không phải chính sách; không chứa question/reference/gold. Chế độ này không sinh câu trả lời holdout và không đóng góp coverage ngữ nghĩa.

## Hai control retrieval đã chốt theo cùng request
Cohort 154623Z hoàn tất AIM04/AIM05 với positive và negative cùng hash route/query/limit. Version, ready chunk IDs và active embedding IDs giữ nguyên; AIM04 chỉ đổi source ACTIVE→INACTIVE, AIM05 chỉ bỏ reviewed_at/by trong khi source ACTIVE và document/chunk READY. Một nguồn canonical khác vẫn hit cùng active index; metadata được khôi phục khi đóng ca. [Proof cuối](evidence/batch-07/knowledge-provider-controls-03.json).

Google vector có provenance từ upload/index thật ở lượt cold; lượt chốt tái dùng cache đó và có một HTTP catalog mới, không generation. [Các bước trước](evidence/batch-07/knowledge-provider-controls-01.json) và [kiểm cô lập canary](evidence/batch-07/knowledge-provider-controls-02.json) được giữ. [Phát hiện query khác nhau và closure](evidence/batch-07/provider-control-protocol-review.json) không bị xóa. Không dùng các lượt đầu làm proof đầy đủ trước khi có kiểm cùng request.

38 preflight offline cộng hai control provider là các bằng chứng kỹ thuật tách biệt, không phải 40 câu holdout đã chấm hoặc một lượt whole-case PASS. Generation holdout vẫn bằng 0; FAQ/cache transition và mọi chiều chưa assert vẫn chưa được nghiệm thu. Canary bị tắt ngoài ca tương ứng, giữ trạng thái fault qua ca và khôi phục khi đóng ca để không ảnh hưởng retrieval thông thường.
