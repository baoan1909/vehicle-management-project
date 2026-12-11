#include <ESP8266WiFi.h>
#include <ESP8266HTTPClient.h>
#include <WiFiClient.h>
#include <SPI.h>
#include <MFRC522.h>
#include <Servo.h>

// Fill these locally. Do not commit real Wi-Fi passwords or device keys.
const char* WIFI_SSID = "TUYET ANH";
const char* WIFI_PASSWORD = "28082015";
const char* SCAN_URL = "http://192.168.123.213:8080/vehicle-management/api/hardware/card-scans";
const char* DEVICE_CODE = "CRD-40CA7DD18570";
const char* DEVICE_KEY = "123456";

constexpr uint8_t RFID_SS_PIN = D2;
constexpr uint8_t RFID_RST_PIN = D1;
constexpr uint8_t MODE_BUTTON_PIN = D0; // External pull-up to 3V3, button to GND.
constexpr uint8_t BARRIER_SERVO_PIN = D3;
constexpr uint8_t BUZZER_PIN = D4; // Active-low module; D4 stays HIGH during boot.
constexpr unsigned long BUTTON_DEBOUNCE_MS = 50;
constexpr unsigned long SCAN_COOLDOWN_MS = 2500;
constexpr unsigned long COMMAND_POLL_MS = 1000;
constexpr unsigned long BARRIER_OPEN_MS = 2500;
constexpr unsigned long BUZZER_BEEP_MS = 100;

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

void beepScanAccepted() {
  digitalWrite(BUZZER_PIN, LOW);
  delay(BUZZER_BEEP_MS);
  digitalWrite(BUZZER_PIN, HIGH);
}

String barrierCommandUrl() {
  String url(SCAN_URL);
  url.replace("/card-scans", "/barrier-commands");
  return url;
}

void updateBarrier() {
  if (barrierOpen && millis() - barrierOpenedAt >= BARRIER_OPEN_MS) {
    barrier.write(0);
    barrierOpen = false;
    Serial.println(F("Barrier closed."));
  }
}

void acknowledgeBarrierCommand(const String& commandId) {
  WiFiClient client;
  HTTPClient http;
  const String url = barrierCommandUrl() + "/" + commandId + "/ack?deviceCode=" + DEVICE_CODE;
  if (!http.begin(client, url)) return;
  http.setTimeout(3000);
  http.addHeader("X-Device-Key", DEVICE_KEY);
  const int status = http.POST("");
  Serial.print(F("Barrier ACK HTTP: "));
  Serial.println(status);
  http.end();
}

void pollBarrierCommand() {
  if (millis() - lastCommandPollAt < COMMAND_POLL_MS) return;
  lastCommandPollAt = millis();
  if (WiFi.status() != WL_CONNECTED) {
    connectWiFi();
    return;
  }

  WiFiClient client;
  HTTPClient http;
  const String url = barrierCommandUrl() + "/next?deviceCode=" + DEVICE_CODE;
  if (!http.begin(client, url)) return;
  http.setTimeout(3000);
  http.addHeader("X-Device-Key", DEVICE_KEY);
  const int status = http.GET();
  if (status == 200) {
    const String body = http.getString();
    const String marker = "\"commandId\":\"";
    const int start = body.indexOf(marker);
    const int valueStart = start < 0 ? -1 : start + marker.length();
    const int valueEnd = valueStart < 0 ? -1 : body.indexOf('"', valueStart);
    if (valueStart >= 0 && valueEnd > valueStart && body.indexOf("\"action\":\"OPEN\"") >= 0) {
      const String commandId = body.substring(valueStart, valueEnd);
      if (commandId != lastCommandId) {
        lastCommandId = commandId;
        barrier.write(90);
        barrierOpenedAt = millis();
        barrierOpen = true;
        Serial.println(F("Barrier opened after successful check-in/out."));
      }
      http.end();
      acknowledgeBarrierCommand(commandId);
      return;
    }
  } else if (status != 204) {
    Serial.print(F("Barrier poll HTTP: "));
    Serial.println(status);
  }
  http.end();
}

void updateModeButton() {
  const bool reading = digitalRead(MODE_BUTTON_PIN);
  if (reading != lastButtonReading) buttonChangedAt = millis();
  if (millis() - buttonChangedAt >= BUTTON_DEBOUNCE_MS && reading != stableButtonState) {
    stableButtonState = reading;
    if (stableButtonState == LOW) {
      checkInMode = !checkInMode;
      Serial.println(checkInMode ? F("MODE: CHECK-IN") : F("MODE: CHECK-OUT"));
    }
  }
  lastButtonReading = reading;
}

bool readDatabaseUid(String& uid) {
  MFRC522::MIFARE_Key key;
  for (uint8_t i = 0; i < 6; i++) key.keyByte[i] = 0xFF;

  MFRC522::StatusCode status = rfid.PCD_Authenticate(
      MFRC522::PICC_CMD_MF_AUTH_KEY_A, 4, &key, &(rfid.uid));
  if (status != MFRC522::STATUS_OK) {
    Serial.print(F("RFID auth failed: "));
    Serial.println(rfid.GetStatusCodeName(status));
    return false;
  }

  byte payload[48];
  for (uint8_t index = 0; index < 3; index++) {
    byte blockBuffer[18];
    byte bufferSize = sizeof(blockBuffer);
    status = rfid.MIFARE_Read(4 + index, blockBuffer, &bufferSize);
    if (status != MFRC522::STATUS_OK || bufferSize < 16) {
      Serial.print(F("RFID block read failed: "));
      Serial.println(4 + index);
      return false;
    }
    memcpy(payload + 16 * index, blockBuffer, 16);
  }

  // The database UUID was written as 36 ASCII bytes across blocks 4, 5, 6.
  // All remaining 12 bytes must be zero. An unprogrammed card is rejected.
  for (uint8_t i = 0; i < 36; i++) {
    char value = static_cast<char>(payload[i]);
    bool hyphen = i == 8 || i == 13 || i == 18 || i == 23;
    bool hex = (value >= '0' && value <= '9')
        || (value >= 'a' && value <= 'f')
        || (value >= 'A' && value <= 'F');
    if (hyphen ? value != '-' : !hex) return false;
  }
  for (uint8_t i = 36; i < 48; i++) {
    if (payload[i] != 0) return false;
  }
  uid = "";
  uid.reserve(36);
  for (uint8_t i = 0; i < 36; i++) uid += static_cast<char>(payload[i]);
  return true;
}

void connectWiFi() {
  if (WiFi.status() == WL_CONNECTED) return;
  Serial.println(F("Connecting Wi-Fi..."));
  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  unsigned long startedAt = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - startedAt < 12000) {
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

void sendScan(const String& uid, bool directionIsIn) {
  connectWiFi();
  if (WiFi.status() != WL_CONNECTED) return;

  WiFiClient client;
  HTTPClient http;
  if (!http.begin(client, SCAN_URL)) {
    Serial.println(F("Invalid backend URL."));
    return;
  }
  http.setTimeout(6000);
  http.addHeader("Content-Type", "application/json");
  http.addHeader("X-Device-Key", DEVICE_KEY);
  const String body = String("{\"deviceCode\":\"") + DEVICE_CODE
      + "\",\"cardUid\":\"" + uid
      + "\",\"direction\":\"" + (directionIsIn ? "IN" : "OUT") + "\"}";
  const int status = http.POST(body);
  Serial.print(F("Backend HTTP: "));
  Serial.println(status);
  if (status == 202) {
    Serial.println(F("Scan accepted. Continue check-in/out on the web."));
    beepScanAccepted();
  } else if (status > 0) {
    Serial.println(http.getString());
  } else {
    Serial.println(F("Backend connection failed."));
  }
  http.end();
}

void setup() {
  Serial.begin(115200);
  delay(300);
  digitalWrite(BUZZER_PIN, HIGH);
  pinMode(BUZZER_PIN, OUTPUT);
  pinMode(MODE_BUTTON_PIN, INPUT); // D0 has the external pull-up in this circuit.
  barrier.attach(BARRIER_SERVO_PIN);
  barrier.write(0);
  SPI.begin();
  rfid.PCD_Init();
  Serial.print(F("RC522 Version: 0x"));
  Serial.println(rfid.PCD_ReadRegister(MFRC522::VersionReg), HEX);
  Serial.println(F("MODE: CHECK-IN"));
  connectWiFi();
}

void loop() {
  updateBarrier();
  updateModeButton();
  pollBarrierCommand();
  if (!rfid.PICC_IsNewCardPresent() || !rfid.PICC_ReadCardSerial()) return;

  String uid;
  const bool decoded = readDatabaseUid(uid);
  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();
  if (!decoded) {
    Serial.println(F("Card does not contain a valid database UUID in blocks 4-6."));
    return;
  }
  if (lastScanAt != 0 && millis() - lastScanAt < SCAN_COOLDOWN_MS) return;
  lastScanAt = millis();
  const bool directionIsIn = checkInMode;
  Serial.print(F("Database UID: "));
  Serial.println(uid);
  sendScan(uid, directionIsIn);
}
