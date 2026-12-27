package tn.exploretunisia.catalog.destination.adapter.in.web;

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
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.AdminDestinationResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.CreateDestinationRequest;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.UpdateDestinationRequest;
import tn.exploretunisia.catalog.destination.application.DestinationEditor;

import java.util.List;
import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/destinations")
@Tag(name = "Destinations (admin)")
public class AdminDestinationController {

    private final DestinationEditor editor;

    public AdminDestinationController(DestinationEditor editor) {
        this.editor = editor;
    }

    @GetMapping
    @Operation(summary = "All destinations that have not ended, also those that begin later")
    public List<AdminDestinationResponse> list() {
        return editor.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a destination")
    public AdminDestinationResponse create(@Valid @RequestBody CreateDestinationRequest request) {
        return editor.create(request.slug(), request.content());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change or order a destination, and say from when until when it counts")
    public AdminDestinationResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateDestinationRequest request) {
        return editor.update(id, request.version(), request.content());
    }
}
