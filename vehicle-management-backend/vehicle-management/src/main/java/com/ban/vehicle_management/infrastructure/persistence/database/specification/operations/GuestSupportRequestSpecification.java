package com.ban.vehicle_management.infrastructure.persistence.database.specification.operations;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.GuestSupportRequestEntity;
import com.ban.vehicle_management.shared.enumeration.operations.SupportTicketStatus;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class GuestSupportRequestSpecification {
    private GuestSupportRequestSpecification() {
    }

    public static Specification<GuestSupportRequestEntity> filter(
            SupportTicketStatus status, String keyword, Instant retainedAfter) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.greaterThan(root.get("retentionExpiresAt"), retainedAfter));
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                List<Predicate> matches = new ArrayList<>();
                for (String field : List.of("publicReferenceCode", "title", "content", "email", "phone")) {
                    matches.add(builder.like(builder.lower(root.get(field)), pattern, '\\'));
                }
                predicates.add(builder.or(matches.toArray(Predicate[]::new)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
