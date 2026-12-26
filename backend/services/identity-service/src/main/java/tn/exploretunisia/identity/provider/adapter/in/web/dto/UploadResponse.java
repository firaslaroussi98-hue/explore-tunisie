package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.application.ProviderDocumentService.AnnouncedUpload;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

/** Send the file with PUT to {@code url} with exactly these headers, then call "complete". */
public record UploadResponse(DocumentResponse document, URI url, Map<String, String> headers, Instant expiresAt) {

    public static UploadResponse from(AnnouncedUpload upload) {
        return new UploadResponse(DocumentResponse.from(upload.document()), upload.upload().url(),
                upload.upload().headers(), upload.expiresAt());
    }
}
