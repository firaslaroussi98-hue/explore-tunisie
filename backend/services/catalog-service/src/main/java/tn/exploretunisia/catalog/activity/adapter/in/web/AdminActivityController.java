package tn.exploretunisia.catalog.activity.adapter.in.web;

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
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ReasonRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.RejectActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.VersionRequest;
import tn.exploretunisia.catalog.activity.application.ActivityModeration;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/activities")
@Tag(name = "Activities (staff)", description = "Staff decisions about activities (MODERATOR or ADMIN)")
public class AdminActivityController {

    private static final int MAX_PAGE_SIZE = 50;

    private final ActivityModeration moderation;

    public AdminActivityController(ActivityModeration moderation) {
        this.moderation = moderation;
    }

    @GetMapping
    @Operation(summary = "List activities; PENDING_REVIEW is the queue of new versions, oldest first")
    public PageResponse<ActivityWorkSummary> list(@RequestParam(defaultValue = "PENDING_REVIEW") ActivityStatus status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return moderation.list(status, Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get any activity with its public and its open version")
    public ActivityWorkResponse get(@PathVariable UUID id) {
        return moderation.get(id);
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Approve the version that waits; it replaces the public one")
    public ActivityWorkResponse publish(@PathVariable UUID id, @Valid @RequestBody VersionRequest request) {
        return moderation.approve(id, request.version());
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Refuse the version that waits; the public one stays")
    public ActivityWorkResponse reject(@PathVariable UUID id, @Valid @RequestBody RejectActivityRequest request) {
        return moderation.reject(id, request.version(), request.reason());
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Take a published activity offline")
    public ActivityWorkResponse suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return moderation.suspend(id, request.reason());
    }

    @PostMapping("/{id}/reinstate")
    @Operation(summary = "End a suspension; the last approved version is public again")
    public ActivityWorkResponse reinstate(@PathVariable UUID id) {
        return moderation.reinstate(id);
    }
}
