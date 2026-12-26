package tn.exploretunisia.commons.error;

import java.util.Map;

/**
 * Base class for business-rule violations. Returned to clients as 409 with a stable
 * {@code code} the frontend can translate, unless a service maps a subclass differently.
 */
public abstract class DomainException extends RuntimeException {

    private final String errorCode;

    protected DomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    protected DomainException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    /** Facts the page needs to explain the refusal, such as a new price. Never personal data. */
    public Map<String, Object> facts() {
        return Map.of();
    }

    public String errorCode() {
        return errorCode;
    }
}
