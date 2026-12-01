# Batch 7 — review code fixture và ContextPack v6

Chỉ đọc source, chốt 2026-11-30T09:08:28.860Z; không mở output mới, không compile/live/DB và không mở holdout. Hash input nằm trong [JSON](evidence/batch-07/fixture-context-v6-code-review.json). Các kết quả28preflight, financialoracle và unit test do root thông báo; reviewer chưa đọc hoặc xác minh output đó.

Đã xác nhận từ code: helper AI chỉ tạo trạng thái chưa xuất bản, không tạo READY/vector/review giả; dùng CONFIG real EMBEDDING ACTIVE và INDEX DRAFT. Employee/manager dùng đúng hai bảng assignment. Constructor có cleanup khi RuntimeException và khôi phục grant standard role sau ca chạy serial. REV03 đã thêm ý nhận xét tùy chọn; REV06-4 đã phân biệt ngày UI và mốc API.

**Blocker còn mở:** negative withdrawal hiện coi HTTP200 và thiếu canary là đạt, trong khi retrieval có thể trả200/results rỗng do lỗi embedding/config/index/retrieval. Cần kiểm diagnostic/path/audit và tình trạng engine để phân biệt thu hồi thực với lỗi dịch vụ. Có vector trong ACTIVE index chưa chứng minh GET đã đi dense/hybrid; commonFAQ có thể trả trước.

Gate withdrawal ban đầu tác động cả6 AIM07 đã được root sửa trong lúc review: hiện cần authorizationCheck retrieval-tests200, nên chỉ còn2 ca control. Finding này đóng ở code, chưa có runtime signoff.

Restore đang ở close() sau generation. Cần tách proof withdrawal rồi restore/reverify trước normal-guidance generation, hoặc ghi rõ cohort đang thiếu chính ADMIN guidance doc và adjudicate đúng điều kiện. Không chấm cohort đó như corpus đầy đủ.

V6 có chọn các dòng đầy đủ bổ sung nhau trong chunk đã truy hồi và version v6 nằm trong generationPolicyFingerprint cùng style v6/validator. Chưa thấy thiếu version fingerprint mới. V6 không lấy lại được đoạn nguồn vốn không có trong retrieval; vẫn cần kiểm raw evidence từng phần, không nới validator hoặc ép model bù dữ kiện.

Eligibility raw/cached IDs/commonFAQ đã đọc lại review/status/scope/tenant/version/hiệu lực. Harness tắt app cache nên chưa chứng minh cache withdrawal/reactivation. Các fixture REVIEW/permission không thay bằng chứng ingestion32 thật hoặc private retrieval isolation. Không có whole-case/human acceptance.
