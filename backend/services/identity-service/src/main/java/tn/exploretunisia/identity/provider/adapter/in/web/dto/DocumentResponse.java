package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;

import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(UUID id, DocumentType type, ProviderDocument.Status status, String contentType,
                               long sizeBytes, Instant createdAt) {

    public static DocumentResponse from(ProviderDocument document) {
        return new DocumentResponse(document.getId(), document.getType(), document.getStatus(),
                document.getContentType(), document.getSizeBytes(), document.getCreatedAt());
    }
}
