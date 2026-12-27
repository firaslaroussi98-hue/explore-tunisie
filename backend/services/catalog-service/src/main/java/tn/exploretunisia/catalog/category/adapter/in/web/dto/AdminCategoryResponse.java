package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import tn.exploretunisia.catalog.category.domain.Category;

import java.util.UUID;

/** @param publishedActivities how many public activities are in it: they stay public when it is hidden */
public record AdminCategoryResponse(
        UUID id,
        String code,
        String nameFr,
        String nameAr,
        String nameEn,
        int sortOrder,
        boolean active,
        long publishedActivities,
        long version
) {
    public static AdminCategoryResponse from(Category found, long publishedActivities) {
        return new AdminCategoryResponse(found.getId(), found.getCode(), found.getNameFr(), found.getNameAr(), found.getNameEn(),
                found.getSortOrder(), found.isActive(), publishedActivities, found.getVersion());
    }
}
