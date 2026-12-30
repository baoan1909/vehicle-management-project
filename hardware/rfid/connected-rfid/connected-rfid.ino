#include <ESP8266WiFi.h>
#include <ESP8266HTTPClient.h>
#include <WiFiClientSecureBearSSL.h>
#include <time.h>
#include <SPI.h>
#include <MFRC522.h>
#include <Servo.h>

// ==================== CẤU HÌNH ====================

const char* WIFI_SSID = "RedmiNote11";
const char* WIFI_PASSWORD = "12345678";

const char* SCAN_URL =
    "https://api-coparking.banhubtech.id.vn/vehicle-management/api/hardware/card-scans";

const char* DEVICE_CODE = "CRD-58308549ED71";
const char* DEVICE_KEY = "123456";

// ==================== CHÂN PHẦN CỨNG ====================

constexpr uint8_t RFID_SS_PIN = D2;
constexpr uint8_t RFID_RST_PIN = D1;

// D0: điện trở kéo lên 3V3, nút nối GND.
constexpr uint8_t MODE_BUTTON_PIN = D0;

constexpr uint8_t BARRIER_SERVO_PIN = D3;

// Buzzer kích mức LOW.
constexpr uint8_t BUZZER_PIN = D4;

// ==================== THỜI GIAN ====================

constexpr unsigned long BUTTON_DEBOUNCE_MS = 50;
constexpr unsigned long SCAN_COOLDOWN_MS = 2500;
constexpr unsigned long COMMAND_POLL_MS = 1000;
constexpr unsigned long BARRIER_OPEN_MS = 2500;
constexpr unsigned long BUZZER_BEEP_MS = 100;

constexpr time_t MIN_VALID_TLS_TIME = 1704067200;
constexpr unsigned long TLS_TIME_WAIT_MS = 30000;
constexpr unsigned long TLS_TIME_RETRY_MS = 60000;
constexpr uint16_t BACKEND_HTTP_TIMEOUT_MS = 10000;

// ==================== CHỨNG CHỈ HTTPS ====================

// ISRG Root X1 của Let's Encrypt.
// https://letsencrypt.org/certs/isrgrootx1.pem
static const char BACKEND_ROOT_CA[] PROGMEM = R"CERT(
-----BEGIN CERTIFICATE-----
MIIFazCCA1OgAwIBAgIRAIIQz7DSQONZRGPgu2OCiwAwDQYJKoZIhvcNAQELBQAw
TzELMAkGA1UEBhMCVVMxKTAnBgNVBAoTIEludGVybmV0IFNlY3VyaXR5IFJlc2Vh
cmNoIEdyb3VwMRUwEwYDVQQDEwxJU1JHIFJvb3QgWDEwHhcNMTUwNjA0MTEwNDM4
WhcNMzUwNjA0MTEwNDM4WjBPMQswCQYDVQQGEwJVUzEpMCcGA1UEChMgSW50ZXJu
ZXQgU2VjdXJpdHkgUmVzZWFyY2ggR3JvdXAxFTATBgNVBAMTDElTUkcgUm9vdCBY
MTCCAiIwDQYJKoZIhvcNAQEBBQADggIPADCCAgoCggIBAK3oJHP0FDfzm54rVygc
h77ct984kIxuPOZXoHj3dcKi/vVqbvYATyjb3miGbESTtrFj/RQSa78f0uoxmyF+
0TM8ukj13Xnfs7j/EvEhmkvBioZxaUpmZmyPfjxwv60pIgbz5MDmgK7iS4+3mX6U
A5/TR5d8mUgjU+g4rk8Kb4Mu0UlXjIB0ttov0DiNewNwIRt18jA8+o+u3dpjq+sW
T8KOEUt+zwvo/7V3LvSye0rgTBIlDHCNAymg4VMk7BPZ7hm/ELNKjD+Jo2FR3qyH
B5T0Y3HsLuJvW5iB4YlcNHlsdu87kGJ55tukmi8mxdAQ4Q7e2RCOFvu396j3x+UC
B5iPNgiV5+I3lg02dZ77DnKxHZu8A/lJBdiB3QW0KtZB6awBdpUKD9jf1b0SHzUv
KBds0pjBqAlkd25HN7rOrFleaJ1/ctaJxQZBKT5ZPt0m9STJEadao0xAH0ahmbWn
OlFuhjuefXKnEgV4We0+UXgVCwOPjdAvBbI+e0ocS3MFEvzG6uBQE3xDk3SzynTn
jh8BCNAw1FtxNrQHusEwMFxIt4I7mKZ9YIqioymCzLq9gwQbooMDQaHWBfEbwrbw
qHyGO0aoSCqI3Haadr8faqU9GY/rOPNk3sgrDQoo//fb4hVC1CLQJ13hef4Y53CI
rU7m2Ys6xt0nUW7/vGT1M0NPAgMBAAGjQjBAMA4GA1UdDwEB/wQEAwIBBjAPBgNV
HRMBAf8EBTADAQH/MB0GA1UdDgQWBBR5tFnme7bl5AFzgAiIyBpY9umbbjANBgkq
hkiG9w0BAQsFAAOCAgEAVR9YqbyyqFDQDLHYGmkgJykIrGF1XIpu+ILlaS/V9lZL
ubhzEFnTIZd+50xx+7LSYK05qAvqFyFWhfFQDlnrzuBZ6brJFe+GnY+EgPbk6ZGQ
3BebYhtF8GaV0nxvwuo77x/Py9auJ/GpsMiu/X1+mvoiBOv/2X/qkSsisRcOj/KK
NFtY2PwByVS5uCbMiogziUwthDyC3+6WVwW6LLv3xLfHTjuCvjHIInNzktHCgKQ5
ORAzI4JMPJ+GslWYHb4phowim57iaztXOoJwTdwJx4nLCgdNbOhdjsnvzqvHu7Ur
TkXWStAmzOVyyghqpZXjFaH3pO3JLF+l+/+sKAIuvtd7u+Nxe5AW0wdeRlN8NwdC
jNPElpzVmbUq4JUagEiuTDkHzsxHpFKVK7q4+63SM1N95R1NbdWhscdCb+ZAJzVc
oyi3B43njTOQ5yOf+1CceWxG1bQVs5ZufpsMljq4Ui0/1lvh+wjChP4kqKOJ2qxq
4RgqsahDYVvTH9w7jXbyLeiNdd8XM2w9U/t7y0Ff/9yi0GE44Za4rF2LN9d11TPA
mRGunUHBcnWEvgJBQl9nJEiU0Zsnvgc/ubhPgXRR4Xq37Z0j4r7g1SgEEzwxA57d
emyPxgcYxn/eR44/KJ4EBs+lVDR3veyJm+kXQ99b21/+jh5Xos1AnX5iItreGCc=
-----END CERTIFICATE-----
)CERT";

BearSSL::X509List backendTrustAnchors(BACKEND_ROOT_CA);
BearSSL::Session backendTlsSession;

// Dùng chung kết nối cho scan, polling và ACK.
BearSSL::WiFiClientSecure backendClient;
HTTPClient backendHttp;

// ==================== TRẠNG THÁI ====================

MFRC522 rfid(RFID_SS_PIN, RFID_RST_PIN);
Servo barrier;

bool checkInMode = true;
bool lastButtonReading = HIGH;
bool stableButtonState = HIGH;

unsigned long buttonChangedAt = 0;
unsigned long lastScanAt = 0;
unsigned long lastCommandPollAt = 0;
unsigned long barrierOpenedAt = 0;

bool barrierOpen = false;
String lastCommandId;

void connectWiFi();
void updateBarrier();
void updateModeButton();

// ==================== ĐỒNG BỘ GIỜ ====================

bool ensureBackendClock() {
  if (time(nullptr) >= MIN_VALID_TLS_TIME) return true;
  if (WiFi.status() != WL_CONNECTED) return false;

  static bool attempted = false;
  static unsigned long lastAttemptAt = 0;

  if (attempted &&
      millis() - lastAttemptAt < TLS_TIME_RETRY_MS) {
    return false;
  }

  attempted = true;
  lastAttemptAt = millis();

  Serial.println(F("Syncing clock for HTTPS..."));

  Serial.print(F("Wi-Fi RSSI: "));
  Serial.println(WiFi.RSSI());

  Serial.print(F("DNS server: "));
  Serial.println(WiFi.dnsIP());

  IPAddress ntpAddress;

  if (WiFi.hostByName(
          "time.cloudflare.com", ntpAddress, 5000) == 1) {
    Serial.print(F("NTP DNS OK: "));
    Serial.println(ntpAddress);
  } else {
    Serial.println(
        F("Cannot resolve time.cloudflare.com; trying NTP servers.")
    );
  }

  configTime(
      0, 0,
      "time.cloudflare.com",
      "time.google.com",
      "pool.ntp.org"
  );

  const unsigned long startedAt = millis();

  while (WiFi.status() == WL_CONNECTED &&
         time(nullptr) < MIN_VALID_TLS_TIME &&
         millis() - startedAt < TLS_TIME_WAIT_MS) {
    updateModeButton();
    updateBarrier();
    delay(100);
  }

  if (time(nullptr) >= MIN_VALID_TLS_TIME) {
    Serial.print(F("NTP OK. Unix time: "));
    Serial.println(
        static_cast<unsigned long>(time(nullptr))
    );
    return true;
  }

  Serial.print(F("Wi-Fi status: "));
  Serial.println(static_cast<int>(WiFi.status()));

  Serial.println(
      F("NTP timeout; retrying after 60 seconds.")
  );

  return false;
}

// ==================== HTTPS ====================

bool beginBackendRequest(
    HTTPClient& http,
    BearSSL::WiFiClientSecure& client,
    const String& url
) {
  if (!url.startsWith("https://")) {
    Serial.println(F("Backend URL must start with https://"));
    return false;
  }

  if (WiFi.status() != WL_CONNECTED || !ensureBackendClock()) {
    return false;
  }

  client.setTrustAnchors(&backendTrustAnchors);
  client.setSession(&backendTlsSession);
  client.setTimeout(BACKEND_HTTP_TIMEOUT_MS);

  if (!http.begin(client, url)) {
    Serial.println(F("Invalid backend HTTPS URL."));
    return false;
  }

  http.setTimeout(BACKEND_HTTP_TIMEOUT_MS);

  // Giữ kết nối nếu server cho phép tái sử dụng.
  http.setReuse(true);

  return true;
}

void printBackendFailure(
    HTTPClient& http,
    BearSSL::WiFiClientSecure& client,
    int status
) {
  if (status > 0) {
    const String response = http.getString();

    if (response.length() > 0) {
      Serial.println(response);
    }

    return;
  }

  Serial.print(F("HTTP transport error: "));
  Serial.println(HTTPClient::errorToString(status));

  char tlsError[160] = {};

  const int tlsCode =
      client.getLastSSLError(tlsError, sizeof(tlsError));

  if (tlsCode != 0) {
    Serial.print(F("TLS error: "));
    Serial.print(tlsCode);
    Serial.print(F(" "));
    Serial.println(tlsError);
  }

  // Khi lỗi truyền tải, bỏ kết nối để lần sau kết nối lại.
  client.stop();
}

// ==================== BUZZER ====================

void beepScanAccepted() {
  digitalWrite(BUZZER_PIN, LOW);
  delay(BUZZER_BEEP_MS);
  digitalWrite(BUZZER_PIN, HIGH);
}

// ==================== BARRIER ====================

String barrierCommandUrl() {
  String url(SCAN_URL);
  url.replace("/card-scans", "/barrier-commands");
  return url;
}

void updateBarrier() {
  if (barrierOpen &&
      millis() - barrierOpenedAt >= BARRIER_OPEN_MS) {
    barrier.write(0);
    barrierOpen = false;
    Serial.println(F("Barrier closed."));
  }
}

void acknowledgeBarrierCommand(const String& commandId) {
  BearSSL::WiFiClientSecure& client = backendClient;
  HTTPClient& http = backendHttp;

  const String url =
      barrierCommandUrl() + "/" + commandId +
      "/ack?deviceCode=" + DEVICE_CODE;

  if (!beginBackendRequest(http, client, url)) return;

  http.addHeader("X-Device-Key", DEVICE_KEY);

  const int status = http.POST("");

  Serial.print(F("Barrier ACK HTTP: "));
  Serial.println(status);

  if (status != 204) {
    printBackendFailure(http, client, status);
  }

  http.end();
}

void pollBarrierCommand() {
  if (millis() - lastCommandPollAt < COMMAND_POLL_MS) return;

  lastCommandPollAt = millis();

  if (WiFi.status() != WL_CONNECTED) {
    connectWiFi();
    return;
  }

  BearSSL::WiFiClientSecure& client = backendClient;
  HTTPClient& http = backendHttp;

  const String url =
      barrierCommandUrl() + "/next?deviceCode=" + DEVICE_CODE;

  if (!beginBackendRequest(http, client, url)) return;

  http.addHeader("X-Device-Key", DEVICE_KEY);

  const int status = http.GET();

  if (status == 200) {
    // Đọc hết response trước khi dùng lại kết nối.
    const String body = http.getString();
    const String marker = "\"commandId\":\"";

    const int start = body.indexOf(marker);
    const int valueStart =
        start < 0 ? -1 : start + marker.length();
    const int valueEnd =
        valueStart < 0 ? -1 : body.indexOf('"', valueStart);

    if (valueStart >= 0 &&
        valueEnd > valueStart &&
        body.indexOf("\"action\":\"OPEN\"") >= 0) {
      const String commandId =
          body.substring(valueStart, valueEnd);

      if (commandId != lastCommandId) {
        lastCommandId = commandId;

        barrier.write(90);
        barrierOpenedAt = millis();
        barrierOpen = true;

        Serial.println(
            F("Barrier opened after successful check-in/out.")
        );
      }

      http.end();

      // Dùng tiếp cùng kết nối nếu server vẫn giữ kết nối.
      acknowledgeBarrierCommand(commandId);
      return;
    }
  } else if (status != 204) {
    Serial.print(F("Barrier poll HTTP: "));
    Serial.println(status);

    printBackendFailure(http, client, status);
  }

  http.end();
}

// ==================== NÚT CHUYỂN CHẾ ĐỘ ====================

void updateModeButton() {
  const bool reading = digitalRead(MODE_BUTTON_PIN);

  if (reading != lastButtonReading) {
    buttonChangedAt = millis();
  }

  if (millis() - buttonChangedAt >= BUTTON_DEBOUNCE_MS &&
      reading != stableButtonState) {
    stableButtonState = reading;

    if (stableButtonState == LOW) {
      checkInMode = !checkInMode;

      Serial.println(
          checkInMode
              ? F("MODE: CHECK-IN")
              : F("MODE: CHECK-OUT")
      );
    }
  }

  lastButtonReading = reading;
}

// ==================== ĐỌC UUID TRÊN THẺ ====================

bool readDatabaseUid(String& uid) {
  MFRC522::MIFARE_Key key;

  for (uint8_t i = 0; i < 6; i++) {
    key.keyByte[i] = 0xFF;
  }

  MFRC522::StatusCode status = rfid.PCD_Authenticate(
      MFRC522::PICC_CMD_MF_AUTH_KEY_A,
      4,
      &key,
      &(rfid.uid)
  );

  if (status != MFRC522::STATUS_OK) {
    Serial.print(F("RFID auth failed: "));
    Serial.println(rfid.GetStatusCodeName(status));
    return false;
  }

  byte payload[48];

  for (uint8_t index = 0; index < 3; index++) {
    byte blockBuffer[18];
    byte bufferSize = sizeof(blockBuffer);

    status = rfid.MIFARE_Read(
        4 + index,
        blockBuffer,
        &bufferSize
    );

    if (status != MFRC522::STATUS_OK || bufferSize < 16) {
      Serial.print(F("RFID block read failed: "));
      Serial.println(4 + index);
      return false;
    }

    memcpy(payload + 16 * index, blockBuffer, 16);
  }

  // UUID gồm 36 ký tự ASCII trong block 4, 5, 6.
  // 12 byte còn lại phải bằng 0.
  for (uint8_t i = 0; i < 36; i++) {
    const char value = static_cast<char>(payload[i]);

    const bool hyphen =
        i == 8 || i == 13 || i == 18 || i == 23;

    const bool hex =
        (value >= '0' && value <= '9') ||
        (value >= 'a' && value <= 'f') ||
        (value >= 'A' && value <= 'F');

    if (hyphen ? value != '-' : !hex) {
      return false;
    }
  }

  for (uint8_t i = 36; i < 48; i++) {
    if (payload[i] != 0) {
      return false;
    }
  }

  uid = "";
  uid.reserve(36);

  for (uint8_t i = 0; i < 36; i++) {
    uid += static_cast<char>(payload[i]);
  }

  return true;
}

// ==================== WI-FI ====================

void connectWiFi() {
  if (WiFi.status() == WL_CONNECTED) return;

  Serial.println(F("Connecting Wi-Fi..."));

  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

  const unsigned long startedAt = millis();

  while (WiFi.status() != WL_CONNECTED &&
         millis() - startedAt < 30000) {
    updateModeButton();
    updateBarrier();
    delay(100);
  }

  if (WiFi.status() == WL_CONNECTED) {
    Serial.print(F("ESP IP: "));
    Serial.println(WiFi.localIP());
  } else {
    Serial.println(F("Wi-Fi unavailable; gate remains closed."));
  }
}

// ==================== GỬI LƯỢT QUẸT ====================

void sendScan(const String& uid, bool directionIsIn) {
  connectWiFi();

  if (WiFi.status() != WL_CONNECTED) return;

  BearSSL::WiFiClientSecure& client = backendClient;
  HTTPClient& http = backendHttp;

  if (!beginBackendRequest(http, client, String(SCAN_URL))) {
    return;
  }

  http.addHeader("Content-Type", "application/json");
  http.addHeader("X-Device-Key", DEVICE_KEY);

  const String body =
      String("{\"deviceCode\":\"") + DEVICE_CODE +
      "\",\"cardUid\":\"" + uid +
      "\",\"direction\":\"" +
      (directionIsIn ? "IN" : "OUT") + "\"}";

  const unsigned long postStartedAt = millis();
  const int status = http.POST(body);
  const unsigned long postDurationMs =
      millis() - postStartedAt;

  Serial.print(F("Backend HTTP: "));
  Serial.println(status);

  Serial.print(F("POST duration ms: "));
  Serial.println(postDurationMs);

  if (status == 202) {
    // Phải đọc hết response trước khi tái sử dụng kết nối.
    http.getString();

    Serial.println(
        F("Scan accepted. Continue check-in/out on the web.")
    );

    beepScanAccepted();
  } else {
    printBackendFailure(http, client, status);
  }

  http.end();
}

// ==================== KHỞI ĐỘNG ====================

void setup() {
  Serial.begin(115200);
  delay(300);

  digitalWrite(BUZZER_PIN, HIGH);
  pinMode(BUZZER_PIN, OUTPUT);

  // D0 sử dụng điện trở kéo lên bên ngoài.
  pinMode(MODE_BUTTON_PIN, INPUT);

  barrier.attach(BARRIER_SERVO_PIN);
  barrier.write(0);

  SPI.begin();
  rfid.PCD_Init();

  Serial.print(F("RC522 Version: 0x"));
  Serial.println(
      rfid.PCD_ReadRegister(MFRC522::VersionReg),
      HEX
  );

  Serial.println(F("MODE: CHECK-IN"));

  connectWiFi();

  if (WiFi.status() == WL_CONNECTED) {
    ensureBackendClock();
  }
}

// ==================== VÒNG LẶP ====================

void loop() {
  updateBarrier();
  updateModeButton();

  // Ưu tiên đọc thẻ. Chỉ polling khi chưa có thẻ mới.
  if (!rfid.PICC_IsNewCardPresent() ||
      !rfid.PICC_ReadCardSerial()) {
    pollBarrierCommand();
    return;
  }

  String uid;
  const bool decoded = readDatabaseUid(uid);

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();

  if (!decoded) {
    Serial.println(
        F("Card does not contain a valid database UUID in blocks 4-6.")
    );
    return;
  }

  if (lastScanAt != 0 &&
      millis() - lastScanAt < SCAN_COOLDOWN_MS) {
    return;
  }

  lastScanAt = millis();

  const bool directionIsIn = checkInMode;

  Serial.print(F("Database UID: "));
  Serial.println(uid);

  sendScan(uid, directionIsIn);
}