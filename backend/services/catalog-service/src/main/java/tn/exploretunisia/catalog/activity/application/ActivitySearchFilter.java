package tn.exploretunisia.catalog.activity.application;

import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.util.UUID;

public record ActivitySearchFilter(
        UUID categoryId,
        UUID destinationId,
        Long minPrice,
        Long maxPrice,
        Integer minParticipants,
        LanguageCode language,
        String text
) {
}
