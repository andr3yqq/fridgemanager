package com.example.smartfridge.repositories;

import com.example.smartfridge.dtos.ItemFilter;
import com.example.smartfridge.entities.Fridge;
import com.example.smartfridge.entities.ItemRecord;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class ItemSpecifications {

    private static final char ESCAPE = '\\';

    private ItemSpecifications() {}

    /** Items of one fridge matching the filter. The fridge predicate is always applied. */
    public static Specification<ItemRecord> inFridgeMatching(Fridge fridge, ItemFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("fridge"), fridge));
            if (filter.category() != null && !filter.category().isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("category")),
                        filter.category().strip().toLowerCase(Locale.ROOT)));
            }
            if (filter.name() != null && !filter.name().isBlank()) {
                predicates.add(cb.like(
                        cb.lower(root.get("name")),
                        "%" + escapeLike(filter.name().strip().toLowerCase(Locale.ROOT)) + "%",
                        ESCAPE));
            }
            if (filter.expiresBefore() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expirationDate"), filter.expiresBefore()));
            }
            if (filter.expiresAfter() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("expirationDate"), filter.expiresAfter()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
