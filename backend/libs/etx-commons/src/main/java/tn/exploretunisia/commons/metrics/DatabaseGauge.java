package tn.exploretunisia.commons.metrics;

/**
 * A number that is counted in the database each time the measurements are sent, about once a minute.
 *
 * @param sql returns one row with one number, quickly
 */
public record DatabaseGauge(String name, String description, String sql) {
}
