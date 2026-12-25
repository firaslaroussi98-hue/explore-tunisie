package tn.exploretunisia.commons.error;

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

    public String errorCode() {
        return errorCode;
    }
}
