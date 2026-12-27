package tn.exploretunisia.review.review.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ArchivedReviewResponse;
import tn.exploretunisia.review.review.application.ReviewArchive;

import java.util.UUID;

/** For SUPER_ADMIN, see ServiceSecurityAutoConfiguration. */
@RestController
@RequestMapping("/api/v1/admin/archive/reviews")
@Tag(name = "Archive (super administrator)")
public class ReviewArchiveController {

    /** @param reason kept for good in the audit log, so it must not name anybody */
    public record RestoreReviewRequest(@NotBlank @Size(max = 500) String reason) {
    }

    private final ReviewArchive archive;

    public ReviewArchiveController(ReviewArchive archive) {
        this.archive = archive;
    }

    @GetMapping
    @Operation(summary = "Reviews that left the site, the latest first")
    public ResponseEntity<PageResponse<ArchivedReviewResponse>> list(@RequestParam(defaultValue = "0") int page,
                                                                     @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(archive.list(ReviewController.page(page, size)));
    }

    @PostMapping("/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Bring a review back as it was")
    public void restore(@PathVariable UUID id, @Valid @RequestBody RestoreReviewRequest request) {
        archive.restore(id, request.reason().strip());
    }
}
