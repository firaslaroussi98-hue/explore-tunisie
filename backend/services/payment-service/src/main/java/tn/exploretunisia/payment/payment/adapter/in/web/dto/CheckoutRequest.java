package tn.exploretunisia.payment.payment.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        @Size(max = 1024, message = "Return URL must be at most 1024 characters")
        String returnUrl
) {
}
