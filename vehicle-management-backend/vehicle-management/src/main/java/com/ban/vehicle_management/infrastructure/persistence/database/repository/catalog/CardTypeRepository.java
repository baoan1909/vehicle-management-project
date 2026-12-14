package com.ban.vehicle_management.infrastructure.persistence.database.repository.catalog;

import java.util.Optional;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.catalog.CardTypeEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CardTypeRepository extends JpaRepository<CardTypeEntity, UUID>, JpaSpecificationExecutor<CardTypeEntity> {

    boolean existsByCode(String code);

    boolean existsByCodeAndCardTypeIdNot(String code, UUID cardTypeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from CardTypeEntity item where item.cardTypeId = :id")
    Optional<CardTypeEntity> findByIdForUpdate(@Param("id") UUID id);
}


