# PostgreSQL 17, pgvector, PostGIS và Flyway

Cập nhật **06/12/2026** theo Dockerfile, migrations, repository queries và cấu hình. Hợp nhất runbook vector/spatial, consolidation và dữ liệu hành chính. Quy tắc SQL tại [coding standard](backend-coding-standard.md); rollout chức năng và cache tại [vận hành](project-business-and-operations-guide.md).

## 1. Image và phiên bản được chốt trong source

| Thành phần | Giá trị hiện tại |
| --- | --- |
| PostgreSQL ứng dụng | Major **17** |
| Base image | `postgis/postgis:17-3.7` ghim digest trong Dockerfile |
| Base digest | `sha256:1f0d64ef12bfb344d3569ab6419aca183258b146951daec83f0585d01e6c9cc9` |
| pgvector | Build từ commit `8ee86c96f0fd72390f890aa8a336fda6d3ab4c6c`; không suy ra release tag khác |
| Local image | `vehicle-management/postgres-pgvector-postgis:17` theo compose default |
| Keycloak DB | PostgreSQL 16 trong compose identity riêng, không trộn với DB ứng dụng |

Nguồn: [Dockerfile](../docker/postgres/Dockerfile), [compose](../docker-compose.postgres-pgvector.yml), [Flyway migrations](../src/main/resources/db/migration). pgvector build với PostgreSQL trong cùng image PostGIS để tránh mismatch ABI. Runtime cuối image dùng user postgres và healthcheck/init của repository. Image đã build cục bộ có thể khác nếu override biến; cần lưu digest thực chạy khi triển khai.

Không copy `.so` pgvector từ image PostgreSQL khác chỉ vì cùng tên extension. Không nâng major DB hoặc thay PostGIS/vector chỉ bằng sửa tài liệu.

## 2. Extensions và schema

Migration đầu tạo `btree_gist`, `citext`, `postgis`, `unaccent`, `vector` trong schema public và các schema:

```text
access_control, ai, audit, billing, catalog, hardware,
iam, notification, operations, parking, people, reference
```

PostGIS phục vụ vị trí/khoảng cách; vector phục vụ embeddings; unaccent hỗ trợ lexical search; btree_gist phục vụ các ràng buộc/index theo schema; citext phục vụ text không phân biệt hoa thường. Không coi extensions là một thay thế cho authorization hoặc chất lượng dữ liệu.

PostgreSQL quản lý quan hệ, constraint, enum/check, trigger/function, partial indexes và locking. Java phải validate để trả lỗi nghiệp vụ dễ hiểu, đồng thời giữ constraint DB cho cạnh tranh dữ liệu. Native SQL được phép nhưng phải nằm trong repository đúng quy tắc.

## 3. Flyway hiện tại và ranh giới fresh install

Hiện có **39 migrations**: baseline 28 file từ `V20261203160100__extensions_and_schemas.sql` tới `V20261203162800__runtime_functions_triggers_and_integrity_checks.sql`, migration xác nhận AI `V20261206110000__widen_ai_tool_confirmation_status.sql`, rồi 10 migration ca từ `V20261207100000__allow_flexible_shift_template_duration.sql` tới `V20261207100900__weekly_roster_hour_limit.sql`. Baseline gộp trạng thái cuối của 169 migrations cũ qua ngày 28/11/2026 và chỉ dành cho **fresh local installation**. Migration xác nhận AI mở status từ 20 lên 32 ký tự để lưu `AWAITING_CONFIRMATION`, giữ nguyên dữ liệu, CHECK và xác nhận riêng trước khi ghi nghiệp vụ. Mười migration ca giữ nguyên SQL từ main, chỉ được sắp lại version sau bản đã áp dụng gần nhất để không chạy ALTER/DROP trước khi schema tồn tại hoặc bị bỏ qua khi nâng cấp DB đã có 29 migration. Không sửa checksum/nội dung của 29 migration đã chạy và không bật out-of-order để né lỗi thứ tự.

Các tên migration 2026-09/10/11 trong báo cáo cũ là provenance, không phải file cần chạy thêm sau bộ gộp. Không lấy timestamp tên file làm ngày toàn hệ thống đã được nghiệm thu live.

| Tình huống | Quy tắc |
| --- | --- |
| DB test/dev mới, trống | Dùng đủ 39 migrations hiện tại, kiểm tra extensions, schema và reference counts |
| DB đã có baseline 28 + migration xác nhận AI | Chạy tiếp đúng 10 migration ca mới, giữ nguyên history/checksum của 29 migration trước |
| DB đã chạy các migration ca với version cũ trước khi sắp lại | Đối chiếu history và lập phương án nâng cấp riêng; không tự đổi version đã ghi, xóa history hoặc repair hàng loạt |
| DB có Flyway history cũ | Không apply bộ gộp chồng lên; cần kế hoạch nâng cấp riêng và backup/restore đã thử |
| Migration đã chạy trên môi trường dùng chung | Không sửa nội dung/checksum; chỉ thêm forward migration khi thay đổi DB đã được chứng minh cần thiết và hợp lý |
| Checksum mismatch | Tìm nguyên nhân và đối chiếu artifact; không `repair` để che drift |
| Restore/rollback | Giữ schema tương thích hoặc forward-fix; có restore drill trước thao tác rủi ro |

Không hướng dẫn `flyway clean`, drop schema, xóa history hoặc baseline hàng loạt cho DB đang dùng. Migration user cần quyền phù hợp để tạo extension/schema và đặt default timezone; application runtime user nên được giới hạn theo deployment policy.

## 4. Quy tắc thiết kế dữ liệu

UUID cho identity nghiệp vụ, số tiền decimal/`BigDecimal`, absolute timestamp `timestamptz`↔`Instant`; mã địa giới giữ chuỗi để bảo toàn số 0 đầu. Chọn nullability, foreign key, unique/check và index dựa invariant. Tránh cascade delete làm mất payment, audit hoặc evidence.

List queries có filter/sort/pagination phù hợp; tránh N+1 và load entity graph lớn để map vài cột. Native projection có kiểu, không `Object[]` hoặc raw Map. Lock nằm ở repository/use case transaction; guard ngoài transaction không đủ chống hai request cùng ghi.

Audit actors/time là dữ liệu server; không nhận `createdBy`, owner hoặc tenant tùy ý từ client. Multi-tenant filtering phải có ở list/detail/write và retrieval corpus. DB index không tự tạo scope tài nguyên.

## 5. Timezone và API

`APP_TIME_ZONE` mặc định `Asia/Ho_Chi_Minh`; domain/application/API absolute time dùng `Instant`, Hibernate bind UTC, Jackson render ISO-8601 theo zone ứng dụng. Ví dụ instant `2026-09-26T08:30:00Z` hiển thị `2026-09-26T15:30:00+07:00`.

PostgreSQL `timestamptz` lưu một thời điểm tuyệt đối, không giữ nguyên tên zone hay offset gốc; xem [PostgreSQL 17 date/time](https://www.postgresql.org/docs/17/datatype-datetime.html). Đổi timezone không được cộng thêm bảy giờ vào dữ liệu. Date thuần lịch là `LocalDate`; wall-clock recurring schedule dùng kiểu phù hợp và zone rõ, không ép thành instant giả.

Migration đầu đặt database/session default `Asia/Ho_Chi_Minh`. Client DBeaver/pgAdmin có session riêng; kiểm tra `SHOW TIME ZONE`. Alias `Asia/Saigon` có thể tương đương; xác nhận bằng epoch/offset, không sửa dữ liệu vì khác tên alias.

## 6. pgvector: dữ liệu và index hiện tại

`ai.knowledge_embeddings.embedding` là **vector(768)**; HNSW cosine index `idx_knowledge_embeddings_hnsw_cosine` dùng `vector_cosine_ops`. Không còn lấy runbook lịch sử `REAL[]` fallback làm hướng dẫn schema đang chạy. Index hỗ trợ cosine distance `<=>`; xem [pgvector chính thức](https://github.com/pgvector/pgvector).

Embedding phải khớp provider/model/dimension và index metadata. Đổi model embedding không được chỉ thay config rồi dùng vector mới truy vấn index cũ dù cùng 768 chiều. Xây index/version tương thích, kiểm tra readiness và chuyển active theo luồng hiện có. Không ghi vector rỗng hoặc cắt/pad chiều để vượt constraint.

Vector score và fused score là điểm xếp hạng, không phải accuracy. Tuning HNSW/query cần đo recall/latency trên dữ liệu đại diện cùng scope filter; không tăng topK rồi bỏ metadata/quyền để tăng tỷ lệ tìm thấy.

## 7. Retrieval hybrid và corpus hợp lệ

Nguồn: [KnowledgeChunkRepository](../src/main/java/com/ban/vehicle_management/infrastructure/persistence/database/repository/ai/KnowledgeChunkRepository.java), [KnowledgeRetrievalService](../src/main/java/com/ban/vehicle_management/application/ai/service/KnowledgeRetrievalService.java).

Pipeline có FAQ path và nhánh retrieval. Hybrid kết hợp vector + lexical unaccent bằng weighted RRF, mặc định final topK 5, vector/lexical candidates 20/20, tối đa 3 chunks/tài liệu, rank constant 60, weights 0.6/0.4. Trước khi xếp hạng phải giới hạn corpus theo trạng thái READY/review, phiên bản nguồn hợp lệ/effective, index tương thích, tenant và quyền actor.

Không mô tả `lexical-fallback-enabled` là bảo đảm embedding lỗi sẽ tự chạy lexical. Luồng runtime cần embedding/index hợp lệ cho nhánh tương ứng; phải đọc branch thực tế. Timeout/quota/không đủ chứng cứ phải có phản hồi phù hợp, không bịa nguồn hoặc trả dữ liệu ngoài corpus.

Khi benchmark, giữ nguyên corpus/32 tài liệu, code/config/index/question set trong một lượt; theo dõi đúng nguồn top5 và từng document/language. Evidence đã chốt không bị sửa để phù hợp metadata/source mới.

## 8. PostGIS: tọa độ, khoảng cách và index

`parking.parking_lots.location` là `geography(Point,4326)`. Tạo điểm theo **longitude, latitude**, SRID 4326 rồi cast geography. `ST_DWithin` trên geography nhận khoảng cách **mét**, theo [PostGIS chính thức](https://postgis.net/docs/ST_DWithin.html). Không dùng độ lat/lng như mét hoặc đảo trục.

Repository có `idx_parking_lots_active_location_gist` và `idx_parking_lots_public_location_gist`, là partial GiST indexes với predicate status/location cụ thể. Cần giữ query predicate tương thích, kiểm tra scope/status và dùng `EXPLAIN (ANALYZE, BUFFERS)` trên DB test đại diện khi thay query.

Planner có thể chọn sequential scan với bảng nhỏ hoặc selectivity thấp; không viết test bắt buộc index scan cho mọi dataset. Kiểm tra correctness trước, sau đó query plan với statistics/data volume phù hợp. Không tắt seqscan ở production để ép một test pass.

Giới hạn tọa độ/radius/limit phải validate phía backend. Kết quả khoảng cách thẳng không phải khoảng cách đường đi/thời gian lái xe. Query nearby cho phép ACTIVE/SETUP/MAINTENANCE có location; giữ nhãn trạng thái, không suy ra mọi bãi trên map đều nhận xe/đặt chỗ được và không cấp quyền đọc dữ liệu nội bộ.

## 9. Địa giới hành chính và nguồn dữ liệu

Runtime reference/Flyway là nguồn ứng dụng; frontend gọi API theo cấp thay vì JSON tĩnh cũ. Có hai bộ phiên bản, không tự trộn mã cùng tên:

| Bộ dữ liệu seed | Nguồn | Count được chốt |
| --- | --- | --- |
| Hiện hành hai cấp | `v5.2.0` | 34 tỉnh/thành, 3.321 phường/xã |
| Legacy ba cấp | `v2.4.1` | 63 tỉnh/thành, 696 quận/huyện, 10.035 phường/xã/thị trấn |

Counts trên là seed tại tag được dùng, không phải khẳng định hiện nay địa giới hành chính pháp lý chưa thay đổi. Legacy expectation 10.040 trong yêu cầu cũ không khớp dữ liệu tag; không tự tạo thêm 5 bản ghi. `legacy_ward_mappings` hỗ trợ nhiều candidate; tên giống nhau không chứng minh ánh xạ một-một.

SHA-256 file JSON nguồn tại hai tag lần lượt:

```text
v5.2.0 965c9a2ad85481e18ed2464fd87666eda311856b86a72a87f1130c27376b8d2f
v2.4.1 9b0498612a737019374293273a31510757016e5a9c487e1782bab4443bf45309
```

Nguồn [vietnamese-provinces-database](https://github.com/thanglequoc/vietnamese-provinces-database); license MIT. Giữ copyright/permission notice trong bản phân phối có dữ liệu; [notice tại tag v5.2.0](https://github.com/thanglequoc/vietnamese-provinces-database/blob/v5.2.0/LICENSE). Không xóa attribution chỉ vì dọn tài liệu. Notice đầy đủ được lưu riêng trong [THIRD-PARTY-NOTICES.txt](THIRD-PARTY-NOTICES.txt).

## 10. Kiểm tra read-only trước rollout

Trên kết nối DB đúng môi trường có thể kiểm tra:

```sql
SELECT version();
SHOW TIME ZONE;
SELECT extname, extversion FROM pg_extension ORDER BY extname;
SELECT PostGIS_Full_Version();
SELECT installed_rank, version, description, success
FROM flyway_schema_history ORDER BY installed_rank;
SELECT schemaname, indexname, indexdef FROM pg_indexes
WHERE indexname IN ('idx_knowledge_embeddings_hnsw_cosine',
                    'idx_parking_lots_active_location_gist',
                    'idx_parking_lots_public_location_gist');
```

History table có thể đặt schema theo datasource/Flyway config; xác định trước khi chạy query. Readiness/data gate có tại [parking-location-data-check.sql](../scripts/operations/parking-location-data-check.sql); đọc script và cách chạy theo môi trường trước, không đoán tên Docker container/DB.

## 11. Backup, restore, migration và rollback

Mặc định giữ nguyên schema và dữ liệu hiện tại. Trước khi tạo migration, phải đáp ứng [Backend Coding Standard — Database changes require a demonstrated need](backend-coding-standard.md#111-database-changes-require-a-demonstrated-need): có vấn đề nghiệp vụ/kỹ thuật cụ thể, đã xem phương án dùng DB sẵn có, xác định phạm vi và tác động dữ liệu. Việc chỉnh UI, DTO, mapping, refactor hoặc test lỗi không tự tạo ra nhu cầu sửa DB. Ghi lý do và kiểm chứng trong mô tả thay đổi hiện có, không sinh thêm tài liệu dùng một lần.

Chỉ sau khi xác định thay đổi DB là cần thiết mới chọn migration nhỏ nhất phù hợp. Nếu bỏ unique/check/foreign key/index/cột, phải nêu invariant thay đổi, bảo vệ thay thế khi cần và nguy cơ mất dữ liệu; không bỏ ràng buộc chỉ vì code mới chưa đáp ứng. Migration phải đứng sau các dependency và tương thích history của môi trường đích, được kiểm tra trên DB mới lẫn luồng nâng cấp được hỗ trợ. Các bước rollout dưới đây không phải yêu cầu tạo migration cho mọi task.

Trước nâng cấp: backup DB/schema/history, chốt image/config và mốc dữ liệu; restore sang DB cô lập rồi validate extensions, constraints, reference counts, vector dimension/index readiness và query correctness. Sao lưu tương ứng MinIO/Keycloak nếu luồng phụ thuộc.

Chạy migration trên staging với artifact sắp deploy; xem lock/duration/backfill, kiểm tra old/new application compatibility. Chỉ đưa traffic khi data gate, smoke business và monitoring đạt. Với thay đổi additive, ưu tiên feature flag/forward-fix; không drop vector/PostGIS/reference data hoặc đảo backfill trong xử lý sự cố.

Tắt UI map không rollback dữ liệu. Đổi generator model AI không thay thế migration/index model. Không gọi lại bộ live 1.824/192 để hợp thức hóa một tài liệu phát triển vừa đổi; các kết quả đó giữ ý nghĩa của snapshot gốc.
