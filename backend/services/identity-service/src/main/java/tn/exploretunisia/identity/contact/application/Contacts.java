package tn.exploretunisia.identity.contact.application;

import java.util.Optional;
import java.util.UUID;

/** How to write to somebody. Keycloak owns the address, so it is asked each time and kept nowhere else. */
public interface Contacts {

    /** @param language fr, ar or en; empty when the person never chose one */
    record Contact(String email, String language) {

        @Override
        public String toString() {
            return "Contact[language=" + language + "]";
        }
    }

    /** @return empty for an account that does not exist, is blocked, or has no verified address */
    Optional<Contact> find(UUID userId);
}
