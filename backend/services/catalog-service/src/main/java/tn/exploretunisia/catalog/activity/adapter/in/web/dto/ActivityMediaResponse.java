package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import tn.exploretunisia.catalog.activity.domain.ActivityMedia;
import tn.exploretunisia.catalog.activity.domain.MediaType;
import tn.exploretunisia.catalog.activity.domain.MediaVisibility;

import java.util.UUID;

public record ActivityMediaResponse(
        UUID id,
        String objectKey,
        MediaType mediaType,
        String mimeType,
        Long sizeBytes,
        int sortOrder,
        MediaVisibility visibility
) {

    public static ActivityMediaResponse from(ActivityMedia media) {
        return new ActivityMediaResponse(
                media.getId(), media.getObjectKey(), media.getMediaType(), media.getMimeType(),
                media.getSizeBytes(), media.getSortOrder(), media.getVisibility());
    }
}
