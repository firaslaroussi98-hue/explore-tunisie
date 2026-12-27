package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.ReportTarget;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.review.domain.ReviewReport;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * For moderators. Who wrote or reported it is not needed to decide, so it is not here.
 *
 * @param notes      what a colleague wrote about the last decision
 * @param replyNotes the same, about the answer
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StaffReviewResponse(UUID id, UUID activityId, String activityTitle, Integer rating, String comment,
                                  ReviewModerationStatus status, Instant createdAt, ReplyResponse reply, String notes, String replyNotes,
                                  List<Report> reports) {

    public record Report(UUID id, ReportTarget target, String reason, Instant createdAt) {
    }

    /** @param open the reports that wait for a decision */
    public static StaffReviewResponse from(Review review, List<ReviewReport> open) {
        return new StaffReviewResponse(review.getId(), review.getActivityId(), review.getActivityTitle(), review.getRating(),
                review.getComment(), review.getModerationStatus(), review.getCreatedAt(), ReplyResponse.of(review),
                review.getModerationNotes(), review.getReplyNotes(),
                open.stream().map(report -> new Report(report.getId(), report.getTarget(), report.getReason(), report.getCreatedAt())).toList());
    }
}
