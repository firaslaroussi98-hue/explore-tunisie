package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

/** @param version the one that was on the screen; a decision about anything newer is refused */
public record VersionRequest(@NotNull Long version) {
}
