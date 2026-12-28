package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityPosition;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySearchRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.VisitorPosition;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/activities")
@Tag(name = "Activities (public)")
public class ActivityPublicController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ActivityService activityService;

    public ActivityPublicController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping
    @Operation(summary = "Search published activities. Around a position, the nearest first")
    public PageResponse<ActivitySummaryResponse> search(@Valid @ParameterObject ActivitySearchRequest request,
                                                        @RequestHeader(name = VisitorPosition.HEADER, required = false)
                                                        @Parameter(schema = @Schema(type = "string", example = "36.85,11.09")) VisitorPosition around,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return activityService.searchPublic(request.around(around), Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    @GetMapping("/positions")
    @Operation(summary = "The same search for a map: where each activity begins")
    public List<ActivityPosition> positions(@Valid @ParameterObject ActivitySearchRequest request,
                                            @RequestHeader(name = VisitorPosition.HEADER, required = false)
                                            @Parameter(schema = @Schema(type = "string", example = "36.85,11.09")) VisitorPosition around) {
        return activityService.positions(request.around(around));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a published activity by id")
    public ActivityDetailResponse getById(@PathVariable UUID id) {
        return activityService.getPublic(id);
    }
}
