package tn.exploretunisia.catalog.activity.application;

import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.math.BigDecimal;
import java.util.UUID;

public record ActivitySearchFilter(
        UUID categoryId,
        UUID destinationId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer minParticipants,
        LanguageCode language,
        String text
) {
}
