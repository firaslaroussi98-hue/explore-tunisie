package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.exploretunisia.catalog.activity.domain.MediaType;
import tn.exploretunisia.catalog.activity.domain.MediaVisibility;

public record AttachMediaRequest(
        @NotBlank String objectKey,
        @NotNull MediaType mediaType,
        @NotBlank String mimeType,
        Long sizeBytes,
        Integer sortOrder,
        MediaVisibility visibility
) {
}
