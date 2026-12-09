# Kết nối ESP8266 + RC522 với trang vận hành bãi xe

Bước này đọc **UUID trong database đã được ghi dưới dạng ASCII vào các block 4, 5 và 6 của thẻ MIFARE Classic**. Đây là dữ liệu lưu trong thẻ, không phải UID gốc do nhà sản xuất cấp. ESP gửi UUID cùng chế độ IN/OUT từ nút bấm lên backend. Backend kiểm tra đầu đọc đã đăng ký, làn được cấu hình và trạng thái thẻ, rồi gửi sự kiện đến trang vận hành. Khi đủ điều kiện, trang sẽ chọn thẻ và bắt đầu quy trình chụp ảnh hiện có.

## Sơ đồ nối dây

| RC522 | NodeMCU ESP8266 |
| --- | --- |
| SDA/SS | D2 |
| SCK | D5 |
| MOSI | D7 |
| MISO | D6 |
| RST | D1 |
| 3.3V | 3V3 |
| GND | GND |

Nối nút bấm giữa D0 và GND, giữ điện trở kéo lên 1 kΩ từ D0 đến 3V3 như mạch đã lắp. Nối dây tín hiệu của SG90 vào D3; cấp nguồn 5V riêng cho servo từ Arduino qua USB và nối chung GND của Arduino với GND của ESP. Sketch đưa servo về vị trí 0° và chưa mở barrier khi quẹt thẻ.

## Cấu hình và thử nghiệm

1. Đặt biến môi trường `RFID_SCAN_API_KEY` của backend thành một chuỗi bí mật ngẫu nhiên đủ dài, rồi khởi động lại backend. Nếu biến này để trống, API nhận lượt quẹt sẽ bị vô hiệu hóa. Điền cùng giá trị vào `DEVICE_KEY` trong bản sketch trên máy bạn; không đưa sketch chứa mật khẩu hoặc khóa bí mật lên Git.
2. Trong mục **Quản lý thiết bị**, tạo một `CARD_READER` đang hoạt động cho bãi xe. Sao chép `deviceCode` được tạo vào `DEVICE_CODE` trong sketch. Đặt trường JSON `config` như sau:

   ```json
   {
     "checkInLaneId": "UUID_CUA_LAN_VAO_DANG_HOAT_DONG",
     "checkOutLaneId": "UUID_CUA_LAN_RA_DANG_HOAT_DONG"
   }
   ```

   Hai làn phải thuộc cùng bãi xe với thiết bị và có hướng IN/OUT tương ứng. Hãy chọn cặp làn của cổng đang mô phỏng.
3. Tạo **bản sao cục bộ** của [sketch Arduino](esp8266_rc522_parking/esp8266_rc522_parking.ino), rồi thay các giá trị mẫu của Wi-Fi, `SCAN_URL`, `DEVICE_CODE` và `DEVICE_KEY`. `SCAN_URL` dùng địa chỉ IPv4 trong mạng LAN của máy chạy backend, cổng 8080 và đường dẫn `/vehicle-management/api/hardware/card-scans`.
4. Mở sketch trong Arduino IDE, chọn **NodeMCU 1.0** và cổng COM phù hợp, rồi nạp chương trình. Đặt Serial Monitor ở tốc độ **115200 baud**.
5. Trên trang **Vận hành vào / ra bãi**, chọn cùng bãi xe, nhập `deviceCode` của đầu đọc vào ô **Mã đầu đọc RFID** và bật **Nhận quẹt RFID**. Đảm bảo camera trong trình duyệt sẵn sàng. Trang này chỉ xử lý lượt quẹt từ đầu đọc đã chọn. Nhấn nút phần cứng để chuyển chế độ IN/OUT; khi backend nhận lượt quẹt hợp lệ, trang web sẽ tự chuyển sang chế độ tương ứng.

Khi backend tiếp nhận lượt quẹt, Serial Monitor sẽ hiển thị `Backend HTTP: 202`. Mã 401 nghĩa là khóa thiết bị sai; 404 là không tìm thấy đầu đọc hoặc thẻ; 409 là đầu đọc, làn, bãi xe hoặc trạng thái thẻ không phù hợp. Nếu Wi-Fi hoặc HTTP gặp lỗi, barrier vẫn đóng. Mã 202 chỉ xác nhận **lượt quẹt đã được tiếp nhận**, chưa có nghĩa là check-in/check-out đã hoàn tất. Hãy tiếp tục quy trình xác nhận hoặc thanh toán trên web. Việc điều khiển barrier sau khi hoàn tất là bước riêng.

Trong bản thử nghiệm nội bộ này, khóa `X-Device-Key` được gửi qua HTTP. Nếu triển khai ngoài mạng LAN tin cậy, cần dùng HTTPS.
