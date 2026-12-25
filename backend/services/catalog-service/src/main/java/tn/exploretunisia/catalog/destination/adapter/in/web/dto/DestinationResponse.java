package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import tn.exploretunisia.catalog.destination.domain.Destination;

import java.math.BigDecimal;
import java.util.UUID;

public record DestinationResponse(
        UUID id,
        String slug,
        String nameEn,
        String nameFr,
        String nameAr,
        String summaryEn,
        String summaryFr,
        String summaryAr,
        String countryCode,
        String region,
        BigDecimal latitude,
        BigDecimal longitude
) {

    public static DestinationResponse from(Destination d) {
        return new DestinationResponse(d.getId(), d.getSlug(), d.getNameEn(), d.getNameFr(), d.getNameAr(),
                d.getSummaryEn(), d.getSummaryFr(), d.getSummaryAr(),
                d.getCountryCode(), d.getRegion(), d.getLatitude(), d.getLongitude());
    }
}
