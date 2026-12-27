package tn.exploretunisia.review.review.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.BookingReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.CreateReviewRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.MyReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.PublicReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReportReviewRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewSummaryResponse;
import tn.exploretunisia.review.review.application.ReviewService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews")
public class ReviewController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a review for a completed booking of the caller, within 30 days")
    public MyReviewResponse create(@Valid @RequestBody CreateReviewRequest request) {
        return reviewService.createReview(request.bookingId(), request.rating(), request.comment());
    }

    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Take the caller's review off the site. It stays in the archive for a while, see etx.archive.keep-for")
    public void delete(@PathVariable UUID reviewId) {
        reviewService.deleteReview(reviewId);
    }

    @GetMapping("/activities/{activityId}/reviews")
    @Operation(summary = "Get approved reviews for an activity (public endpoint)")
    public PageResponse<PublicReviewResponse> listForActivity(@PathVariable UUID activityId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        return reviewService.getReviewsForActivity(activityId, page(page, size));
    }

    @GetMapping("/activities/{activityId}/reviews/summary")
    @Operation(summary = "Get review summary (average rating and count) for an activity")
    public ReviewSummaryResponse activitySummary(@PathVariable UUID activityId) {
        return reviewService.getActivitySummary(activityId);
    }

    @GetMapping("/providers/{providerId}/reviews")
    @Operation(summary = "Get approved reviews for all activities of a provider (public endpoint)")
    public PageResponse<PublicReviewResponse> listForProvider(@PathVariable UUID providerId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        return reviewService.getReviewsForProvider(providerId, page(page, size));
    }

    @GetMapping("/providers/{providerId}/reviews/summary")
    @Operation(summary = "Get review summary (average rating and count) for a provider")
    public ReviewSummaryResponse providerSummary(@PathVariable UUID providerId) {
        return reviewService.getProviderSummary(providerId);
    }

    @GetMapping("/bookings/{bookingId}/review")
    @Operation(summary = "Whether the caller can review a completed booking, and what they wrote")
    public BookingReviewResponse getForBooking(@PathVariable UUID bookingId) {
        return reviewService.getReviewForBooking(bookingId);
    }

    @GetMapping("/me/reviews")
    @Operation(summary = "List the current user's reviews")
    public PageResponse<MyReviewResponse> listMine(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return reviewService.listMyReviews(page(page, size));
    }

    @PostMapping("/reviews/{reviewId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Report a published review or its answer")
    public void report(@PathVariable UUID reviewId, @Valid @RequestBody ReportReviewRequest request) {
        reviewService.reportReview(reviewId, request.target(), request.reason());
    }

    static Pageable page(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }
}
