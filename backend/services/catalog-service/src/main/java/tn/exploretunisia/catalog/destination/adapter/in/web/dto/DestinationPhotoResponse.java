package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.application.PhotoCopies;
import tn.exploretunisia.catalog.destination.domain.DestinationPhoto;

import java.util.UUID;

/** Resized copies, and what the licence asks to show with them. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DestinationPhotoResponse(UUID id, String small, String medium, String large, String altFr, String altAr, String altEn,
                                       String author, String licence, String licenceUrl, String sourceUrl, int sortOrder, long version) {

    public static DestinationPhotoResponse of(DestinationPhoto photo, PhotoCopies.Links links) {
        var credit = photo.getCredit();
        return new DestinationPhotoResponse(photo.getId(), links.small(), links.medium(), links.large(), credit.altFr(), credit.altAr(),
                credit.altEn(), credit.author(), credit.licence(), credit.licenceUrl(), credit.sourceUrl(), photo.getSortOrder(), photo.getVersion());
    }
}
