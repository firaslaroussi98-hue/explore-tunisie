package tn.exploretunisia.catalog.destination.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.AnnounceDestinationPhotoRequest;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationPhotoResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.UpdateDestinationPhotoRequest;
import tn.exploretunisia.catalog.destination.application.DestinationPhotos;

import java.util.List;
import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/destinations/{destinationId}/photos")
@Tag(name = "Destinations (admin)")
public class AdminDestinationPhotoController {

    private final DestinationPhotos photos;

    public AdminDestinationPhotoController(DestinationPhotos photos) {
        this.photos = photos;
    }

    @GetMapping
    @Operation(summary = "The photos of a destination, in their order; the first one is the cover")
    public List<DestinationPhotoResponse> list(@PathVariable UUID destinationId) {
        return photos.list(destinationId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Announce a photo; the answer says where the browser sends it")
    public PhotoUploadResponse announce(@PathVariable UUID destinationId, @Valid @RequestBody AnnounceDestinationPhotoRequest request) {
        return photos.announce(destinationId, request.contentType(), request.sizeBytes(), request.content());
    }

    @PostMapping("/{photoId}/complete")
    @Operation(summary = "Check the photo that arrived; from then on travelers see it")
    public DestinationPhotoResponse complete(@PathVariable UUID destinationId, @PathVariable UUID photoId) {
        return photos.complete(destinationId, photoId);
    }

    @PutMapping("/{photoId}")
    @Operation(summary = "Change the texts or the order of a photo")
    public DestinationPhotoResponse describe(@PathVariable UUID destinationId, @PathVariable UUID photoId,
                                             @Valid @RequestBody UpdateDestinationPhotoRequest request) {
        return photos.describe(destinationId, photoId, request.version(), request.content());
    }

    @DeleteMapping("/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Take a photo off the site; it stays in the archive")
    public void end(@PathVariable UUID destinationId, @PathVariable UUID photoId) {
        photos.end(destinationId, photoId);
    }
}
