package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.exploretunisia.identity.provider.domain.DocumentType;

public record AnnounceDocumentRequest(@NotNull DocumentType type, @NotBlank String contentType,
                                      @NotNull Long sizeBytes) {
}
