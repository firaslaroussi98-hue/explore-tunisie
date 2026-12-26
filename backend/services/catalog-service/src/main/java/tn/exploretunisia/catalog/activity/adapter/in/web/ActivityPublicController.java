package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.LocalDate;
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
            @RequestParam(required = false) UUID providerId,
            @RequestParam(required = false) @PositiveOrZero Long minPrice,
            @RequestParam(required = false) @PositiveOrZero Long maxPrice,
            @RequestParam(required = false) @PositiveOrZero Integer minDuration,
            @RequestParam(required = false) @PositiveOrZero Integer maxDuration,
            @RequestParam(required = false) @Positive Integer people,
            @RequestParam(required = false) LanguageCode language,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "A day in Tunisia with a free session") LocalDate date,
            @RequestParam(name = "q", required = false) @Size(max = 100) String text,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (date != null && (date.getYear() < 2000 || date.getYear() > 2100)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The date must be between 2000 and 2100");
        }
        return activityService.searchPublic(new ActivitySearchFilter(categoryId, destinationId, providerId, minPrice,
                        maxPrice, minDuration, maxDuration, people, language, date, text),
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a published activity by id")
    public ActivityDetailResponse getById(@PathVariable UUID id) {
        return activityService.getPublic(id);
    }
}
