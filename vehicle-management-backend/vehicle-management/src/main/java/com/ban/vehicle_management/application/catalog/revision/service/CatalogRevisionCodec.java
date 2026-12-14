package com.ban.vehicle_management.application.catalog.revision.service;

import com.ban.vehicle_management.application.catalog.revision.model.command.CatalogRevisionValues;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CatalogRevisionCodec {
    private final ObjectMapper objectMapper;

    public Map<String, String> fields(CatalogRevisionValues values) {
        return objectMapper.convertValue(values, new TypeReference<TreeMap<String, String>>() {});
    }

    public CatalogRevisionValues values(Map<String, String> fields) {
        Map<String, String> normalized = new TreeMap<>(fields);
        normalized.replaceAll((key, value) -> value == null || value.isBlank() ? null : value.trim());
        for (String key : new String[]{"isReturnRequired", "showOnDashboard", "showOnSubscriptionPage"}) {
            String value = normalized.get(key);
            if (value != null && !value.equals("true") && !value.equals("false")) {
                throw new BadRequestException("Giá trị không hợp lệ: " + key);
            }
        }
        return objectMapper.convertValue(normalized, CatalogRevisionValues.class);
    }

    public String json(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception exception) { throw new IllegalStateException("Cannot serialize configuration revision", exception); }
    }

    public Map<String, String> parse(String json) {
        try { return objectMapper.readValue(json, new TypeReference<TreeMap<String, String>>() {}); }
        catch (Exception exception) { throw new IllegalStateException("Invalid stored configuration revision", exception); }
    }

    public String fingerprint(Object source) {
        try {
            Object canonical = objectMapper.convertValue(source, new TypeReference<TreeMap<String, Object>>() {});
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(json(canonical).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) { throw new IllegalStateException("Cannot fingerprint configuration", exception); }
    }
}
