package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.Pickup;
import tn.exploretunisia.booking.booking.domain.Travelers;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record CreateBookingRequest(
        @NotNull UUID scheduleId,
        @NotNull @Min(1) @Max(100) Integer adults,
        @NotNull @Min(0) @Max(100) Integer children,
        @Schema(description = "The person who books. The provider sees it once the booking is confirmed.")
        @NotBlank @Size(max = 120) String contactName,
        @NotBlank @Pattern(regexp = "\\+?[0-9][0-9 ().-]{6,28}[0-9]") String contactPhone,
        @Schema(description = "The total the traveler saw, in minor units. Another price answers 409 PRICE_CHANGED.")
        @NotNull @Positive Long totalAmount,
        @Schema(description = "The cancellation policy the traveler saw. Another one answers 409 POLICY_CHANGED.")
        @Size(max = 16) String cancellationPolicy,
        @Schema(description = "The numbers of that policy as the traveler saw them. Others answer 409 POLICY_CHANGED.")
        @Size(max = 20) List<@NotNull CancellationStep> cancellationSteps,
        @Schema(description = "The language the traveler reads the site in. Messages about the booking use it.")
        @Pattern(regexp = "fr|ar|en") String language,
        @Schema(description = "Empty when the traveler comes to the meeting point") @Valid PickupRequest pickup,
        @Schema(description = "From the link of a hotel. One that does not work is ignored: the price is the same.")
        @Pattern(regexp = "[a-z2-9]{8}") String partnerCode
) {

    public Travelers travelers() {
        return new Travelers(contactName.strip(), contactPhone.strip(), adults, children);
    }

    public Pickup wantedPickup() {
        return pickup == null ? null : pickup.toPickup();
    }

    public boolean sawTheRuleOf(Booking booking) {
        return Objects.equals(booking.getCancellationPolicy(), cancellationPolicy)
                && (cancellationSteps == null || cancellationSteps.equals(CancellationStep.of(booking.getCancellationTerms())));
    }

    @Override
    public String toString() {
        return "CreateBookingRequest[scheduleId=%s]".formatted(scheduleId);
    }
}
