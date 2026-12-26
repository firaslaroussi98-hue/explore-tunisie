package tn.exploretunisia.catalog.rating.domain;

/**
 * @param average with two decimals, from 1 to 5
 * @param count   at least 1: an activity without reviews has no rating
 */
public record Rating(double average, long count) {
}
