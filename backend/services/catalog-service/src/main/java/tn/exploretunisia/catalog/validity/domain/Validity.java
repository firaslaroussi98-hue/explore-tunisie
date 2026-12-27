package tn.exploretunisia.catalog.validity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/** From when until when something counts (ADR-0026). It begins and ends at midnight in Tunisia; without an end it goes on. */
@Embeddable
public class Validity {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    @Column(name = "valid_from", nullable = false)
    private LocalDate from;

    /** The first day on which it no longer counts. */
    @Column(name = "valid_to")
    private LocalDate to;

    protected Validity() {
        // for JPA
    }

    public Validity(LocalDate from, LocalDate to) {
        this.from = Objects.requireNonNull(from);
        this.to = to;
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), TUNIS);
    }

    public boolean isCurrent(LocalDate today) {
        return !from.isAfter(today) && !hasEnded(today);
    }

    public boolean hasEnded(LocalDate today) {
        return to != null && !to.isAfter(today);
    }

    /** As if it had never ended. */
    public Validity withoutEnd() {
        return new Validity(from, null);
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    @Override
    public String toString() {
        return from + ".." + (to == null ? "" : to);
    }
}
