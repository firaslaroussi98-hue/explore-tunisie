package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** @param headers the browser must send exactly these with its PUT */
public record PhotoUploadResponse(UUID id, URI url, Map<String, String> headers, Instant expiresAt) {
}
