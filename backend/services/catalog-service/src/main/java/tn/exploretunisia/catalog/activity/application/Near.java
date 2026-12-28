package tn.exploretunisia.catalog.activity.application;

/**
 * Around somebody who shared where they are.
 *
 * @param withinKm how far away an activity may begin
 */
public record Near(double latitude, double longitude, int withinKm) {
}
