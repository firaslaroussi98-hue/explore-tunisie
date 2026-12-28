package tn.exploretunisia.catalog.region.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.AdminRegionResponse;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.CreateRegionRequest;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.UpdateRegionRequest;
import tn.exploretunisia.catalog.region.application.RegionEditor;

import java.util.List;
import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/regions")
@Tag(name = "Regions (admin)")
public class AdminRegionController {

    private final RegionEditor editor;

    public AdminRegionController(RegionEditor editor) {
        this.editor = editor;
    }

    @GetMapping
    @Operation(summary = "All regions that have not ended, also those that begin later")
    public List<AdminRegionResponse> list() {
        return editor.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a region")
    public AdminRegionResponse create(@Valid @RequestBody CreateRegionRequest request) {
        return editor.create(request.slug(), request.content());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change or order a region, and say from when until when it counts")
    public AdminRegionResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateRegionRequest request) {
        return editor.update(id, request.version(), request.content());
    }
}
