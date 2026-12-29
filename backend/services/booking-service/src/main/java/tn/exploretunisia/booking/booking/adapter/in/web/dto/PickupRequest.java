package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.booking.booking.domain.Pickup;

@Schema(description = "One of the places of the activity, as the traveler saw it. Another one, or another time, answers 409 PICKUP_CHANGED.")
public record PickupRequest(
        @NotBlank @Size(max = 120) String place,
        @NotNull @Min(0) @Max(720) Integer minutesBefore,
        @Schema(description = "The hotel or street. The provider sees it once the booking is confirmed.")
        @NotBlank @Size(max = 300) String address
) {

    public Pickup toPickup() {
        return new Pickup(place.strip(), minutesBefore, address.strip());
    }

    @Override
    public String toString() {
        return "PickupRequest[]";
    }
}
