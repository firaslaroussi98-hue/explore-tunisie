package tn.exploretunisia.booking.booking.domain;

/** Only the person who books is named; of the others only the number is known (ADR-0020). */
public record Travelers(String contactName, String contactPhone, int adults, int children) {

    public int count() {
        return Math.addExact(adults, children);
    }

    /** Never in a log. */
    @Override
    public String toString() {
        return "Travelers[adults=%d, children=%d]".formatted(adults, children);
    }
}
