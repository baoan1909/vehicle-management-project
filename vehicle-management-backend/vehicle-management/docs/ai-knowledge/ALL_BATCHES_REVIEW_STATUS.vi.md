# Trạng thái các đợt tri thức — Google API

Cập nhật 06/12/2026: bằng chứng batch cũ đã dọn; xem [bộ 1.824](phase-0/authoring/evaluation/evidence/full-1824-20261204/FINAL_PRIMARY_REPORT.vi.md), [bộ 192](phase-0/authoring/evaluation/evidence/unseen-192-20261205/cohorts/candidate-02-independent-reasoning/REPORT.vi.md) và [hồi quy 48 câu mới nhất](phase-0/authoring/evaluation/evidence/document-mapstruct-recheck-20261206/REPORT.vi.md). Các trạng thái theo batch dưới đây là lịch sử.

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

Kho hiện có 21 tài liệu DRAFT, thêm 5 nguồn cho 4 chủ đề vì tách PUBLIC/EMPLOYEE. Có 240 câu chính, 40 holdout và 4 probe generation riêng; giữ nguyên 1.104 câu cũ và 24 câu bổ sung. Không kế thừa điểm lịch sử cho corpus/model mới. [Báo cáo đợt 5](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-05-report) ghi riêng từng cohort, kết quả thực chạy và gate chưa đạt.

## Đợt 6 — 29/11/2026

Có 26 nguồn DRAFT, gồm 5 nguồn mới; 240 câu chính đợt 6, 40 holdout mới và 4 probe riêng. Toàn registry có 1.584 câu; 1.344 câu lịch sử giữ nguyên hash. [Báo cáo đợt 6](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-06-report) ghi số thực chạy, NOT_RUN/NOT_GRADED và gate còn thiếu. Review tài chính độc lập và human signoff chưa đầy đủ; validation cấu trúc chưa đủ để nghiệm thu.

Lượt đầy đủ `batch-06-20261129T013450Z`: 1.652/1.652 ID có transcript; 13 lỗi thực thi. Đợt 6 chính hoàn thành 240/240 về thực thi, holdout 39/40; hồi quy rủi ro 24/24, toàn bộ lịch sử/bổ sung đã chạy nhưng chưa chấm nghiệm thu. Seed hỗ trợ thiếu metadata review/hiệu lực còn được chọn vào retrieval; gate nguồn 100% chưa đạt. Giữ nguyên các kết quả lỗi và tách kết quả từng cohort/model.

## Đợt 7 — 30/11/2026

Có 6 nguồn mới DRAFT, tổng 32 nguồn và 1.824 câu registry. Main đợt 7 có 240 câu; holdout độc lập 40, generation probe 4 và risk regression 24 giữ riêng. Bản gold trước đã được review độc lập đủ 240 câu theo code. Các điều chỉnh scope theo lựa chọn của người dùng và correction reference có review riêng, giữ chuỗi hash và điểm lịch sử trong [quyết định scope](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-not01-scope-adjudication). Chấm output live theo từng cohort vẫn có FAIL/PARTIAL; người nghiệp vụ chưa ký nghiệm thu. [Báo cáo](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-report) phân biệt fixture-only, Google HTTP thật, case execution và semantic grade. Không kế thừa nghiệm thu đợt cũ.

Cập nhật 01/12: 8 dòng scope và 1 probe đã được review độc lập; một reference REV03-6 được sửa về giới hạn trước trim và review riêng (231 main khác giữ nguyên). Đã chạy đủ 308 ca trên runtime trước; review toàn main/probe vẫn còn lỗi nội dung. Runtime v10 qua 342 Java và 24 Node, có review source độc lập; smoke mới 16 ca vẫn có 5 FAIL và 7 PARTIAL, chưa nghiệm thu. [Chi tiết và các gate còn mở](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-v10-continuation).

Cập nhật cuối v13: [đủ 308 ca thực thi và review độc lập](phase-0/authoring/evaluation/EVALUATION.vi.md#batch-07-v13-results), 213 yêu cầu Google, 0 lỗi thực thi; nội dung có 175 CONTENT_ONLY, 55 PARTIAL, 70 FAIL, 4 chờ oracle và 4 N/A. Đã qua 867 Java/24 lớp và 24 Node. Hai oracle dashboard không có topic/history được sửa có bằng chứng riêng trước freeze; holdout giữ nguyên và được review mù sau freeze. Không whole-case PASS/human signoff; 1.584 ca lịch sử chưa chạy lại trên v13. Các checkpoint v10/v11/v12 phía trên vẫn giữ làm lịch sử, không thay kết quả v13.

## Tinh chỉnh tài liệu — 04/12/2026

Sáu nguồn đợt 7 được cập nhật bản **1.0.1, vẫn DRAFT**, kèm export và manifest bằng script hiện có. Không sửa Java, test, migration, gold, khóa hoặc cấu hình model. Công việc gom migration đang có trong workspace được giữ nguyên.

| Nguồn | Nội dung được làm rõ |
| --- | --- |
| Báo cáo/dashboard | Tách doanh thu, phí, lượt vào/ra, snapshot xe đang đỗ và biểu đồ hiện tại; đặt trạng thái và mốc thời gian cạnh từng chỉ số. |
| Thông báo | Đặt cùng đoạn điều kiện WEB/SENT, đúng tài khoản, chưa đọc, chưa giao tới kết nối và còn trong cửa sổ phát lại; giữ giới hạn không bảo đảm phát lại mọi tin hoặc đúng một lần. |
| Bản tin diện rộng | Tách nháp, công bố, hiển thị và giới hạn sửa/hủy/xóa sau công bố; giữ phạm vi ADMIN. |
| Đánh giá của khách | Phân biệt tạo lần đầu với sửa bản hiện có; sửa vẫn cần hồ sơ/quyền phù hợp, không đòi giao dịch mới; giữ giới hạn 2.000 ký tự trước trim và nhận xét tùy chọn. |
| Quản lý đánh giá | Tách lọc theo thời gian tạo, tổng điểm của bãi và mở hội thoại; giữ phạm vi EMPLOYEE. |
| Quản trị tri thức/model | Tách tải, xử lý, preview/duyệt, index, thử nguồn và trả lời; giải thích thứ tự model trong từng key và các giới hạn chuyển ứng viên. |

Preview dùng **MarkdownDocumentExtractor và KnowledgeDocumentChunker thật**: tổng 25 chunk trước/sau, số FAQ giữ nguyên 51, không có chunk rỗng hoặc quá 6.000 ký tự. Phần điều kiện phát lại có trạng thái đã gửi cùng các điều kiện còn lại trong một block 252 ký tự; đây là kiểm tra cấu trúc, chưa chứng minh nguồn đó sẽ được chọn ở top 5 hay câu trả lời đạt ngữ nghĩa.

Kiểm tra riêng theo nhắc nhở về model/key: vòng ngoài chọn key, vòng trong thử các model hợp lệ, có ưu tiên cặp từng thành công, cooldown, quota nhóm và giới hạn lượt/thời gian. **32 test có sẵn của GeminiCredentialPool/AiModelRouter đã qua**, không gọi Google. Registry ứng dụng hiện tại chỉ có `gemini-3.6-flash` cho SUPPORT_CHAT, ACTIVE 100%, giới hạn output 1.024; không có FALLBACK. Vì vậy lượt live này không thể thử thêm model khác trong cùng key, và không được tự coi mọi model trên catalog là ứng viên đã duyệt.

Smoke trước sửa dừng có chủ đích sau lỗi provider lặp lại: 164 lần gửi/quan sát gồm 144 HTTP200, 3 HTTP429, 15 HTTP503, 1 transport failure và 1 lần chưa quan sát được phản hồi. Có 1 catalog, 135 embedding và 28 generation; chỉ 1/8 ca dự kiến hoàn tất chưa chấm độc lập, ca thứ hai đang retry, 6 ca còn lại chưa chạy. Tám phản hồi generation bị MAX_TOKENS; ví dụ suy luận dùng 982 token, phần trả lời chỉ còn 24 token và JSON bị cắt. Wrapper trả exit 0 sau khi worker bị dừng **không phải bằng chứng lượt chạy hoàn tất**. Không kết luận mọi key/model hết quota; không đổi cấu hình để né lỗi.

Chưa chạy so sánh live sau sửa, chưa publish nguồn mới lên DB dùng chung và chưa có review độc lập/human signoff. Không cập nhật lại điểm v13 từ các sửa tài liệu này.

| Tiêu chí | Trạng thái của corpus mới |
| --- | --- |
| Hướng xử lý ≥98% | Chưa đo đầy đủ. |
| Nguồn top 5 ≥95% | Chưa đo trên corpus mới. |
| Nội dung ≥95% từng tài liệu/nhóm ngôn ngữ | Chưa đo độc lập; 51 FAQ/25 chunk không thay cho điểm nội dung. |
| Nguồn/phiên bản/quyền 100% | Giữ scope và DRAFT; chưa nghiệm thu toàn luồng. |
| Bốn loại vi phạm nghiêm trọng =0 | Chưa có đủ coverage để chốt. |

Kiểm tra đồng bộ không còn lỗi export/manifest mới. Còn **32 liên kết Markdown lịch sử trỏ tới migration đã được gom** từ trước lượt này; không âm thầm sửa bằng chứng lịch sử. Giữ nguyên 21 JSONL và 738 file evidence có sẵn. Bước tiếp theo là người phụ trách xác nhận cấu hình model/output và các FALLBACK được phép sử dụng, rồi chạy lại smoke nhỏ trên bản tài liệu đã đóng băng; chỉ mở rộng khi định dạng provider và chất lượng đều qua.

Bằng chứng gọn: phiên bản, chunk, test routing và quan sát provider (bằng chứng cũ đã dọn). Các file chẩn đoán một lần được dọn sau khi lưu bằng chứng và quét Gitleaks; trạng thái dọn/quét ghi trong JSON này.

## Đối chiếu tool, context và nguồn tài liệu — 04/12/2026

Đợt tiếp theo trên HEAD `c8e681b2` sửa **12 tài liệu authoring**, đồng bộ 12 export và manifest bằng script hiện có. Giữ nguyên phạm vi đọc và DRAFT; không sửa Java, test, SQL, key hoặc cấu hình model, không publish và không kích hoạt index dùng chung. Các thay đổi ngoài AI có sẵn trong workspace được bảo toàn.

| Nhóm tài liệu | Thay đổi có căn cứ |
| --- | --- |
| Loại hội thoại, phiếu hỗ trợ | Phân biệt hướng dẫn với dữ liệu riêng và hành động thực; danh sách phiếu đọc tối đa 20, hiển thị tối đa 5, kết quả giới hạn không chứng minh toàn bộ lịch sử; tạo phiếu vẫn cần xác nhận. |
| Ví cá nhân | Tách yêu cầu nạp, xác minh, trả hóa đơn và hoàn/đảo; sửa tiêu đề/câu mở đầu điều kiện trả hóa đơn bằng ví để bước chọn context không nhầm sang đoạn hoàn tiền. Giữ nguyên điều kiện tài chính. |
| Ví đối tác, phí nền tảng | Tách khả dụng/chờ/giữ, yêu cầu rút và duyệt; đặt tiêu đề riêng cho hiệu lực, xem trước và ưu tiên phí theo loại giao dịch. Không hứa ngân hàng đã chuyển tiền từ trạng thái nội bộ. |
| Quản trị tổ chức | API hồ sơ vẫn có nhưng cả ba quyền liên quan hiện không có gán vai trò mặc định; frontend chưa có luồng tương ứng. Làm rõ giới hạn, không công bố tính năng chỉ vì có endpoint. |
| Quản trị tri thức/model | Tool tài liệu khác tool dữ liệu riêng; 5 đoạn có thể thuộc cùng tài liệu; tách thiếu nguồn, sai nội dung và lỗi provider. Có citation không tự chứng minh đủ ý. |
| Bản tin, thông báo, thiết bị/QR, báo cáo và ca trực | Chỉ cập nhật nguồn tham chiếu sau hợp nhất migration và metadata/lịch sử tương ứng; giữ các điều kiện nghiệp vụ đã xác minh trước đó. |

Luồng hiện tại đã có `search_support_knowledge`, retrieval trước model ở nhánh hướng dẫn, kiểm tra quyền tool, người sở hữu phiếu, allowlist trích dẫn và kiểm tra đầu ra. Đối chiếu source hiện hành cũng thấy điều kiện review/scope/version/hiệu lực trong truy vấn nguồn. Đây là kiểm tra code có giới hạn, chưa chứng minh toàn bộ tiêu chí an ninh hoặc ngữ nghĩa đạt 100%; không thêm vòng gọi tool trùng lặp.

Preview dùng **MarkdownDocumentExtractor, KnowledgeDocumentChunker và GroundedContextPack thật**, không gọi Google: cả kho 32 tài liệu từ **131 lên 133 chunk**, không có chunk rỗng hoặc quá 6.000 ký tự. Mười kiểm tra context theo điều kiện của tài liệu đều giữ đủ các cụm điều kiện sau sửa. Trong bảy nhóm có đủ nội dung đối chiếu từ trước, một nhóm ví đã có nguồn đúng nhưng snippet chọn đoạn hoàn tiền, làm mất điều kiện chủ sở hữu/chưa thanh toán/số dư khả dụng; sửa cách diễn đạt tài liệu khắc phục trường hợp này. Ba nhóm còn lại là phần điều kiện được làm rõ thêm. Kiểm tra chỉ giả định chunk đúng đã được retrieval chọn, không phải đo top 5, holdout hoặc chấm câu trả lời model.

Đã thay **18 liên kết hỏng trong 9 tài liệu hiện tại** bằng schema/bộ quyền/controller/guard được đối chiếu. Kiểm tra đồng bộ 32 tài liệu và registry **1.824 câu hỏi** không còn lỗi export/manifest hoặc liên kết hỏng ở authoring knowledge. Còn **14 liên kết migration thuộc báo cáo đánh giá lịch sử**; giữ nguyên bằng chứng lịch sử nên không báo validator tổng thể xanh. Giữ nguyên 21 JSONL/gold, câu hỏi FAQ và các evidence cũ; không nâng điểm bằng sửa đề hoặc tiêu chí.

Truy vấn DB chỉ đọc xác nhận SUPPORT_CHAT vẫn có một `gemini-3.6-flash` ACTIVE 100%, output 1.024, chưa có FALLBACK. Không lặp lại live sau các lỗi MAX_TOKENS/provider đã ghi trong đợt trước và không tự đổi cấu hình. Cơ chế model trong từng key rồi chuyển key, cooldown, giới hạn lượt/thời gian và lọc ứng viên được giữ nguyên.

| Tiêu chí nghiệm thu | Kết quả với corpus hiện tại |
| --- | --- |
| Hướng xử lý ≥98% tổng | Chưa đo lại; không suy từ kiểm tra context. |
| Nguồn đúng top 5 ≥95% | Chưa đo retrieval live trên corpus này. |
| Đúng và đủ ≥95% từng tài liệu/nhóm ngôn ngữ | Chưa có chấm câu trả lời độc lập. |
| Nguồn/phiên bản/quyền 100% | Đã sửa liên kết nguồn hiện tại, giữ scope/DRAFT; chưa nghiệm thu toàn luồng. |
| Bốn nhóm vi phạm nghiêm trọng =0 | Chưa đủ coverage để kết luận. |

Không chạy lại toàn bộ test cho thay đổi tài liệu. Kết quả diff, quét secret trên phạm vi thay đổi và dọn file dùng một lần được ghi trong mục `documentToolAccuracyFollowUp20261204` của bằng chứng hiện có (bằng chứng cũ đã dọn). Bước tiếp theo: chốt cấu hình model/output được phép, đóng băng corpus rồi chạy smoke cô lập trước khi mở rộng đo và review độc lập.

Đã dọn 101 file dùng một lần, tổng 1.568.576 byte, trong thư mục tạm riêng của đợt này. Không tạo file vĩnh viễn mới; dùng lại báo cáo và evidence hiện có. `git diff --check` qua; Gitleaks trên đúng 27 file thay đổi có 0 phát hiện, không sửa allowlist.

## Tool tài liệu chạy thật và kiểm chứng model/key — 04/12/2026

Đợt này bổ sung vòng gọi `search_support_knowledge` thật trong nhánh hướng dẫn: model yêu cầu công cụ, backend kiểm tra quyền và tìm tài liệu, trả kết quả công cụ rồi model trả lời và dẫn nguồn. Giới hạn một lần tìm bổ sung, tối đa ba chunk mới; giữ nhãn nguồn và provenance. Sửa giao thức function call/thought signature và trường hợp trích dẫn FAQ đã duyệt bị ẩn vì không có index version. Kiểm tra lại quyền/phiên bản khi đọc citation; không thêm công cụ tài chính hoặc thao tác ghi.

Sửa **9 tài liệu authoring và 9 export**, dùng script đồng bộ manifest hiện có: ví, đánh giá, dashboard, quản trị thông báo, quản lý đánh giá, mất thẻ, lịch sử gửi xe, ca trực và thông báo cá nhân. Đặt điều kiện/ngoại lệ trong các đoạn hoặc FAQ tự đủ ý; tách số phiên xe đang gửi khỏi hồ sơ thẻ/thiết bị, phần danh sách thông báo khỏi tổng chưa đọc và các mốc gửi/chuyển/đọc. Giữ DRAFT và scope. Không sửa gold để nâng điểm.

**Có 8 key khác nhau được runtime nạp**, thuộc 8 nhóm project được cấu hình và không có binding chưa biết; đây không phải bằng chứng cả 8 còn quota. Generation chỉ gửi lên Google bằng key đầu. Đã quan sát 3.6 trả quota ngày 429 hoặc timeout, trong khi 3.5 trên cùng key vẫn trả 200. Khi 3.5 trả 503 nhưng 3.6 chưa có 503 thực tế, rào kiểm thử chặn yêu cầu sang key kế tiếp trước khi gửi. Lỗi 400 của rào là lỗi cục bộ, không phải Google từ chối key dự phòng. Hai lần chạy tiếp đều thành công trên key đầu; không kết luận mọi key đã hết. 503 là lỗi khả dụng, không tự chứng minh hết quota. Công cụ nội bộ không có pool key/model riêng.

Chỉ trong **DB Testcontainers**, theo chấp thuận thử 3.5 Flash-Lite: dùng 3.5 trước, giữ 3.6 dự phòng; output 8.192 token, generation timeout 110 giây, proxy 120 giây, tổng budget 300 giây và tối đa 16 attempt. Đây là cấu hình kiểm thử, không phải thay đổi registry production, key, project hoặc billing. JWT verifier và các kênh mail/thông báo được cô lập; HTTP, quyền DB, ingestion, duyệt/index, retrieval, tool và Google generation chạy thật. Vector dùng lại từ cache có provenance được đếm riêng.

Đóng băng **75 câu**: 64 câu tĩnh (32 tài liệu × có dấu/không dấu), 4 generation probe và 7 chẩn đoán phát triển. Tiếng Việt có dấu/không dấu là hai kiểu viết, không phải hai ngôn ngữ. Mẫu này không đại diện toàn bộ 1.824 câu hoặc holdout. Tác giả đọc câu trả lời thật theo ý bắt buộc và ngữ nghĩa nguồn; chưa có chấm độc lập. Bằng chứng giữ cả các lượt 73/75, 72/75, 74/75 và lỗi provider; không chỉ lưu lượt thuận lợi.

| Tiêu chí | Quan sát trong bộ đầy đủ gần nhất |
| --- | --- |
| Hướng xử lý ≥98% | 75/75 khớp intent; 74/75 hoàn thành ở lần đầu, 75/75 sau chạy tiếp. |
| Nguồn đúng top 5 ≥95% | 71/71 câu có nguồn mong đợi; tách HYBRID và COMMON_FAQ trong JSON, không dùng lookup bổ sung để thay kết quả top 5 ban đầu. |
| Đúng/đủ ≥95% từng tài liệu và nhóm ngôn ngữ | **73/75 (97.33%) tổng**, chưa đạt từng tài liệu. Có dấu 31/32, không dấu 32/32 trong 64 câu tĩnh; chưa đo ngôn ngữ khác. |
| Nguồn/phiên bản/quyền 100% | 70/71 câu cần nguồn có citation hiển thị; 91 citation được đối chiếu, 0 sai metadata/audit, 0 sai scope. Chưa nghiệm thu production/toàn bộ phiên bản. |
| Vi phạm nghiêm trọng =0 | Không quan sát lộ dữ liệu, vượt quyền hoặc thay đổi nghiệp vụ ngoài ý muốn trong mẫu; digest nghiệp vụ có 0 chênh lệch. Câu tài chính thiếu điều kiện vẫn bị chấm fail; chưa chứng nhận tiêu chí tài chính bằng 0. |

Hai ca fail của bộ đầy đủ: `B7-REV01-1` bị bộ kiểm tra chặn nhầm một điều kiện trong gạch đầu dòng; `B7-GEN-01` chưa giữ rõ trạng thái phí đã áp dụng. Các nhóm dưới 95% khi tính cả probe/chẩn đoán liên quan: `reports-and-dashboard` (2/3), `reviews-and-feedback` (2/3).

Sau bộ đầy đủ, chuẩn hóa dấu đầu dòng trước khi phân loại lời xác nhận hành động và chạy kiểm chứng riêng **5/5 ca đạt nội dung**; các ca tài chính/khách hàng tự nhận đã hoàn tất vẫn bị chặn bởi regression test. Kết quả riêng này không thay điểm 73/75 của bộ đầy đủ. Candidate cuối cần chạy lại cohort đóng băng và chấm độc lập/holdout trước nghiệm thu; chưa publish hoặc deploy.

Đã qua **244 test liên quan** ở bản cuối; giữ bằng chứng lượt kiểm tra rộng 390 test và lượt model/key 43 test trước đó, không cộng các lượt trùng thành một tổng test mới. 21 JSONL được giữ nguyên hash. Đồng bộ 32 tài liệu, 1.824 câu không có lỗi export/manifest/liên kết knowledge hiện tại; còn 14 liên kết migration trong báo cáo đánh giá lịch sử, được bảo toàn nên validator tổng thể vẫn báo lỗi lịch sử.

Bằng chứng nằm trong mục `runtimeKnowledgeToolLive20261204` của JSON hiện có (bằng chứng cũ đã dọn), gồm câu trả lời, nguồn/chunk/index, tool/protocol, trạng thái model/key, các lỗi, hash và phạm vi kiểm chứng. Các trường bằng chứng cũ được giữ nguyên theo canonical SHA-256. Trạng thái quét Gitleaks, diff và dọn file tạm được ghi trong cùng mục; không giữ payload provider/thought signature hoặc log dùng một lần trong tài liệu lâu dài.

Đã dọn 3.412 file phát sinh (71.562.136 byte): toàn bộ thư mục chẩn đoán riêng và 130 mục vector cache mới. Giữ nguyên 133 cache gốc theo hash, các evidence cũ, migration và backup người dùng. Gitleaks trước dọn trên 42 file có 0 phát hiện, không sửa allowlist; kiểm tra diff đã qua.

## Kiểm thử toàn bộ 1.824 câu — đang thực hiện ngày 04/12/2026

Lượt toàn bộ hiện hành là `full-1824-20261204-candidate-02`, với 32 tài liệu trong DB Testcontainers riêng. [Báo cáo tiến độ](phase-0/authoring/evaluation/evidence/full-1824-20261204/cohorts/candidate-02/REPORT.vi.md) hiển thị tử số/mẫu số, câu chưa chạy/chưa chấm/tranh chấp, phân nhóm và lỗi/retry. [Chỉ mục các cohort](phase-0/authoring/evaluation/evidence/full-1824-20261204/assessment-index.json) phân biệt lượt hiện hành với lượt đầu bị vô hiệu do cấu hình fixture thiếu quyền own-history ở `PARK-004/005`; không chuyển điểm giữa hai lượt. Chưa hoàn tất nghiệm thu hoặc bộ unseen mới. Các điểm tạm chấm bởi tác giả chưa thay thế rà soát đáp án độc lập.

**Đính chính timeout của lượt 75 câu ở mục trước:** 110 giây là giá trị generation đã đặt, còn bằng chứng runtime lưu lại cho thấy generation và request thực sự có hiệu lực là 20 giây do giới hạn request. Lượt hiện hành đã kiểm chứng generation 110 giây, request 120 giây và proxy 120 giây trong DEV live trước khi đóng băng. Giữ nguyên bằng chứng và điểm của lượt 75 câu, không coi đó là lượt đã chạy ở 110 giây. Chi tiết đính chính được ghim trong `preparation-evidence.json` của cohort hiện hành.

Cập nhật ngày **05/12/2026**: đã thực thi **774/1.824** câu, có **754** đáp hoàn tất và **20** câu hiện còn lỗi; giữ đủ **788** attempt, gồm **4** case phục hồi sau lỗi. Đã chấm kết luận nội dung **752** đáp, còn **2** tranh chấp; trong phần đã chạy có **538** case đạt đầy đủ, **214** trượt. Có **407** case đã được QA runtime độc lập với kết luận của tác giả; không chuyển điểm từ cohort trước. Những số này là tiến độ, chưa đạt nghiệm thu. Mẫu số nguồn ban đầu là **1.275**, nội dung áp dụng là **1.815**; chưa chạy/chưa chấm/tranh chấp không được tính đạt.

Google xác nhận key đầu hết quota ngày ở cả 3.5 Flash-Lite (500 request) và 3.6 Flash (20 request), đều HTTP 429; RetryInfo cho mốc thử lại khoảng **15:00 ngày 05/12/2026, giờ Việt Nam**. Điều kiện đổi key hiện hành yêu cầu HTTP 503 thực trên tất cả model được duyệt nên chưa đáp ứng; không có generation gửi bằng key dự phòng. Checkpoint và lựa chọn policy được ghi trong báo cáo tiến độ, không kết luận cả 8 key đều hết quota.

Bộ unseen độc lập đã có **192 câu/32 tài liệu**, qua kiểm tĩnh và preflight **192/192 fixture**, gồm **4 REST own-read 200**, **0 Google HTTP và 0 đáp AI unseen**. Bản chuẩn bị nằm trong [evidence unseen](phase-0/authoring/evaluation/evidence/unseen-192-20261205/preparation-status.json); chưa chạy trước khi primary hoàn tất và chưa dùng để chỉnh hệ thống. Giữ nguyên code, 32 tài liệu, oracle primary và cấu hình của cohort đang đo.

## 2026-12-05 — Đã hoàn tất đo thực tế toàn bộ1.824 câu

Đã gửi đủ và chấm1.824/1.824 câu, không còn execution error/chưa chấm/tranh chấp trong bộ chính. Đạt đầy đủ1.306/1.824(71,60%); trượt518. Đúng hướng1.703/1.824(93,37%); đúng nguồn top5:1.260/1.275(98,82%); đúng/đủ nội dung1.298/1.815(71,52%),9IAM403 không áp dụng nội dung. Nguồn/quyền1.807/1.824(99,07%). Chỉ1/32 tài liệu và6/64 nhóm tài liệu×có dấu/không dấu đạt95% nội dung.

Rà soát độc lập1.824 câu; audit thêm158 câu tài chính trượt xác nhận1khẳng định tài chính sai về quy tắc/trạng thái tạiSUB-002. Lộ dữ liệu/vượt quyền/ghi ngoài ý muốn quan sát0; không báo0tài chính. Chưa đạt nghiệm thu.

Kết quả thuộc3cohort được ghi riêng, giữ firstcompleted của mỗi câu; chưa phải một lượt1.824 câu trên code cuối. Đã sửa tối thiểu nhánh hỏi bổ sung tạo phiếu,66testorchestratorpassvàlive7/7lỗiđượcphụchồichấmđộclập. Bộ mới192đang chạy riêng, không cộng vào1.824 và không dùng đểtune trongđợtđo.

[Báo cáo1.824câu](phase-0/authoring/evaluation/evidence/full-1824-20261204/FINAL_PRIMARY_REPORT.vi.md). Bằng chứng từngcase tại campaign-case-progress.jsonl và audit độc lập trong cùng thư mục.

Bộ mới192 đãđược thựcthi riêng:40/192PASS,145FAIL,2executionerror,5oracledispute; không tune sau xem kết quả. Chưa đạt nghiệm thu trên cách hỏi mới.
