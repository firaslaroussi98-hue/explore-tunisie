package tn.exploretunisia.review.review.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ModerationDecisionRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewResponse;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.review.shared.security.CurrentPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Review Moderation (Admin)")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReviewController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewService reviewService;
    private final CurrentPrincipal currentPrincipal;

    public AdminReviewController(ReviewService reviewService, CurrentPrincipal currentPrincipal) {
        this.reviewService = reviewService;
        this.currentPrincipal = currentPrincipal;
    }

    @GetMapping("/reviews/pending")
    @Operation(summary = "List reviews pending moderation, oldest first")
    public PageResponse<ReviewResponse> listPending(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return reviewService.listPendingReviews(pageable);
    }

    @PostMapping("/reviews/{reviewId}/moderation")
    @Operation(summary = "Moderate a review (approve or reject)")
    public ReviewResponse moderate(
            @PathVariable UUID reviewId,
            @Valid @RequestBody ModerationDecisionRequest request) {
        return reviewService.moderateReview(
                reviewId,
                request.status(),
                currentPrincipal.userId(),
                request.moderatorNotes()
        );
    }
}
