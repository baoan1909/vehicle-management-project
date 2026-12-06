package com.ban.vehicle_management.infrastructure.persistence.adapter.ai;

import com.ban.vehicle_management.application.ai.port.out.AiModelCatalogPortOut;
import com.ban.vehicle_management.domain.ai.model.AiProviderModel;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.ai.AiModelCatalogEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.ai.AiModelCatalogRepository;
import com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AiModelCatalogPersistenceAdapter implements AiModelCatalogPortOut {
    private static final com.ban.vehicle_management.infrastructure.mapper.ai.AiCatalogTransferMapper GENERATED_TRANSFERS = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.infrastructure.mapper.ai.AiCatalogTransferMapper.class);


    private final AiModelCatalogRepository repository;
    private final ObjectMapper objectMapper;

    public AiModelCatalogPersistenceAdapter(AiModelCatalogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void upsertGeminiModels(List<AiProviderModel> models) {
        Instant now = Instant.now();
        for (AiProviderModel model : models) {
            AiModelCatalogEntity.Key key = new AiModelCatalogEntity.Key();
            GENERATED_TRANSFERS.applyKeyTransfer2(java.util.Objects.requireNonNull(model), key);
            AiModelCatalogEntity entity = repository.findById(key).orElseGet(() -> {
                AiModelCatalogEntity created = new AiModelCatalogEntity();
                GENERATED_TRANSFERS.applyAiModelCatalogEntityTransfer3(java.util.Objects.requireNonNull(model), created);
                created.setDiscoveredAt(now);
                created.setStatus(AiModelStatus.CANDIDATE);
                return created;
            });
            GENERATED_TRANSFERS.applyAiModelCatalogEntityTransfer4(java.util.Objects.requireNonNull(model), toJson(model.supportedActions()), entity);
            entity.setLastSeenAt(now);
            repository.save(entity);
        }
    }

    @Override
    public List<AiProviderModel> findAll() {
        return repository.findAll().stream()
                .map(entity -> GENERATED_TRANSFERS.mapAiProviderModelTransfer1(java.util.Objects.requireNonNull(entity), fromJson(entity.getSupportedActions())))
                .toList();
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (JsonProcessingException exception) {
            return "[]";
        }
    }

    private List<String> fromJson(String value) {
        try {
            return objectMapper.readValue(
                    value == null || value.isBlank() ? "[]" : value,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)
            );
        } catch (Exception exception) {
            return List.of();
        }
    }
}
