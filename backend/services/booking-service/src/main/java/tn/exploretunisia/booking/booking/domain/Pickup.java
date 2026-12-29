package tn.exploretunisia.booking.booking.domain;

/**
 * Where the traveler is fetched, as agreed.
 *
 * @param place         one that the provider offers
 * @param minutesBefore how long before the start
 * @param address       the hotel or street, a personal detail; null once it is erased
 */
public record Pickup(String place, int minutesBefore, String address) {

    /** Never in a log. */
    @Override
    public String toString() {
        return "Pickup[place=%s]".formatted(place);
    }
}
