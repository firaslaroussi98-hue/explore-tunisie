package tn.exploretunisia.catalog.archive.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param reason kept for good in the audit log, so it must not name anybody */
public record RestoreRequest(@NotBlank @Size(max = 500) String reason) {
}
