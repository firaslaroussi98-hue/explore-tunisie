package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

/** @param version the version of the application the staff member read */
public record ApprovalRequest(@NotNull Long version) {
}
