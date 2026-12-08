# ESP8266 + RC522: send card scans to the parking page

This step reads the **database UUID stored as ASCII in MIFARE Classic blocks 4, 5 and 6**. It does not change the immutable factory UID of the card. The ESP sends the UUID and the button's IN/OUT mode to the backend. The backend checks the registered reader, configured lane and card status, then sends an event to the parking operations page. The page selects the card and starts its existing camera flow when its conditions are met.

## Wiring

| RC522 | NodeMCU ESP8266 |
| --- | --- |
| SDA/SS | D2 |
| SCK | D5 |
| MOSI | D7 |
| MISO | D6 |
| RST | D1 |
| 3.3V | 3V3 |
| GND | GND |

Connect the button between D0 and GND, with the existing 1 kΩ pull-up from D0 to 3V3. Connect the SG90 signal to D3; power the servo from the separate Arduino USB 5V supply, and connect Arduino GND to ESP GND. The sketch positions the servo at 0° and does not open it on a scan.

## Backend setup

1. Set `RFID_SCAN_API_KEY` to a long random secret in the backend environment, then restart the backend. The endpoint is disabled when the variable is empty. Use the same value for `DEVICE_KEY` in the local Arduino sketch; keep the sketch and its secret out of Git.
2. In **Device management**, create an active `CARD_READER` for the parking lot. Copy its generated `deviceCode` into `DEVICE_CODE` in the sketch. Set its JSON `config` to:

   ```json
   {
     "checkInLaneId": "UUID_OF_ACTIVE_IN_LANE",
     "checkOutLaneId": "UUID_OF_ACTIVE_OUT_LANE"
   }
   ```

   Both lanes must belong to the device's parking lot and have the matching direction. Choose the IN and OUT lanes of the gate being simulated.
3. Edit only the placeholder Wi-Fi credentials, `SCAN_URL`, `DEVICE_CODE`, and `DEVICE_KEY` in a **local copy** of [the Arduino sketch](esp8266_rc522_parking/esp8266_rc522_parking.ino). `SCAN_URL` uses the backend PC's LAN IPv4 address, port 8080 and `/vehicle-management/api/hardware/card-scans`.
4. Open the sketch in Arduino IDE, select NodeMCU 1.0 and the correct COM port, and upload it. Serial Monitor uses 115200 baud.
5. On the **Vận hành vào / ra bãi** page, select the same parking lot, enter the reader's `deviceCode` in **Mã đầu đọc RFID**, enable **Nhận quẹt RFID**, and keep the browser camera available. Only scans from that reader are handled by this browser. Press the hardware button to switch IN/OUT; the web page follows an accepted scan automatically.

The expected Serial Monitor response is `Backend HTTP: 202`. A 401 means the device key is wrong; 404 means the reader or card was not found; 409 means the reader, lane, lot or card state is unsuitable. A Wi-Fi failure or other HTTP error keeps the barrier closed. A 202 means the scan was accepted for delivery, **not** that check-in/check-out has completed. Continue the existing confirmation/payment workflow on the web. Barrier control after final confirmation is a separate step.

The `X-Device-Key` header is sent over HTTP in this local demo. For a network outside the trusted LAN, use HTTPS before deploying this flow.
