package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.Pickup;

import java.time.Duration;
import java.time.Instant;

/** @param address empty once the traveler is erased */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PickupResponse(String place, String address, Instant at) {

    static PickupResponse of(Booking booking) {
        Pickup pickup = booking.getPickup();
        return pickup == null ? null : new PickupResponse(pickup.place(), pickup.address(),
                booking.getSessionStartAt().minus(Duration.ofMinutes(pickup.minutesBefore())));
    }
}
