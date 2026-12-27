package tn.exploretunisia.identity.contact.application;

import java.util.List;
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

    /**
     * @param alsoShut also when the login is disabled
     * @return empty for an account that does not exist, has no verified address, or whose login is disabled
     */
    Optional<Contact> find(UUID userId, boolean alsoShut);

    /** Who has this role in Keycloak, with an open login and a verified address. */
    List<UUID> membersOf(String role);
}
