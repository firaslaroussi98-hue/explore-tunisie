package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import tn.exploretunisia.catalog.destination.domain.Destination;

import java.math.BigDecimal;
import java.util.UUID;

/** @param publishedActivities how many public activities are in it: they stay public when it is hidden */
public record AdminDestinationResponse(
        UUID id,
        String slug,
        String nameFr,
        String nameAr,
        String nameEn,
        String summaryFr,
        String summaryAr,
        String summaryEn,
        String region,
        BigDecimal latitude,
        BigDecimal longitude,
        int sortOrder,
        boolean active,
        long publishedActivities,
        long version
) {
    public static AdminDestinationResponse from(Destination found, long publishedActivities) {
        return new AdminDestinationResponse(found.getId(), found.getSlug(), found.getNameFr(), found.getNameAr(), found.getNameEn(),
                found.getSummaryFr(), found.getSummaryAr(), found.getSummaryEn(),
                found.getRegion(), found.getLatitude(), found.getLongitude(), found.getSortOrder(), found.isActive(), publishedActivities, found.getVersion());
    }
}
