# MinIO: lưu trữ file, ảnh và tài liệu AI

Cập nhật theo repository ngày **06/12/2026**. Hướng dẫn này hợp nhất ba kế hoạch/review MinIO cũ và chỉ gắn nhãn đã có cho hành vi được triển khai. Quy tắc chung: [kiến trúc](clean-architecture-guide.md), [coding standard](backend-coding-standard.md), [permission và scope](package-structure.md).

## 1. Phạm vi và thành phần thực tế

MinIO giữ nội dung nhị phân; PostgreSQL giữ quan hệ nghiệp vụ, object key, metadata và trạng thái duyệt. Database là căn cứ xác định người nào được đọc/sửa file. Biết object key hoặc UUID không tạo quyền truy cập.

| Thành phần | Trách nhiệm hiện tại |
| --- | --- |
| `FileStoragePort` | Lưu, xóa, kiểm tra tồn tại file qua application contract |
| `FileAccessPort` | Tạo URL public hoặc URL đọc có hạn |
| `MinioFileStorageAdapter` | Adapter SDK MinIO cho ảnh nghiệp vụ |
| `ImageFileProcessor` | Kiểm tra ảnh, xử lý hướng EXIF, resize và checksum |
| `StorageObjectKeyGenerator` | Sinh key phía server theo folder/ngày/resource/UUID |
| `StorageUrlResolver` | Giải URL từ key theo chính sách truy cập |
| `MinioKnowledgeDocumentStorageAdapter` | Lưu/đọc tài liệu AI trong bucket private; không đi qua bộ xử lý ảnh |

Nguồn triển khai: [storage application](../src/main/java/com/ban/vehicle_management/application/storage), [storage adapters](../src/main/java/com/ban/vehicle_management/infrastructure/storage), [storage enums](../src/main/java/com/ban/vehicle_management/shared/enumeration/storage), [compose MinIO](../docker-compose.minio.yml). Dependency `io.minio:minio` đang ghim **8.6.0** trong [pom](../pom.xml).

## 2. Public và private

| Dữ liệu | Bucket đang dùng | Đường đọc |
| --- | --- | --- |
| Avatar | `PUBLIC` | URL public theo base cấu hình; quyền thay/duyệt avatar vẫn kiểm tra ở API |
| Ảnh chat | `PRIVATE` | API attachment kiểm tra quyền và thành viên hội thoại trước khi cấp read URL |
| Ảnh sự kiện vào/ra | `PRIVATE` | Luồng đọc phiên/sự kiện phải đi qua quyền và scope bãi |
| Tài liệu knowledge gốc | `PRIVATE` | Backend ingestion/storage port đọc; quyền truy xuất knowledge kiểm tra riêng |

`StorageFolder` còn khai báo `SUPPORT_TICKET`, `LOST_CARD_REPORT`. Sự có mặt của enum không chứng minh tồn tại API upload riêng hay toàn bộ quy trình đã tích hợp. Khi mở rộng, phải xác định use case, ownership, metadata và cơ chế dọn file cụ thể.

Adapter ảnh tạo bucket nếu thiếu. Policy public-read được đặt khi adapter tạo mới bucket public; không được giả định adapter sẽ sửa policy sai của một bucket đã tồn tại. Bucket private không được mở anonymous read. Avatar đã ở bucket public có thể được đọc ngoài API; không lưu giấy tờ, bằng chứng bãi hoặc ảnh chat trong đó.

## 3. Cấu hình và môi trường

| Biến | Mặc định repository / ý nghĩa |
| --- | --- |
| `MINIO_ENDPOINT` | `http://localhost:9000`; địa chỉ backend gọi SDK |
| `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` | Credential cấp ngoài source; không ghi giá trị vào log/tài liệu |
| `MINIO_PUBLIC_BUCKET` | `vehicle-public` |
| `MINIO_PRIVATE_BUCKET` | `vehicle-private` |
| `MINIO_PUBLIC_URL_BASE` | Base URL truy cập public; cần đúng reverse proxy/bucket path |
| `MINIO_IMAGE_MAX_SIZE_BYTES` | `5242880`, giới hạn file ảnh 5 MiB |
| `MINIO_IMAGE_MAX_WIDTH_PIXELS` | `1280` |
| `MINIO_IMAGE_JPEG_QUALITY` | `0.85` |

Giá trị thật đọc từ `MinioStorageProperties` và [application.yaml](../src/main/resources/application.yaml). TTL URL private dùng `presignedUrlExpiry` và cấu hình access-time tương ứng; dùng `Duration`, không tự rải số giây trong controller.

Compose đang có tag mặc định `quay.io/minio/minio:latest` và `quay.io/minio/mc:latest`. Đây là tag trôi trong file, không phải xác nhận phiên bản server đang chạy. Trước production phải ghi image digest/version thực tế và kiểm chứng tương thích SDK. Backend trong container không dùng `localhost` để gọi container MinIO khác. URL SDK nội bộ và URL browser truy cập là hai cấu hình có mục đích khác nhau.

## 4. Object key và metadata

Định dạng ảnh hiện tại:

```text
{folder}/{yyyy}/{MM}/{dd}/{resourceId}/{pb|pv}-{randomUUID}-{fileRole}.{extension}
```

Ngày trong key lấy theo **UTC**, độc lập timezone hiển thị API. Ví dụ folder: `av` avatar, `ca` chat attachment, `pe` parking event, `st` support, `lcr` lost-card, `kd` knowledge. Key tối đa 255 ký tự. Không dùng tên file client, username, số giấy tờ, biển số hoặc đường dẫn client làm khóa chính của object.

Adapter suy ra bucket từ prefix `pb-`/`pv-` trong key. Vì vậy phải lưu nguyên key do server trả về, không tự sửa prefix hoặc chuyển key giữa bucket. URL có hạn là giá trị dẫn xuất, không lưu thay object key trong database. Tài liệu knowledge có adapter/key builder riêng; không ép đổi key knowledge cũ theo format ảnh.

Metadata gồm thông tin file đã xử lý, content type và checksum phù hợp. Checksum xác nhận byte đang lưu, không thay thế chữ ký hoặc quyền. Dữ liệu cần hiển thị tên file phải dùng trường filename đã chuẩn hóa; không chèn trực tiếp vào HTML.

## 5. Kiểm tra và xử lý ảnh

1. Từ chối multipart rỗng và vượt giới hạn byte.
2. Chỉ chấp nhận extension `jpg`, `jpeg`, `png`, `webp`; kiểm tra MIME tương ứng. `image/jpg` được chuẩn hóa thành `image/jpeg`.
3. JPEG/PNG phải đọc được như ảnh. JPEG được xử lý hướng EXIF, resize theo chiều rộng tối đa, ghi lại với quality cấu hình; PNG giữ alpha phù hợp.
4. WebP hiện kiểm tra cấu trúc nhận diện RIFF/WEBP; không tuyên bố có cùng bước decode/resize như JPEG/PNG. Khi bổ sung codec phải có kiểm thử dữ liệu hỏng và giới hạn bộ nhớ.
5. Sinh key trên server, lưu nội dung đã chuẩn bị và trả metadata. Không tin MIME hay đuôi file riêng lẻ.

Không đưa SVG/HTML/PDF vào API ảnh hiện tại. Ingestion tài liệu AI có policy loại file/kích thước riêng. Giới hạn byte nén không chứng minh đã có chống mọi ảnh giải nén cực lớn; khi thay processor cần đánh giá thêm giới hạn pixel và bộ nhớ.

## 6. Upload avatar và kiểm duyệt

Nguồn: [UserProfileAvatarUseCaseImpl](../src/main/java/com/ban/vehicle_management/application/people/userprofile/usecase/UserProfileAvatarUseCaseImpl.java).

Luồng gồm kiểm tra actor/target, lưu ảnh, ghi metadata/avatar state và thực hiện quy tắc duyệt hiện hữu. Avatar public không làm API thay avatar trở thành public. Quyền đọc hồ sơ, quyền sửa avatar và quyền duyệt avatar là các năng lực khác nhau. `AVATAR_APPROVAL_READ_ALL` và `AVATAR_APPROVAL_REVIEW_ALL` tiếp tục bị giới hạn theo organization/bãi; quyền hồ sơ đầy đủ còn có điều kiện platform.

Không ghi URL của avatar đang chờ duyệt thành avatar đã duyệt chỉ vì upload thành công. Khi thay/xóa, phải tính đến file cũ vẫn được record khác tham chiếu và trạng thái duyệt. Use case hiện có các nhánh xóa/compensation; phải giữ hành vi này khi refactor, không xóa file cũ trước khi biết kết quả ghi dữ liệu mới.

## 7. Upload ảnh chat và ảnh parking

Chat kiểm tra quyền gửi và active membership trước khi lưu message/attachment private. `GET /api/operations/chat/attachments/{attachmentId}/read-url` kiểm tra lại quyền đọc; không nhận arbitrary object key để presign. Thành viên bị loại không được dùng endpoint để xin URL mới. URL đã cấp có thể dùng tới hết TTL: khi cần thu hồi tức thì phải thiết kế thêm proxy/revocation, không hứa khả năng đó từ presigned URL thông thường.

Check-in/out lưu ảnh private cùng parking event. Phiên, bãi, làn, actor và timestamp lấy theo use case; không tin client để đổi scope ảnh. Các use case parking hiện có nhánh cleanup file khi thao tác thất bại.

Chat publish realtime sau commit, nhưng điều đó **không tạo giao dịch phân tán giữa PostgreSQL và MinIO**. Qua rà soát, luồng attachment chat chưa có bảo đảm tổng quát dọn mọi object khi transaction DB thất bại. Khi phát triển tiếp phải xử lý orphan bằng compensation hoặc quy trình đối chiếu có kiểm soát; không ghi nhận outbox/GC toàn hệ thống là đã triển khai.

## 8. Tài liệu AI và tính toàn vẹn

Knowledge document được lưu private qua `KnowledgeDocumentStoragePort`. File gốc, phiên bản, checksum, trạng thái xử lý và index là những khái niệm riêng. Lưu object thành công chưa có nghĩa tài liệu đã READY hoặc được phép retrieval. Ingestion/review/index activation thực hiện trong module AI.

Không thay binary knowledge, xóa bucket hoặc re-ingest chỉ để hợp nhất Markdown hướng dẫn. Kho [AI hiện tại](ai-knowledge/README.md) và bằng chứng đã chốt được bảo toàn. File lịch sử nén của tài liệu phát triển không tự được nạp vào knowledge corpus.

## 9. Vận hành, khôi phục và lỗi

Kiểm tra endpoint reachable, credential, bucket policy, volume, URL browser và sai lệch thời gian trước khi kết luận MinIO hỏng. Phân biệt lỗi quyền nghiệp vụ với lỗi credential SDK, lỗi upload và URL hết hạn. Retry chỉ được thực hiện khi biết thao tác có thể lặp; key mới sinh ngẫu nhiên có thể tạo object trùng nội dung.

Backup phải gồm **object data + metadata DB** theo cùng mốc phục hồi. Restore chỉ DB có thể tạo key trỏ file mất; restore chỉ bucket có thể tạo orphan. Khi đối chiếu, lập danh sách read-only trước; chỉ xóa object đã xác nhận không còn tham chiếu, có thời gian an toàn và phạm vi bucket rõ ràng. Không dùng xóa recursive bucket như một bước sửa lỗi thông thường.

Theo dõi lỗi store/read/delete, latency, dung lượng, orphan và presign; không log credential hay URL private đầy đủ. Thiếu MinIO không được tự chuyển ảnh nhạy cảm sang public hoặc ghi đường dẫn local không có hợp đồng.

## 10. Quy tắc khi mở rộng và kiểm chứng

- File mới phải có resource owner, action permission, scope đọc/ghi, retention, metadata và failure path.
- URL download phải được cấp sau authorization; không dùng key đoán được làm cơ chế bảo mật.
- Kiểm tra file rỗng/quá lớn, MIME/extension lệch, ảnh hỏng, EXIF, public/private, filename Unicode, key length và URL expiry.
- Kiểm tra actor khác organization, người không phải member chat, actor hết phân công và transaction DB thất bại sau upload.
- Không tuyên bố có antivirus, resumable upload, client upload trực tiếp, object versioning, lifecycle GC hoặc distributed transaction nếu chưa triển khai và kiểm chứng.

Tham khảo API SDK từ [repository chính thức MinIO Java](https://github.com/minio/minio-java). Hành vi dự án phải đối chiếu phiên bản 8.6.0 đang dùng thay vì sao chép ví dụ của phiên bản khác.
