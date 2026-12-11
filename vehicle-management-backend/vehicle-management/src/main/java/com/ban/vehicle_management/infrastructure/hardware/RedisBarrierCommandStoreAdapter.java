package com.ban.vehicle_management.infrastructure.hardware;

import com.ban.vehicle_management.application.hardware.device.model.BarrierCommand;
import com.ban.vehicle_management.application.hardware.device.port.out.BarrierCommandStorePortOut;
import com.ban.vehicle_management.shared.enumeration.parking.LaneDirection;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisBarrierCommandStoreAdapter implements BarrierCommandStorePortOut {
    private static final Duration SCAN_TTL = Duration.ofHours(1);
    private static final Duration COMMAND_TTL = Duration.ofSeconds(90);
    private static final String PREFIX = "hardware:rfid-barrier:";
    private final StringRedisTemplate redis;

    public RedisBarrierCommandStoreAdapter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void rememberScan(String deviceCode, String cardUid, UUID laneId, LaneDirection direction) {
        redis.opsForValue().set(scanKey(cardUid, laneId, direction), deviceCode, SCAN_TTL);
    }

    @Override
    public Optional<String> consumeScan(String cardUid, UUID laneId, LaneDirection direction) {
        return Optional.ofNullable(redis.opsForValue().getAndDelete(scanKey(cardUid, laneId, direction)));
    }

    @Override
    public void enqueue(String deviceCode, UUID eventId) {
        // The event ID is also the command ID, allowing the ESP to ignore repeated polls.
        redis.opsForList().rightPush(commandKey(deviceCode), eventId.toString());
        redis.expire(commandKey(deviceCode), COMMAND_TTL);
    }

    @Override
    public Optional<BarrierCommand> pending(String deviceCode) {
        String value = redis.opsForList().index(commandKey(deviceCode), 0);
        return value == null ? Optional.empty() : Optional.of(new BarrierCommand(UUID.fromString(value), "OPEN"));
    }

    @Override
    public void acknowledge(String deviceCode, UUID commandId) {
        String key = commandKey(deviceCode);
        if (commandId.toString().equals(redis.opsForList().index(key, 0))) {
            redis.opsForList().leftPop(key);
        }
    }

    private String scanKey(String cardUid, UUID laneId, LaneDirection direction) {
        return PREFIX + "scan:" + cardUid.toLowerCase(java.util.Locale.ROOT) + ':' + laneId + ':' + direction;
    }

    private String commandKey(String deviceCode) {
        return PREFIX + "command:" + deviceCode.toUpperCase(java.util.Locale.ROOT);
    }
}
