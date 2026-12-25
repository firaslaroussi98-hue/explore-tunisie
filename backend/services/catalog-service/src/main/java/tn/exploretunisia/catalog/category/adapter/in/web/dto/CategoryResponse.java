package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import tn.exploretunisia.catalog.category.domain.Category;

import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String code,
        String nameEn,
        String nameFr,
        String nameAr,
        int sortOrder
) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getCode(), c.getNameEn(), c.getNameFr(), c.getNameAr(),
                c.getSortOrder());
    }
}
