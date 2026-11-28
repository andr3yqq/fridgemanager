package com.example.smartfridge.services;

import com.example.smartfridge.exceptions.InvalidRequestException;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Clients may only sort by fields that are explicitly listed, never by arbitrary entity paths. */
final class SortAllowlist {

    static final Set<String> FRIDGE_ITEMS =
            Set.of("name", "category", "quantity", "price", "expirationDate", "buyingDate", "createdAt");
    static final Set<String> GROCERY_LISTS = Set.of("name", "createdAt");
    static final Set<String> GROCERY_ITEMS = Set.of("name", "category", "quantity", "purchased", "createdAt");
    static final Set<String> MEMBERS = Set.of("username");
    static final Set<String> INVITES = Set.of("createdAt", "expiresAt");

    private SortAllowlist() {}

    static void require(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new InvalidRequestException(
                        "Cannot sort by '" + order.getProperty() + "'. Allowed sort fields: " + new TreeSet<>(allowed));
            }
        }
    }
}
