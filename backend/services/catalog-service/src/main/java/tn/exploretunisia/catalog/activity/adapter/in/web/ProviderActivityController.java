package tn.exploretunisia.catalog.activity.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.AnnouncePhotoRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.SaveActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.VersionRequest;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityPhotoService;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/activities")
@Tag(name = "Activities (provider)")
public class ProviderActivityController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ActivityEditor editor;
    private final ActivityPhotoService photos;

    public ProviderActivityController(ActivityEditor editor, ActivityPhotoService photos) {
        this.editor = editor;
        this.photos = photos;
    }

    @GetMapping
    @Operation(summary = "List my activities, newest first")
    public PageResponse<ActivityWorkSummary> list(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return editor.list(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an activity as a draft")
    public ActivityWorkResponse create(@Valid @RequestBody SaveActivityRequest request) {
        return editor.create(request.toContent());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of my activities with its public and its open version")
    public ActivityWorkResponse get(@PathVariable UUID id) {
        return editor.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Save the open version; what is public does not change")
    public ActivityWorkResponse save(@PathVariable UUID id, @Valid @RequestBody SaveActivityRequest request) {
        return editor.save(id, request.version(), request.toContent());
    }

    @PostMapping("/{id}/submit-review")
    @Operation(summary = "Send the open version to the staff")
    public ActivityWorkResponse submit(@PathVariable UUID id, @Valid @RequestBody VersionRequest request) {
        return editor.submit(id, request.version());
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "Take the open version back from the staff")
    public ActivityWorkResponse withdraw(@PathVariable UUID id, @Valid @RequestBody VersionRequest request) {
        return editor.withdraw(id, request.version());
    }

    @PostMapping("/{id}/discard")
    @Operation(summary = "Drop the open version and keep the public one")
    public ActivityWorkResponse discard(@PathVariable UUID id, @Valid @RequestBody VersionRequest request) {
        return editor.discard(id, request.version());
    }

    @PostMapping("/{id}/archive")
    @Operation(summary = "Take an activity offline for good")
    public ActivityWorkResponse archive(@PathVariable UUID id, @Valid @RequestBody VersionRequest request) {
        return editor.archive(id, request.version());
    }

    @PostMapping("/{id}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Announce a photo and get an upload link valid for five minutes")
    public PhotoUploadResponse announce(@PathVariable UUID id, @Valid @RequestBody AnnouncePhotoRequest request) {
        return photos.announce(id, request.contentType(), request.sizeBytes());
    }

    @PostMapping("/{id}/photos/{photoId}/complete")
    @Operation(summary = "Check an uploaded photo; a saved version may then use it")
    public PhotoResponse complete(@PathVariable UUID id, @PathVariable UUID photoId) {
        return photos.complete(id, photoId);
    }
}
