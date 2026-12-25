package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityMediaResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.AttachMediaRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.CreateActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.UpdateActivityRequest;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.shared.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/activities")
@Tag(name = "Activities (provider)")
public class ProviderActivityController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ActivityService activityService;
    private final CurrentPrincipal currentPrincipal;

    public ProviderActivityController(ActivityService activityService, CurrentPrincipal currentPrincipal) {
        this.activityService = activityService;
        this.currentPrincipal = currentPrincipal;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a draft activity for the authenticated provider")
    public ActivityDetailResponse create(@Valid @RequestBody CreateActivityRequest request) {
        return activityService.createDraft(currentPrincipal.providerId(), request);
    }

    @GetMapping
    @Operation(summary = "List the authenticated provider's activities")
    public PageResponse<ActivitySummaryResponse> list(@RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return activityService.listProviderActivities(currentPrincipal.providerId(), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of the provider's own activities")
    public ActivityDetailResponse get(@PathVariable UUID id) {
        return activityService.getForProvider(id, currentPrincipal.providerId());
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update an activity's editable details")
    public ActivityDetailResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateActivityRequest request) {
        return activityService.update(id, currentPrincipal.providerId(), request);
    }

    @PostMapping("/{id}/submit-review")
    @Operation(summary = "Submit an activity for moderation")
    public ActivityDetailResponse submitForReview(@PathVariable UUID id) {
        return activityService.submitForReview(id, currentPrincipal.providerId());
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "Archive an activity")
    public ActivityDetailResponse archive(@PathVariable UUID id) {
        return activityService.archive(id, currentPrincipal.providerId(), currentPrincipal.subject());
    }

    @PostMapping("/{id}/media")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Attach an uploaded media object (by object key) to an activity")
    public ActivityMediaResponse attachMedia(@PathVariable UUID id, @Valid @RequestBody AttachMediaRequest request) {
        return activityService.attachMedia(id, currentPrincipal.providerId(), request);
    }
}
