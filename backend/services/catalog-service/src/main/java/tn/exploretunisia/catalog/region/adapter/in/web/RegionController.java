package tn.exploretunisia.catalog.region.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.RegionResponse;
import tn.exploretunisia.catalog.region.application.RegionQueryService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/regions")
@Tag(name = "Regions")
public class RegionController {

    private final RegionQueryService regionQueryService;

    public RegionController(RegionQueryService regionQueryService) {
        this.regionQueryService = regionQueryService;
    }

    @GetMapping
    @Operation(summary = "List the regions with something to do, in their order")
    public List<RegionResponse> list() {
        return regionQueryService.listActive();
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get a region by slug; one without a public activity is not found")
    public RegionResponse getBySlug(@PathVariable String slug) {
        return regionQueryService.getBySlug(slug);
    }
}
