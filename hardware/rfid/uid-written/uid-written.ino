#include <SPI.h>
#include <MFRC522.h>
#include <string.h>

#define SS_PIN  D2
#define RST_PIN D1
#define LED_PIN D0

// Thay bằng UID 36 ký tự lấy từ database
const char* DB_UID = "ee277629-5408-4bca-94f2-d0008667a814";

MFRC522 rfid(SS_PIN, RST_PIN);
MFRC522::MIFARE_Key key;

const byte blocks[3] = {4, 5, 6};

bool ghiVaKiemTra() {
  byte duLieu[48] = {0};
  byte docLai[48] = {0};

  memcpy(duLieu, DB_UID, 36);

  // Xác thực sector 1 bằng khóa mặc định của thẻ mới
  MFRC522::StatusCode status = rfid.PCD_Authenticate(
    MFRC522::PICC_CMD_MF_AUTH_KEY_A,
    blocks[0],
    &key,
    &(rfid.uid)
  );

  if (status != MFRC522::STATUS_OK) {
    Serial.print("Xac thuc that bai: ");
    Serial.println(rfid.GetStatusCodeName(status));
    return false;
  }

  // Ghi 36 ký tự vào 3 block dữ liệu, mỗi block 16 byte
  for (byte i = 0; i < 3; i++) {
    status = rfid.MIFARE_Write(blocks[i], &duLieu[i * 16], 16);

    if (status != MFRC522::STATUS_OK) {
      Serial.print("Ghi block ");
      Serial.print(blocks[i]);
      Serial.print(" that bai: ");
      Serial.println(rfid.GetStatusCodeName(status));
      return false;
    }
  }

  // Đọc lại để xác nhận dữ liệu đã ghi
  for (byte i = 0; i < 3; i++) {
    byte buffer[18];
    byte kichThuoc = sizeof(buffer);

    status = rfid.MIFARE_Read(blocks[i], buffer, &kichThuoc);

    if (status != MFRC522::STATUS_OK) {
      Serial.print("Doc lai block ");
      Serial.print(blocks[i]);
      Serial.print(" that bai: ");
      Serial.println(rfid.GetStatusCodeName(status));
      return false;
    }

    memcpy(&docLai[i * 16], buffer, 16);
  }

  if (memcmp(duLieu, docLai, 48) != 0) {
    Serial.println("Du lieu doc lai khong khop!");
    return false;
  }

  char uidTuThe[37];
  memcpy(uidTuThe, docLai, 36);
  uidTuThe[36] = '\0';

  Serial.print("GHI THANH CONG - UID database doc lai: ");
  Serial.println(uidTuThe);
  return true;
}

void setup() {
  Serial.begin(115200);

  pinMode(LED_PIN, OUTPUT);
  digitalWrite(LED_PIN, LOW);

  if (strlen(DB_UID) != 36) {
    Serial.println("Hay thay DB_UID bang UUID 36 ky tu tu database.");
    while (true) delay(1000);
  }

  for (byte i = 0; i < 6; i++) key.keyByte[i] = 0xFF;

  SPI.begin();
  rfid.PCD_Init();

  Serial.println("Dua the MIFARE 1KB lai gan RC522 de ghi...");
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

  if (ghiVaKiemTra()) {
    digitalWrite(LED_PIN, HIGH);
    delay(200);
    digitalWrite(LED_PIN, LOW);
  }

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();

  Serial.println("Nhac the ra. Da hoan thanh mot lan ghi.");
  delay(1500);
}