package tn.exploretunisia.review.review.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Review moderation lifecycle. All reviews start as PENDING and require moderation before
 * appearing publicly. DELETED means archived: it left the site, see {@link EndedBy}.
 */
public enum ReviewModerationStatus {
    PENDING,
    APPROVED,
    REJECTED,
    DELETED;

    private static final Map<ReviewModerationStatus, Set<ReviewModerationStatus>> ALLOWED = Map.of(
            PENDING, EnumSet.of(APPROVED, REJECTED),
            APPROVED, EnumSet.of(REJECTED),
            REJECTED, EnumSet.of(APPROVED)
    );

    /** What staff may decide. See also {@link Review#end} and {@link Review#restore}. */
    public boolean canTransitionTo(ReviewModerationStatus target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isPublic() {
        return this == APPROVED;
    }
}
