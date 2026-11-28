package com.carbontrack.activity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

final class ActivitySpecs {

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Order.desc("year"), Sort.Order.desc("month"), Sort.Order.desc("id"));

    /** Sortable columns the client may name, mapped to entity properties. */
    private static final Map<String, List<String>> SORTABLE = Map.of(
            "period", List.of("year", "month"),
            "facility", List.of("facility.name"),
            "category", List.of("category"),
            "scope", List.of("scope"),
            "quantity", List.of("quantity"),
            "co2e", List.of("co2eKg"),
            "source", List.of("source"),
            "created", List.of("createdAt"));

    private ActivitySpecs() {
    }

    static Specification<ActivityRecord> matching(Long companyId, ActivityFilter f) {
        Specification<ActivityRecord> spec = (root, q, cb) -> cb.equal(root.get("companyId"), companyId);
        if (f.facilityId() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("facility").get("id"), f.facilityId()));
        }
        if (f.category() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("category"), f.category()));
        }
        if (f.year() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("year"), f.year()));
        }
        if (f.scope() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("scope"), f.scope()));
        }
        if (f.source() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("source"), f.source()));
        }
        if (f.createdBy() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("createdBy"), f.createdBy()));
        }
        if (f.from() != null) {
            int from = f.from().getYear() * 12 + f.from().getMonthValue();
            spec = spec.and((root, q, cb) -> cb.greaterThanOrEqualTo(
                    cb.sum(cb.prod(root.<Integer>get("year"), 12), root.<Integer>get("month")), from));
        }
        if (f.to() != null) {
            int to = f.to().getYear() * 12 + f.to().getMonthValue();
            spec = spec.and((root, q, cb) -> cb.lessThanOrEqualTo(
                    cb.sum(cb.prod(root.<Integer>get("year"), 12), root.<Integer>get("month")), to));
        }
        if (f.q() != null && !f.q().isBlank()) {
            String like = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, q, cb) -> cb.like(cb.lower(root.get("facility").<String>get("name")), like));
        }
        return spec;
    }

    /** Returns the requested sort, or newest first. Unknown column names are rejected by the caller. */
    static Sort sort(ActivityFilter f) {
        if (f.sort() == null) {
            return NEWEST_FIRST;
        }
        Sort.Direction dir = "asc".equalsIgnoreCase(f.dir()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        List<Sort.Order> orders = new ArrayList<>();
        SORTABLE.get(f.sort()).forEach(p -> orders.add(new Sort.Order(dir, p)));
        orders.add(Sort.Order.desc("id"));
        return Sort.by(orders);
    }

    static boolean isSortable(String column) {
        return SORTABLE.containsKey(column);
    }
}
