package tn.exploretunisia.review.review.domain;

import tn.exploretunisia.commons.error.DomainException;

/**
 * Domain-level review validation and business rule failures.
 */
public class ReviewDomainException extends DomainException {

    public ReviewDomainException(String message) {
        this("REVIEW_RULE_VIOLATION", message);
    }

    private ReviewDomainException(String code, String message) {
        super(code, message);
    }

    public static ReviewDomainException illegalTransition(ReviewModerationStatus from, ReviewModerationStatus to) {
        return new ReviewDomainException("REVIEW_STATE_CONFLICT", "Cannot transition from " + from + " to " + to);
    }

    public static ReviewDomainException invalidRating(int rating) {
        return new ReviewDomainException("Rating must be between 1 and 5, got: " + rating);
    }

    public static ReviewDomainException commentTooLong(int maxLength) {
        return new ReviewDomainException("Comment exceeds maximum length of " + maxLength + " characters");
    }

    public static ReviewDomainException alreadyExists() {
        return new ReviewDomainException("REVIEW_ALREADY_EXISTS", "This booking was already reviewed");
    }

    public static ReviewDomainException windowClosed() {
        return new ReviewDomainException("REVIEW_WINDOW_CLOSED", "The time to review this booking is over");
    }

    public static ReviewDomainException ownActivity() {
        return new ReviewDomainException("REVIEW_OWN_ACTIVITY", "Providers cannot review their own activity");
    }

    public static ReviewDomainException ownDecision() {
        return new ReviewDomainException("REVIEW_OWN_DECISION",
                "Another staff member must decide about your own review or activity");
    }

    public static ReviewDomainException alreadyAnswered() {
        return new ReviewDomainException("REVIEW_ALREADY_ANSWERED", "This review already has an answer");
    }

    public static ReviewDomainException nothingReported() {
        return new ReviewDomainException("REVIEW_NOTHING_REPORTED", "No report waits for a decision");
    }
}
