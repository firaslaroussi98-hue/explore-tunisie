package tn.exploretunisia.notification.application;

import java.util.Optional;
import java.util.UUID;

/** Asks for the address of a person each time: this service never stores or logs one. */
public interface RecipientContacts {

    /** @param language fr, ar or en; empty when the person never chose one */
    record Contact(String email, String language) {

        @Override
        public String toString() {
            return "Contact[language=" + language + "]";
        }
    }

    /**
     * @param closed also when the person has just closed the account
     * @return empty when this account has no verified address, or no longer exists
     * @throws EmailSendException when nobody could answer now
     */
    Optional<Contact> find(UUID userId, boolean closed);
}
