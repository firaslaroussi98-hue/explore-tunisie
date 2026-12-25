package tn.exploretunisia.review.review.domain;

import tn.exploretunisia.commons.error.DomainException;

/**
 * Domain-level review validation and business rule failures.
 */
public class ReviewDomainException extends DomainException {

    public ReviewDomainException(String message) {
        super("REVIEW_RULE_VIOLATION", message);
    }

    public static ReviewDomainException illegalTransition(ReviewModerationStatus from, ReviewModerationStatus to) {
        return new ReviewDomainException("Cannot transition from " + from + " to " + to);
    }

    public static ReviewDomainException invalidRating(int rating) {
        return new ReviewDomainException("Rating must be between 1 and 5, got: " + rating);
    }

    public static ReviewDomainException commentTooLong(int maxLength) {
        return new ReviewDomainException("Comment exceeds maximum length of " + maxLength + " characters");
    }
}
