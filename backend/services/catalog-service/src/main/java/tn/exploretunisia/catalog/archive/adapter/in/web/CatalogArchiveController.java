package tn.exploretunisia.catalog.archive.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.archive.adapter.in.web.dto.ArchivedResponse;
import tn.exploretunisia.catalog.archive.adapter.in.web.dto.RestoreRequest;
import tn.exploretunisia.catalog.category.application.CategoryEditor;
import tn.exploretunisia.catalog.destination.application.DestinationEditor;
import tn.exploretunisia.catalog.region.application.RegionEditor;

import java.util.List;
import java.util.UUID;

/** For SUPER_ADMIN, see ServiceSecurityAutoConfiguration. */
@RestController
@RequestMapping("/api/v1/admin/archive")
@Tag(name = "Archive (super administrator)")
public class CatalogArchiveController {

    private final CategoryEditor categories;
    private final DestinationEditor destinations;
    private final RegionEditor regions;

    public CatalogArchiveController(CategoryEditor categories, DestinationEditor destinations, RegionEditor regions) {
        this.categories = categories;
        this.destinations = destinations;
        this.regions = regions;
    }

    @GetMapping("/categories")
    @Operation(summary = "Categories that have ended, the latest first")
    public List<ArchivedResponse> categories() {
        return categories.archive();
    }

    @PostMapping("/categories/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove the end of a category: it counts again")
    public void restoreCategory(@PathVariable UUID id, @Valid @RequestBody RestoreRequest request) {
        categories.restore(id, request.reason().strip());
    }

    @GetMapping("/destinations")
    @Operation(summary = "Destinations that have ended, the latest first")
    public List<ArchivedResponse> destinations() {
        return destinations.archive();
    }

    @PostMapping("/destinations/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove the end of a destination: it counts again")
    public void restoreDestination(@PathVariable UUID id, @Valid @RequestBody RestoreRequest request) {
        destinations.restore(id, request.reason().strip());
    }

    @GetMapping("/regions")
    @Operation(summary = "Regions that have ended, the latest first")
    public List<ArchivedResponse> regions() {
        return regions.archive();
    }

    @PostMapping("/regions/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove the end of a region: it counts again")
    public void restoreRegion(@PathVariable UUID id, @Valid @RequestBody RestoreRequest request) {
        regions.restore(id, request.reason().strip());
    }
}
