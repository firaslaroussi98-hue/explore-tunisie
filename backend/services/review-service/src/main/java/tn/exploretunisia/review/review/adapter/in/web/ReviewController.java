package tn.exploretunisia.review.review.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.CreateReviewRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReportReviewRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.PublicReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewSummaryResponse;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.commons.security.CurrentPrincipal;

import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews")
public class ReviewController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewService reviewService;
    private final CurrentPrincipal currentPrincipal;

    public ReviewController(ReviewService reviewService, CurrentPrincipal currentPrincipal) {
        this.reviewService = reviewService;
        this.currentPrincipal = currentPrincipal;
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a review for a completed booking. " +
            "User can only review bookings they own and that are completed.")
    public ReviewResponse create(@Valid @RequestBody CreateReviewRequest request) {
        return reviewService.createReview(
                request.bookingId(),
                currentPrincipal.userId(),
                request.rating(),
                request.comment()
        );
    }

    @GetMapping("/activities/{activityId}/reviews")
    @Operation(summary = "Get approved reviews for an activity (public endpoint)")
    public PageResponse<PublicReviewResponse> listForActivity(
            @PathVariable UUID activityId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return reviewService.getReviewsForActivity(activityId, pageable);
    }

    @GetMapping("/activities/{activityId}/reviews/summary")
    @Operation(summary = "Get review summary (average rating and count) for an activity")
    public ReviewSummaryResponse getSummary(@PathVariable UUID activityId) {
        return reviewService.getReviewSummary(activityId);
    }

    @GetMapping("/bookings/{bookingId}/review")
    @Operation(summary = "Get the review for a specific booking (user's own review only)")
    public Optional<ReviewResponse> getForBooking(@PathVariable UUID bookingId) {
        return reviewService.getReviewForBooking(bookingId, currentPrincipal.userId());
    }

    @GetMapping("/me/reviews")
    @Operation(summary = "List the current user's reviews")
    public PageResponse<ReviewResponse> listMine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return reviewService.listMyReviews(currentPrincipal.userId(), pageable);
    }

    @PostMapping("/reviews/{reviewId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Report a review for inappropriate content")
    public void report(@PathVariable UUID reviewId, @Valid @RequestBody ReportReviewRequest request) {
        reviewService.reportReview(reviewId, currentPrincipal.userId(), request.reason());
    }
}
