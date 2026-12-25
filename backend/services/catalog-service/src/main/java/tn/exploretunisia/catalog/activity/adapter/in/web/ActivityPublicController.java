package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.commons.web.PageResponse;

import java.math.BigDecimal;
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
    @Operation(summary = "Search published activities")
    public PageResponse<ActivitySummaryResponse> search(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID destinationId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minParticipants,
            @RequestParam(required = false) LanguageCode language,
            @RequestParam(name = "q", required = false) String text,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "publishedAt"));
        ActivitySearchFilter filter = new ActivitySearchFilter(categoryId, destinationId, minPrice, maxPrice,
                minParticipants, language, text);
        return activityService.searchPublic(filter, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a published activity by id")
    public ActivityDetailResponse getById(@PathVariable UUID id) {
        return activityService.getPublic(id);
    }
}
