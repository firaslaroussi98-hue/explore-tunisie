package tn.exploretunisia.identity.user.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.util.UUID;

public class UserDomainException extends DomainException {

    private UserDomainException(String errorCode, String message) {
        super(errorCode, message);
    }

    public static UserDomainException userAlreadyExists(UUID keycloakUserId) {
        return new UserDomainException("USER_ALREADY_EXISTS",
                "User with Keycloak ID " + keycloakUserId + " already exists");
    }

    public static UserDomainException emailNotVerified() {
        return new UserDomainException("EMAIL_NOT_VERIFIED", "Verify your email address first");
    }

    public static UserDomainException emailConflict(String email) {
        return new UserDomainException("EMAIL_CONFLICT", "Email is already in use");
    }
}
