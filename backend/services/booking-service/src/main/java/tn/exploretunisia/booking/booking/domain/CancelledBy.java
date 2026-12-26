package tn.exploretunisia.booking.booking.domain;

public enum CancelledBy {
    TRAVELER("cancelled by the traveler"),
    PROVIDER("the provider cancelled the date"),
    SUPPORT("cancelled by the Explore Tunisia team");

    private final String announced;

    CancelledBy(String announced) {
        this.announced = announced;
    }

    /** What other services may know. The words of a person stay in this service. */
    public String announced() {
        return announced;
    }
}
