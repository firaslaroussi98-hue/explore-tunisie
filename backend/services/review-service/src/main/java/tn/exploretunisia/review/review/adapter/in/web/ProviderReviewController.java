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
import tn.exploretunisia.review.review.adapter.in.web.dto.ProviderReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReplyRequest;
import tn.exploretunisia.review.review.application.ReviewService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/reviews")
@Tag(name = "Reviews (provider)")
public class ProviderReviewController {

    private final ReviewService reviewService;

    public ProviderReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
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
}
