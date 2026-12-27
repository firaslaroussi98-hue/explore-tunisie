package tn.exploretunisia.review.review.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.LaterPublicationRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ModerationDecisionRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReportDecisionRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.StaffReviewResponse;
import tn.exploretunisia.review.review.application.ReviewModeration;

import java.util.UUID;

/** For MODERATOR and ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/reviews")
@Tag(name = "Review Moderation (staff)")
public class AdminReviewController {

    private final ReviewModeration moderation;

    public AdminReviewController(ReviewModeration moderation) {
        this.moderation = moderation;
    }

    @GetMapping("/pending")
    @Operation(summary = "List reviews pending moderation, oldest first")
    public PageResponse<StaffReviewResponse> listPending(@RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return moderation.listPending(ReviewController.page(page, size));
    }

    @GetMapping("/replies/pending")
    @Operation(summary = "List published reviews whose answer waits for a decision, oldest first")
    public PageResponse<StaffReviewResponse> listPendingReplies(@RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        return moderation.listPendingReplies(ReviewController.page(page, size));
    }

    @GetMapping("/reported")
    @Operation(summary = "List published reviews with reports that wait for a decision")
    public PageResponse<StaffReviewResponse> listReported(@RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return moderation.listReported(ReviewController.page(page, size));
    }

    @GetMapping("/refused")
    @Operation(summary = "List what was refused or removed, the latest decision first")
    public PageResponse<StaffReviewResponse> listRefused(@RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return moderation.listRefused(ReviewController.page(page, size));
    }

    @PostMapping("/{reviewId}/publication")
    @Operation(summary = "Publish a review or an answer that was refused or removed")
    public StaffReviewResponse publishLater(@PathVariable UUID reviewId, @Valid @RequestBody LaterPublicationRequest request) {
        return moderation.publishLater(reviewId, request.target(), request.reason());
    }

    @PostMapping("/{reviewId}/moderation")
    @Operation(summary = "Approve or reject a review that waits for a decision")
    public StaffReviewResponse moderate(@PathVariable UUID reviewId, @Valid @RequestBody ModerationDecisionRequest request) {
        return moderation.moderate(reviewId, request.status(), request.moderatorNotes());
    }

    @PostMapping("/{reviewId}/reply/moderation")
    @Operation(summary = "Approve or reject an answer that waits for a decision")
    public StaffReviewResponse moderateReply(@PathVariable UUID reviewId, @Valid @RequestBody ModerationDecisionRequest request) {
        return moderation.moderateReply(reviewId, request.status(), request.moderatorNotes());
    }

    @PostMapping("/{reviewId}/reports/decision")
    @Operation(summary = "Keep or remove a reported review or answer; closes the reports that were read")
    public StaffReviewResponse decideReports(@PathVariable UUID reviewId, @Valid @RequestBody ReportDecisionRequest request) {
        return moderation.decideReports(reviewId, request.target(), request.reportIds(),
                request.decision() == ReportDecisionRequest.Decision.REMOVE, request.moderatorNotes());
    }
}
