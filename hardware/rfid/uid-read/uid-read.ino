#include <SPI.h>
#include <MFRC522.h>
#include <string.h>

#define SS_PIN  D2
#define RST_PIN D1
#define LED_PIN D0

MFRC522 rfid(SS_PIN, RST_PIN);
MFRC522::MIFARE_Key key;

const byte blocks[3] = {4, 5, 6};

bool laKyTuHex(char c) {
  return (c >= '0' && c <= '9') ||
         (c >= 'a' && c <= 'f') ||
         (c >= 'A' && c <= 'F');
}

bool docUidDatabase(char uidDatabase[37]) {
  if (rfid.PICC_GetType(rfid.uid.sak) != MFRC522::PICC_TYPE_MIFARE_1K) {
    Serial.println("The nay khong phai MIFARE 1KB.");
    return false;
  }

  MFRC522::StatusCode status = rfid.PCD_Authenticate(
    MFRC522::PICC_CMD_MF_AUTH_KEY_A,
    blocks[0],
    &key,
    &(rfid.uid)
  );

  if (status != MFRC522::STATUS_OK) {
    Serial.print("Khong xac thuc duoc sector 1: ");
    Serial.println(rfid.GetStatusCodeName(status));
    return false;
  }

  byte duLieu[48];

  for (byte i = 0; i < 3; i++) {
    byte buffer[18];
    byte kichThuoc = sizeof(buffer);

    status = rfid.MIFARE_Read(blocks[i], buffer, &kichThuoc);

    if (status != MFRC522::STATUS_OK) {
      Serial.print("Khong doc duoc block ");
      Serial.print(blocks[i]);
      Serial.print(": ");
      Serial.println(rfid.GetStatusCodeName(status));
      return false;
    }

    memcpy(&duLieu[i * 16], buffer, 16);
  }

  // Kiểm tra 36 ký tự UUID: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
  for (byte i = 0; i < 36; i++) {
    bool viTriDauGach = (i == 8 || i == 13 || i == 18 || i == 23);
    char c = (char)duLieu[i];

    if (viTriDauGach) {
      if (c != '-') return false;
    } else {
      if (!laKyTuHex(c)) return false;
    }
  }

  // Code ghi trước đó đã điền số 0 vào 12 byte còn lại
  for (byte i = 36; i < 48; i++) {
    if (duLieu[i] != 0) return false;
  }

  memcpy(uidDatabase, duLieu, 36);
  uidDatabase[36] = '\0';
  return true;
}

void setup() {
  Serial.begin(115200);

  pinMode(LED_PIN, OUTPUT);
  digitalWrite(LED_PIN, LOW);

  for (byte i = 0; i < 6; i++) key.keyByte[i] = 0xFF;

  SPI.begin();
  rfid.PCD_Init();

  Serial.println();
  Serial.println("Dua the lai gan RC522 de doc UID database...");
}

void loop() {
  if (!rfid.PICC_IsNewCardPresent()) return;
  if (!rfid.PICC_ReadCardSerial()) return;

  Serial.print("UID vat ly: ");
  for (byte i = 0; i < rfid.uid.size; i++) {
    if (rfid.uid.uidByte[i] < 0x10) Serial.print('0');
    Serial.print(rfid.uid.uidByte[i], HEX);
  }
  Serial.println();

  char uidDatabase[37];

  if (docUidDatabase(uidDatabase)) {
    Serial.print("UID database tren the: ");
    Serial.println(uidDatabase);

    digitalWrite(LED_PIN, HIGH);
    delay(200);
    digitalWrite(LED_PIN, LOW);

    // Sau này chỉ gửi uidDatabase lên backend ở nhánh này.
  } else {
    Serial.println("The chua co UID database hop le; khong gui backend.");
  }

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();

  Serial.println("Nhay the ra truoc khi quet tiep.");
  delay(300);
}