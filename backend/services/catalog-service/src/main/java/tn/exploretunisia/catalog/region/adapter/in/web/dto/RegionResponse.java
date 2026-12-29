package tn.exploretunisia.catalog.region.adapter.in.web.dto;

import tn.exploretunisia.catalog.region.domain.Region;

import java.util.UUID;

public record RegionResponse(
        UUID id,
        String slug,
        String nameEn,
        String nameFr,
        String nameAr,
        String summaryEn,
        String summaryFr,
        String summaryAr
) {
    public static RegionResponse from(Region r) {
        return new RegionResponse(r.getId(), r.getSlug(), r.getNameEn(), r.getNameFr(), r.getNameAr(),
                r.getSummaryEn(), r.getSummaryFr(), r.getSummaryAr());
    }
}
