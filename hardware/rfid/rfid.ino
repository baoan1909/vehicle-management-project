#include <SPI.h>
#include <MFRC522.h>

#define SS_PIN  D2
#define RST_PIN D1
#define LED_PIN D0

MFRC522 rfid(SS_PIN, RST_PIN);

void setup() {
  Serial.begin(115200);

  pinMode(LED_PIN, OUTPUT);
  digitalWrite(LED_PIN, LOW);  // Tắt LED lúc khởi động

  SPI.begin();
  rfid.PCD_Init();

  Serial.println();
  Serial.println("Dua the lai gan RC522...");
}

void loop() {
  if (!rfid.PICC_IsNewCardPresent()) return;
  if (!rfid.PICC_ReadCardSerial()) return;

  Serial.print("DOC THE THANH CONG - UID goc: ");
  for (byte i = 0; i < rfid.uid.size; i++) {
    if (rfid.uid.uidByte[i] < 0x10) Serial.print('0');
    Serial.print(rfid.uid.uidByte[i], HEX);
  }
  Serial.println();

  MFRC522::PICC_Type loaiThe = rfid.PICC_GetType(rfid.uid.sak);
  Serial.print("Loai the: ");
  Serial.println(rfid.PICC_GetTypeName(loaiThe));

  digitalWrite(LED_PIN, HIGH);  // Sáng một lần
  delay(200);
  digitalWrite(LED_PIN, LOW);

  rfid.PICC_HaltA();
  rfid.PCD_StopCrypto1();
}