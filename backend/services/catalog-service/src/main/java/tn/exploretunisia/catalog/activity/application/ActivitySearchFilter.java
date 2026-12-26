package tn.exploretunisia.catalog.activity.application;

import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.time.LocalDate;
import java.util.UUID;

/**
 * What a visitor looks for. Null means "does not matter".
 *
 * @param minDuration in minutes
 * @param people      the group must fit, and with a date also find enough free places
 * @param date        a day in Tunisia with a free session
 */
public record ActivitySearchFilter(UUID categoryId, UUID destinationId, UUID providerId, Long minPrice, Long maxPrice,
                                   Integer minDuration, Integer maxDuration, Integer people, LanguageCode language,
                                   LocalDate date, String text) {

    public static final ActivitySearchFilter ALL = ofText(null);

    public static ActivitySearchFilter ofText(String text) {
        return new ActivitySearchFilter(null, null, null, null, null, null, null, null, null, null, text);
    }
}
