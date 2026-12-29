package tn.exploretunisia.catalog.activity.domain;

/** The rules of the brief, section 4. They are applied to cancellations from milestone 7. */
public enum CancellationPolicy {
    /** All money back until 24 hours before. */
    FLEXIBLE,
    /** All until 72 hours before, then half until 24 hours. */
    MODERATE,
    /** Half until 7 days before. */
    STRICT,
    /** Only for trips with nights, where beds are reserved: all until 30 days before, then half until 14 days. */
    TRIP
}
