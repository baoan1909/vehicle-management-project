# YOLO và OCR biển số: hợp đồng, nghiệp vụ và vận hành

Cập nhật **06/12/2026** theo backend, frontend và Docker Compose. Kế hoạch nhận diện cũ được thay bằng hướng dẫn hiện trạng này. Đọc cùng [MinIO](minio-guide.md), [nghiệp vụ vào/ra](project-business-and-operations-guide.md#parking) và [permission](package-structure.md#authorization).

## 1. Kiến trúc đang dùng

```text
Frontend chọn/chụp ảnh
  → API backend /api/parking/ocr/license-plate
  → LicensePlateOcrUseCaseImpl + ParkingSessionAccessGuard
  → LicensePlateOcrPortOut
  → OcrLicensePlateAdapter
  → OCR service /v1/license-plate/recognize
  → chuẩn hóa biển số bằng LicensePlatePolicy
  → UI hiển thị kết quả và cho xác nhận/sửa
```

Compose khai báo image `ghcr.io/baoan1909/license-plate-recognition-yolov7-and-cnn-model:v5-candidate`. Cấu hình detector **YOLOv7** và recognizer **CRNN**, decoder `plate_beam`. Không mô tả thành YOLOv8/Ultralytics/PaddleOCR chỉ từ tên gọi “YOLO OCR”. Code huấn luyện/service inference không nằm trong backend này; việc kiểm toán backend không chứng minh chất lượng weights hay license của toàn bộ image.

Nguồn: [compose OCR](../docker-compose.ocr.yml), [backend adapter](../src/main/java/com/ban/vehicle_management/infrastructure/ocr), [use case OCR](../src/main/java/com/ban/vehicle_management/application/parking/ocr), [plate policy](../src/main/java/com/ban/vehicle_management/domain/common/licenseplate), [controller](../src/main/java/com/ban/vehicle_management/entrypoint/controller/parking/ParkingOcrController.java).

## 2. Quyền và ranh giới nghiệp vụ

Backend API là multipart, trả `ApiResponse<LicensePlateOcrResponse>`. Controller chuyển yêu cầu vào input port; `ParkingSessionAccessGuard.ensureCanUseOcr()` quyết định quyền sử dụng. Không mở service OCR trực tiếp ra browser để bỏ qua backend permission. Internal token chỉ xác thực kết nối backend→OCR, không thay thế quyền người dùng.

Nhận diện là thao tác **hỗ trợ nhập biển số**, không tự tạo phiên, thu tiền, xác nhận đã thanh toán, cấp thẻ hoặc mở cổng. Quyền OCR không mặc nhiên bao gồm check-in/check-out. Các API nghiệp vụ phải kiểm tra lại scope bãi, làn, ca, thẻ, vé, chỗ và biển số tại thời điểm ghi.

Kết quả OCR phải hiển thị cạnh ảnh gốc phù hợp. Người vận hành có thể sửa nhưng backend tiếp tục dùng policy biển số và policy nghiệp vụ. Không gửi quyết định “khớp” từ frontend để vượt kiểm tra. Trường hợp sai/không nhận ra phải cho nhập tay theo luồng đang có, không tự lấy biển số khác hoặc bỏ chứng cứ ảnh.

## 3. Hợp đồng HTTP của service

| Mục | Hiện trạng |
| --- | --- |
| Method/path | `POST /v1/license-plate/recognize` |
| Body | Multipart ảnh; adapter chuyển từ file backend nhận |
| Authentication | Header `X-Internal-Token` từ cấu hình |
| Connect/read timeout mặc định | 1.500 ms / 10 giây |
| Service không bật | Lỗi nghiệp vụ `ConflictException` |
| Response rỗng/không hỗ trợ | Từ chối kết quả; không tạo dữ liệu giả |
| Service lỗi hoặc không reachable | Thông báo không nhận diện được, cho nhập tay theo use case |

Adapter phân loại phản hồi lỗi HTTP và đọc detail phù hợp. Không trả stack trace/token/nội dung hạ tầng ra client. Không serialize lại một DTO khác để đoán response contract khi service đổi phiên bản; cần contract test trước rollout.

## 4. Dữ liệu trả về và cách sử dụng

Response có request ID, biển số raw/normalized/display, format và `validFormat`, correction count, bounding box, overall confidence, detector confidence, OCR confidence, `needsReview`, processing time, model version/stage, review reasons, detections, candidates và raw response theo model ứng dụng.

| Trường | Ý nghĩa sử dụng |
| --- | --- |
| `licensePlate` | Kết quả service gốc; không coi là đã hợp lệ nghiệp vụ |
| `normalizedLicensePlate` | Giá trị qua `LicensePlatePolicy` của dự án |
| `displayLicensePlate` / format | Cách hiển thị và phân loại, không là khóa ownership |
| `validFormat` | Kết quả kiểm tra định dạng; không chứng minh đúng xe |
| `confidence` | Điểm model của một lần suy luận, không phải tỷ lệ chính xác đo trên tập dữ liệu |
| `needsReview` | Cần người kiểm tra; phải được giữ qua mapper và UI |
| `reviewReasons` | Căn cứ yêu cầu kiểm tra; giữ lý do service và bổ sung lý do backend |
| `modelVersion`, `modelStage` | Truy vết phiên bản; stage candidate không phải production approval |
| candidates/detections | Các khả năng/đối tượng; không tự chọn tùy tiện để hoàn tất phiên |

Adapter đặt review nếu service yêu cầu hoặc confidence thấp hơn threshold backend. Use case tiếp tục chuẩn hóa bằng `LicensePlatePolicy`; nếu policy yêu cầu review, thêm `VM_PLATE_FORMAT_REVIEW`. Giá trị không phân giải được trở thành format UNKNOWN, không giả thành biển số hợp lệ.

## 5. Cấu hình hiện tại

| Nhóm | Giá trị mặc định trong repository |
| --- | --- |
| Backend | `OCR_ENABLED=true`, `OCR_BASE_URL=http://localhost:8010` |
| Backend review threshold | `OCR_CONFIDENCE_THRESHOLD=0.70` |
| Secret | `OCR_INTERNAL_TOKEN`, cung cấp ngoài source và không in ra UI/log |
| Service listen | `0.0.0.0:8010`, port host cấu hình qua compose |
| Model version/stage | `detector-yolov7-v2-crnn-v5-grouped-hybrid` / `candidate` |
| Weights | `/models/detector/best.pt`, `/models/recognizer/best.pt` |
| Decoder | `plate_beam`, beam width 8 |
| Detector | image size 640; conf 0.25; IoU 0.45 |
| Service review | 0.70 |
| Auto accept stage gate | `OCR_REQUIRE_PRODUCTION_STAGE_FOR_AUTO_ACCEPT=true` |
| Resource | `OCR_FORCE_CPU=true`; maximum upload 5.242.880 byte |
| Tiền xử lý | CLAHE bật, sharpen tắt theo compose hiện tại |

Đây là mặc định source, không xác nhận môi trường đang chạy dùng đúng giá trị. Backend threshold và detector threshold có mục đích khác nhau. Không giảm threshold để làm đẹp tỷ lệ pass; phải đánh giá false accept/false reject và quy trình review.

## 6. Check-in và check-out

Check-in preview giúp người vận hành biết thiếu dữ liệu/chỗ/thẻ/vé; kết quả preview không giữ quyền vĩnh viễn. Khi commit check-in, kiểm tra lại trạng thái và cạnh tranh tài nguyên. Ghi nhận ảnh private, biển số đã chuẩn hóa và actor theo use case.

Check-out phải tìm đúng phiên đang mở bằng thẻ/QR theo hợp đồng, kiểm tra ảnh/biển số và nghĩa vụ thanh toán. Không sử dụng OCR làm bằng chứng rằng hóa đơn đã trả. Trường hợp lệch biển số phải đi qua nhánh xử lý được cấp quyền; không tự sửa biển số phiên để cho xe ra.

Ảnh nhận diện tạm để gợi ý nhập và ảnh đã gắn parking event có vòng đời khác nhau. Không tự upload mọi ảnh OCR lên public bucket hoặc tạo evidence mới trong kho đã đóng băng. Đường đọc ảnh parking phải qua scope hiện hành.

## 7. Vận hành và xử lý sự cố

1. Kiểm tra service/port, model files và quyền đọc volume, token được cấu hình, giới hạn tài nguyên và timeout.
2. Phân biệt ảnh rỗng/quá lớn, định dạng không hỗ trợ, không có plate, nhiều plate, model chưa sẵn sàng và service unreachable.
3. UI thông báo cụ thể, giữ dữ liệu người dùng đang nhập, cho thử lại có kiểm soát hoặc nhập tay; không gửi lặp vô hạn.
4. Log correlation/request ID, model version/stage, latency và mã lỗi; hạn chế ảnh/biển số/raw response có dữ liệu cá nhân trong log.
5. Khi rollout image mới, ghim digest, ghi phiên bản weights và config, dùng bộ ảnh độc lập rồi canary. Rollback đồng bộ image, weights và config tương thích contract.

Không gọi live OCR, thay weights, publish image hoặc chuyển candidate→production chỉ bằng việc cập nhật tài liệu này.

## 8. Đánh giá chất lượng và điều kiện phát triển tiếp

Tập đánh giá cần tách train/validation/holdout, tránh cùng xe/cảnh chụp lọt sang nhiều tập. Chấm riêng detector recall, exact plate match sau chuẩn hóa, character error rate, tỷ lệ cần review, false accept, không nhận ra và p95 latency. Báo riêng ngày/đêm, góc nghiêng, mờ, một/hai dòng, loại biển và nhiều xe. Không dùng điểm confidence trung bình thay accuracy.

Test hợp đồng gồm thiếu token, timeout, response rỗng/sai schema, review từ service, confidence dưới ngưỡng, candidate UNKNOWN, bbox và model metadata. Test nghiệp vụ gồm actor thiếu quyền, ca/bãi không hợp lệ, biển số lệch, nhập tay, phiên đã đóng và hai request cùng thẻ/chỗ.

## 9. Nguồn và giấy phép

Tham khảo [YOLOv7 chính thức](https://github.com/WongKinYiu/yolov7) và [license upstream GPL-3.0](https://github.com/WongKinYiu/yolov7/blob/main/LICENSE.md). Đây là license upstream của mã YOLOv7; image tùy chỉnh, CRNN, weights, dữ liệu huấn luyện và từng dependency cần hồ sơ nguồn/license riêng trước khi phân phối. Không gán license của Ultralytics cho stack này và không suy ra toàn bộ dự án đã được rà soát license chỉ từ HTTP integration.
