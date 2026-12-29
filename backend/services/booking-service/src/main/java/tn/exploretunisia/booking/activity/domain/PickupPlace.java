package tn.exploretunisia.booking.activity.domain;

/** Where the provider fetches travelers, and how long before the start. */
public record PickupPlace(String place, int minutesBefore) {
}
