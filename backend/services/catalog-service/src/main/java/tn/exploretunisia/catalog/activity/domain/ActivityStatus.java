package tn.exploretunisia.catalog.activity.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Activity lifecycle. Transitions are enforced by {@link Activity} so the state
 * machine is expressed in one place rather than scattered across controllers.
 */
public enum ActivityStatus {
    DRAFT,
    PENDING_REVIEW,
    PUBLISHED,
    REJECTED,
    SUSPENDED,
    ARCHIVED;

    private static final java.util.Map<ActivityStatus, Set<ActivityStatus>> ALLOWED = java.util.Map.of(
            DRAFT, EnumSet.of(PENDING_REVIEW, ARCHIVED),
            PENDING_REVIEW, EnumSet.of(PUBLISHED, REJECTED, DRAFT, ARCHIVED),
            PUBLISHED, EnumSet.of(SUSPENDED, ARCHIVED, DRAFT, PENDING_REVIEW),
            REJECTED, EnumSet.of(DRAFT, PENDING_REVIEW, ARCHIVED),
            SUSPENDED, EnumSet.of(PUBLISHED, ARCHIVED, DRAFT),
            ARCHIVED, EnumSet.noneOf(ActivityStatus.class)
    );

    public boolean canTransitionTo(ActivityStatus target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isPubliclyVisible() {
        return this == PUBLISHED;
    }
}
