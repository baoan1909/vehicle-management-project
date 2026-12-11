package com.ban.vehicle_management.infrastructure.realtime.parking;

import static org.mockito.Mockito.verify;

import com.ban.vehicle_management.application.parking.realtime.model.ParkingRealtimeEvent;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@ExtendWith(MockitoExtension.class)
class ParkingRealtimeRabbitConsumerCardScanTest {

    @Mock private SimpMessagingTemplate messagingTemplate;
    @InjectMocks private ParkingRealtimeRabbitConsumer consumer;

    @Test
    void cardUidIsSentToRestrictedTopic() {
        UUID lotId = UUID.randomUUID();
        ParkingRealtimeEvent event = new ParkingRealtimeEvent("RFID_CARD_SCANNED", lotId,
                null, null, null, null, null, Map.of("cardUid", UUID.randomUUID().toString()));

        consumer.handle(event);

        verify(messagingTemplate).convertAndSend("/topic/parking-lots/" + lotId + "/card-scans", event);
    }
}
