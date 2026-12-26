package tn.exploretunisia.review.review.adapter.in.web.dto;

import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Instant;

/** An answer as its author and the staff see it. */
public record ReplyResponse(String text, ReviewModerationStatus status, Instant createdAt) {

    static ReplyResponse of(Review review) {
        return review.getReplyText() == null ? null
                : new ReplyResponse(review.getReplyText(), review.getReplyStatus(), review.getRepliedAt());
    }
}
