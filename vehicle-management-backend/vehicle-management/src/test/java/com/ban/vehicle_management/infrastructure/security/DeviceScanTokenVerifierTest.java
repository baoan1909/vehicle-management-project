package com.ban.vehicle_management.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ban.vehicle_management.shared.exception.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;

class DeviceScanTokenVerifierTest {

    @Test
    void rejectsMissingConfigurationAndWrongKey() {
        assertThrows(ServiceUnavailableException.class,
                () -> new DeviceScanTokenVerifier("").verify("some-key"));
        DeviceScanTokenVerifier verifier = new DeviceScanTokenVerifier("configured-key");
        assertThrows(BadCredentialsException.class, () -> verifier.verify(null));
        assertThrows(BadCredentialsException.class, () -> verifier.verify("wrong-key"));
        assertDoesNotThrow(() -> verifier.verify("configured-key"));
    }
}
