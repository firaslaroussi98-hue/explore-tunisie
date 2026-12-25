package tn.exploretunisia.commons.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Canonical error body returned by every service. Keeping a single shape lets the
 * frontend render errors consistently and keeps API contracts predictable.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        Instant timestamp,
        int status,
        String errorCode,
        String message,
        String path,
        String correlationId,
        List<FieldViolation> errors
) {

    public static ErrorResponse of(int status, String errorCode, String message, String path, String correlationId) {
        return new ErrorResponse(Instant.now(), status, errorCode, message, path, correlationId, null);
    }

    public static ErrorResponse of(int status, String errorCode, String message, String path,
                                   String correlationId, List<FieldViolation> errors) {
        return new ErrorResponse(Instant.now(), status, errorCode, message, path, correlationId, errors);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FieldViolation(String field, String message) {
    }
}
