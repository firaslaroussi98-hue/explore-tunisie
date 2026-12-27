package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AnnounceDestinationPhotoRequest(@NotBlank String contentType, @NotNull Long sizeBytes, @NotNull @Valid DestinationPhotoContent content) {
}
