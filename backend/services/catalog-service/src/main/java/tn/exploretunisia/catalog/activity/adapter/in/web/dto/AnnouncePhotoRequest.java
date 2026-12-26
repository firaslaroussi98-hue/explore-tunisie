package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AnnouncePhotoRequest(@NotBlank String contentType, @NotNull Long sizeBytes) {
}
