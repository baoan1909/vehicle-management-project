package com.ban.vehicle_management.infrastructure.security;

import com.ban.vehicle_management.application.hardware.device.port.out.DeviceScanTokenPortOut;
import com.ban.vehicle_management.shared.exception.ServiceUnavailableException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class DeviceScanTokenVerifier implements DeviceScanTokenPortOut {

    private final String configuredToken;

    public DeviceScanTokenVerifier(@Value("${app.hardware.rfid.scan-api-key:}") String configuredToken) {
        this.configuredToken = configuredToken;
    }

    @Override
    public void verify(String suppliedToken) {
        if (!StringUtils.hasText(configuredToken)) {
            throw new ServiceUnavailableException("RFID scan API is not configured");
        }
        if (!StringUtils.hasText(suppliedToken)
                || !MessageDigest.isEqual(configuredToken.getBytes(StandardCharsets.UTF_8),
                        suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new BadCredentialsException("Invalid RFID device token");
        }
    }
}
