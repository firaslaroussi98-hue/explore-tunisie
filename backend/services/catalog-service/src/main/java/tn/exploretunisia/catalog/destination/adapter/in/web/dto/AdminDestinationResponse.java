package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.destination.domain.Destination;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** @param publishedActivities how many public activities are in it: they stay public when it ends */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminDestinationResponse(
        UUID id,
        String slug,
        String nameFr,
        String nameAr,
        String nameEn,
        String summaryFr,
        String summaryAr,
        String summaryEn,
        String governorate,
        UUID regionId,
        BigDecimal latitude,
        BigDecimal longitude,
        int sortOrder,
        LocalDate validFrom,
        LocalDate validTo,
        long publishedActivities,
        long version
) {
    public static AdminDestinationResponse from(Destination found, long publishedActivities) {
        return new AdminDestinationResponse(found.getId(), found.getSlug(), found.getNameFr(), found.getNameAr(), found.getNameEn(),
                found.getSummaryFr(), found.getSummaryAr(), found.getSummaryEn(),
                found.getGovernorate(), found.getRegionId(), found.getLatitude(), found.getLongitude(), found.getSortOrder(), found.getValidity().getFrom(), found.getValidity().getTo(), publishedActivities, found.getVersion());
    }
}
