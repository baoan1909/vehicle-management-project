#include <SPI.h>
#include <MFRC522.h>
#include <Servo.h>
#include <string.h>

#define RC522_SS   D2
#define RC522_RST  D1
#define BUTTON_PIN D0
#define SERVO_PIN  D3

MFRC522 rfid(RC522_SS, RC522_RST);
MFRC522::MIFARE_Key key;
Servo barrier;

const byte DATA_BLOCKS[3] = {4, 5, 6};
const int CLOSED_ANGLE = 0;
const int OPEN_ANGLE = 90;
const unsigned long OPEN_TIME_MS = 2000;
const unsigned long DEBOUNCE_MS = 50;

bool checkInMode = true;       // Mặc định CHECK-IN
bool barrierOpen = false;
unsigned long barrierOpenedAt = 0;

bool lastButtonReading = HIGH;
bool stableButtonState = HIGH;
unsigned long buttonChangedAt = 0;

void printMode() {
  Serial.print("CHE DO HIEN TAI: ");
  Serial.println(checkInMode ? "CHECK-IN" : "CHECK-OUT");
}

void updateButton() {
  bool reading = digitalRead(BUTTON_PIN);

  if (reading != lastButtonReading) {
    buttonChangedAt = millis();
  }

  if (millis() - buttonChangedAt >= DEBOUNCE_MS &&
      reading != stableButtonState) {
    stableButtonState = reading;

    // Chỉ đổi chế độ lúc nút vừa được nhấn, không đổi liên tục khi giữ nút
    if (stableButtonState == LOW) {
      checkInMode = !checkInMode;
      printMode();
    }
  }

  lastButtonReading = reading;
}

bool isHexChar(char c) {
  return (c >= '0' && c <= '9') ||
         (c >= 'a' && c <= 'f') ||
         (c >= 'A' && c <= 'F');
}

bool readDatabaseUid(char result[37]) {
  if (rfid.PICC_GetType(rfid.uid.sak) != MFRC522::PICC_TYPE_MIFARE_1K) {
    Serial.println("The khong phai MIFARE 1KB.");
    return false;
  }

  MFRC522::StatusCode status = rfid.PCD_Authenticate(
    MFRC522::PICC_CMD_MF_AUTH_KEY_A,
    DATA_BLOCKS[0],
    &key,
    &(rfid.uid)
  );

  if (status != MFRC522::STATUS_OK) {
    Serial.print("Khong xac thuc duoc the: ");
    Serial.println(rfid.GetStatusCodeName(status));
    return false;
  }

  byte data[48];

  for (byte i = 0; i < 3; i++) {
    byte buffer[18];
    byte bufferSize = sizeof(buffer);

    status = rfid.MIFARE_Read(DATA_BLOCKS[i], buffer, &bufferSize);

    if (status != MFRC522::STATUS_OK) {
      Serial.print("Khong doc duoc block ");
      Serial.println(DATA_BLOCKS[i]);
      return false;
    }

    memcpy(&data[i * 16], buffer, 16);
  }

  // Đúng dạng UUID 36 ký tự đã ghi trước đó
  for (byte i = 0; i < 36; i++) {
    bool dashPosition = (i == 8 || i == 13 || i == 18 || i == 23);
    char c = (char)data[i];

    if (dashPosition) {
      if (c != '-') return false;
    } else if (!isHexChar(c)) {
      return false;
    }
  }

  // Code ghi trước đó đệm 12 byte còn lại bằng số 0
  for (byte i = 36; i < 48; i++) {
    if (data[i] != 0) return false;
  }

  memcpy(result, data, 36);
  result[36] = '\0';
  return true;
}

void openBarrier() {
  barrier.write(OPEN_ANGLE);
  barrierOpen = true;
  barrierOpenedAt = millis();
  Serial.println("BARRIER MO: 90 do");
}

void updateBarrier() {
  if (barrierOpen && millis() - barrierOpenedAt >= OPEN_TIME_MS) {
    barrier.write(CLOSED_ANGLE);
    barrierOpen = false;
    Serial.println("BARRIER DONG: 0 do");
    Serial.println("Nhay the ra truoc khi quet tiep.");
  }
}

void setup() {
  Serial.begin(115200);
  delay(100);

  // Đã có điện trở 1 kΩ từ D0 lên 3V3; nút nối D0 xuống GND
  pinMode(BUTTON_PIN, INPUT);
  lastButtonReading = digitalRead(BUTTON_PIN);
  stableButtonState = lastButtonReading;

  barrier.attach(SERVO_PIN);
  barrier.write(CLOSED_ANGLE);

  for (byte i = 0; i < 6; i++) {
    key.keyByte[i] = 0xFF;
  }

  SPI.begin();
  rfid.PCD_Init();

  Serial.println();
  Serial.println("=== MO PHONG BAI XE ===");
  printMode();
  Serial.println("Nhan nut de doi che do; dua the lai gan RC522.");
}

void loop() {
  updateButton();
  updateBarrier();

  // Chờ barrier đóng rồi mới nhận lượt quẹt tiếp theo
  if (barrierOpen) return;

  if (!rfid.PICC_IsNewCardPresent()) return;
  if (!rfid.PICC_ReadCardSerial()) return;

  char databaseUid[37];
  bool validData = readDatabaseUid(databaseUid);

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();

  if (!validData) {
    Serial.println("The chua co UID database hop le - barrier giu dong.");
    return;
  }

  Serial.print("QUET THE O CHE DO ");
  Serial.println(checkInMode ? "CHECK-IN" : "CHECK-OUT");
  Serial.print("UID database: ");
  Serial.println(databaseUid);

  openBarrier();
}