package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.category.domain.Category;

import java.time.LocalDate;
import java.util.UUID;

/** @param publishedActivities how many public activities are in it: they stay public when it ends */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminCategoryResponse(
        UUID id,
        String code,
        String nameFr,
        String nameAr,
        String nameEn,
        int sortOrder,
        LocalDate validFrom,
        LocalDate validTo,
        long publishedActivities,
        long version
) {
    public static AdminCategoryResponse from(Category found, long publishedActivities) {
        return new AdminCategoryResponse(found.getId(), found.getCode(), found.getNameFr(), found.getNameAr(), found.getNameEn(),
                found.getSortOrder(), found.getValidity().getFrom(), found.getValidity().getTo(), publishedActivities, found.getVersion());
    }
}
