package tn.exploretunisia.catalog.destination.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationResponse;
import tn.exploretunisia.catalog.destination.application.DestinationQueryService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/destinations")
@Tag(name = "Destinations")
public class DestinationController {

    private final DestinationQueryService destinationQueryService;

    public DestinationController(DestinationQueryService destinationQueryService) {
        this.destinationQueryService = destinationQueryService;
    }

    @GetMapping
    @Operation(summary = "List active destinations")
    public List<DestinationResponse> list() {
        return destinationQueryService.listActive();
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Get a destination by slug")
    public DestinationResponse getBySlug(@PathVariable String slug) {
        return destinationQueryService.getBySlug(slug);
    }
}
