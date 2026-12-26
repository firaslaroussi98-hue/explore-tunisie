package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.provider.domain.ProviderCopy;

import java.util.ArrayList;
import java.util.List;

/**
 * Query predicates for public activity search. Kept in the persistence adapter so the
 * application layer stays free of JPA/Criteria types.
 */
public final class ActivitySpecifications {

    private ActivitySpecifications() {
    }

    public static Specification<Activity> publicSearch(ActivitySearchFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ActivityStatus.PUBLISHED));
            predicates.add(cb.not(providerSuspended(query, root, cb)));

            if (filter.categoryId() != null) {
                predicates.add(cb.equal(root.get("categoryId"), filter.categoryId()));
            }
            if (filter.destinationId() != null) {
                predicates.add(cb.equal(root.get("destinationId"), filter.destinationId()));
            }
            if (filter.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("priceAmount"), filter.minPrice()));
            }
            if (filter.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("priceAmount"), filter.maxPrice()));
            }
            if (filter.minParticipants() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("maxParticipants"), filter.minParticipants()));
            }
            if (filter.language() != null) {
                predicates.add(languageExists(query, root, cb, filter.language()));
            }
            if (filter.text() != null && !filter.text().isBlank()) {
                String like = "%" + filter.text().toLowerCase(java.util.Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("summary"), "")), like),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("description"), "")), like)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate providerSuspended(jakarta.persistence.criteria.CriteriaQuery<?> query,
                                               Root<Activity> root,
                                               jakarta.persistence.criteria.CriteriaBuilder cb) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<ProviderCopy> provider = subquery.from(ProviderCopy.class);
        subquery.select(cb.literal(1)).where(cb.equal(provider.get("providerId"), root.get("providerId")),
                cb.equal(provider.get("status"), ProviderCopy.SUSPENDED));
        return cb.exists(subquery);
    }

    private static Predicate languageExists(jakarta.persistence.criteria.CriteriaQuery<?> query,
                                            Root<Activity> root,
                                            jakarta.persistence.criteria.CriteriaBuilder cb,
                                            LanguageCode language) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Activity> correlated = subquery.correlate(root);
        Join<Activity, LanguageCode> join = correlated.join("languages");
        subquery.select(cb.literal(1)).where(cb.equal(join, language));
        return cb.exists(subquery);
    }
}
