package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ModerationDecisionRequest;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.shared.security.CurrentPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/activities")
@Tag(name = "Activities (admin)")
public class AdminActivityController {

    private final ActivityService activityService;
    private final CurrentPrincipal currentPrincipal;

    public AdminActivityController(ActivityService activityService, CurrentPrincipal currentPrincipal) {
        this.activityService = activityService;
        this.currentPrincipal = currentPrincipal;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Inspect any activity including internal moderation history")
    public ActivityDetailResponse get(@PathVariable UUID id) {
        return activityService.getForAdmin(id);
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Publish an activity that passed moderation")
    public ActivityDetailResponse publish(@PathVariable UUID id) {
        return activityService.publish(id, currentPrincipal.subject());
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject an activity under review")
    public ActivityDetailResponse reject(@PathVariable UUID id,
                                         @RequestBody(required = false) ModerationDecisionRequest request) {
        return activityService.reject(id, currentPrincipal.subject(), reason(request));
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend a published activity")
    public ActivityDetailResponse suspend(@PathVariable UUID id,
                                          @RequestBody(required = false) ModerationDecisionRequest request) {
        return activityService.suspend(id, currentPrincipal.subject(), reason(request));
    }

    private String reason(ModerationDecisionRequest request) {
        return request == null ? null : request.reason();
    }
}
