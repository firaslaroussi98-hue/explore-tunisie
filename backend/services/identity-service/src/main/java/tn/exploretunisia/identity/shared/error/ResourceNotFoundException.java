package tn.exploretunisia.identity.shared.error;

import java.util.UUID;

public class ResourceNotFoundException extends RuntimeException {

    private final String errorCode;

    public ResourceNotFoundException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public static ResourceNotFoundException userNotFound(UUID id) {
        return new ResourceNotFoundException("USER_NOT_FOUND", "User not found: " + id);
    }

    public static ResourceNotFoundException providerNotFound(UUID id) {
        return new ResourceNotFoundException("PROVIDER_NOT_FOUND", "Provider not found: " + id);
    }

    public static ResourceNotFoundException verificationNotFound(UUID id) {
        return new ResourceNotFoundException("VERIFICATION_NOT_FOUND", "Verification not found: " + id);
    }
}
