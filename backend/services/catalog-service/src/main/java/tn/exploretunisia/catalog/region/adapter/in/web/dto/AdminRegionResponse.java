package tn.exploretunisia.catalog.region.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.region.domain.Region;

import java.time.LocalDate;
import java.util.UUID;

/** @param shown whether travelers see it: it counts today and has a public activity */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminRegionResponse(
        UUID id,
        String slug,
        String nameFr,
        String nameAr,
        String nameEn,
        String summaryFr,
        String summaryAr,
        String summaryEn,
        int sortOrder,
        LocalDate validFrom,
        LocalDate validTo,
        boolean shown,
        long version
) {
    public static AdminRegionResponse from(Region found, boolean shown) {
        return new AdminRegionResponse(found.getId(), found.getSlug(), found.getNameFr(), found.getNameAr(), found.getNameEn(),
                found.getSummaryFr(), found.getSummaryAr(), found.getSummaryEn(), found.getSortOrder(),
                found.getValidity().getFrom(), found.getValidity().getTo(), shown, found.getVersion());
    }
}
