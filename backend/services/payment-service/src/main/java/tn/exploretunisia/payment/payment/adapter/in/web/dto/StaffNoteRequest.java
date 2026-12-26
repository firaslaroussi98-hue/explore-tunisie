package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What finance found out. It is kept for good, so it must not name anybody. */
public record StaffNoteRequest(@NotBlank @Size(max = 500) String note) {
}
