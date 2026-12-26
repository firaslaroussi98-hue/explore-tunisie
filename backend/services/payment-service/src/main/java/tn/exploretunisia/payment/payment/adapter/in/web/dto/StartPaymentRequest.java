package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** @param language of the page to come back to. The address itself is ours, never the browser's. */
public record StartPaymentRequest(@NotNull @Pattern(regexp = "fr|ar|en") String language) {
}
