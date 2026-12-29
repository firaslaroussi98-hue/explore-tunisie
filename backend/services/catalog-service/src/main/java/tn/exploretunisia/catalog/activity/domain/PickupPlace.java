package tn.exploretunisia.catalog.activity.domain;

import java.util.Objects;

/**
 * A place where the provider fetches travelers, included in the price.
 *
 * @param place         as the provider writes it, in one language: the name of a town or of its hotels
 * @param minutesBefore how long before the start
 */
public record PickupPlace(String place, int minutesBefore) {

    public PickupPlace {
        place = Objects.requireNonNull(place, "place").strip();
    }
}
