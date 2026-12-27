package tn.exploretunisia.review.review.application.event;

public final class ReviewEventTypes {
    /** All events of a review, in order. */
    public static final String TOPIC = "review.review.v1";

    public static final String REVIEW_SUBMITTED = "review.submitted.v1";
    public static final String REVIEW_APPROVED = "review.approved.v1";
    public static final String REVIEW_REJECTED = "review.rejected.v1";
    public static final String REVIEW_DELETED = "review.deleted.v1";

    /** Back from the archive, with the status it had. */
    public static final String REVIEW_RESTORED = "review.restored.v1";

    private ReviewEventTypes() {
    }
}
