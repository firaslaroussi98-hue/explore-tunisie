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
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ProviderReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReplyRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewSummaryResponse;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.application.ReviewService;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/reviews")
@Tag(name = "Reviews (provider)")
public class ProviderReviewController {

    private final ReviewService reviewService;
    private final CurrentPrincipal principal;

    public ProviderReviewController(ReviewService reviewService, CurrentPrincipal principal) {
        this.reviewService = reviewService;
        this.principal = principal;
    }

    @GetMapping
    @Operation(summary = "List the published reviews of the caller's activities, newest first")
    public PageResponse<ProviderReviewResponse> list(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return reviewService.listForProvider(ReviewController.page(page, size));
    }

    @PostMapping("/{reviewId}/reply")
    @Operation(summary = "Answer a published review, once. Staff check the answer before it is public")
    public ProviderReviewResponse reply(@PathVariable UUID reviewId, @Valid @RequestBody ReplyRequest request) {
        return reviewService.reply(reviewId, request.text());
    }

    /** @param unanswered published reviews without an answer of mine */
    public record ReviewOverviewResponse(long unanswered, double averageRating, long totalReviews) {
    }

    public record ReviewMonthsResponse(List<ReviewRepository.Month> months) {
    }

    @GetMapping("/overview")
    @Operation(summary = "My rating, and how many reviews wait for my answer")
    public ReviewOverviewResponse overview() {
        ReviewSummaryResponse all = reviewService.getProviderSummary(principal.providerId());
        return new ReviewOverviewResponse(reviewService.countUnanswered(), all.averageRating(), all.totalReviews());
    }

    @GetMapping("/months")
    @Operation(summary = "Ratings by the month of the outing. At most 24 months; those without reviews are left out.")
    public ReviewMonthsResponse months(@RequestParam YearMonth from, @RequestParam YearMonth to) {
        return new ReviewMonthsResponse(reviewService.months(new MonthRange(from, to)));
    }
}
