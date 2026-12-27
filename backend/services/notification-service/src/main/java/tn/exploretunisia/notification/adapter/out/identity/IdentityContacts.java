package tn.exploretunisia.notification.adapter.out.identity;

import org.springframework.stereotype.Component;
import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.RecipientContacts;

import java.util.Optional;
import java.util.UUID;

@Component
class IdentityContacts implements RecipientContacts {

    private final IdentityHttp identity;

    IdentityContacts(IdentityHttp identity) {
        this.identity = identity;
    }

    @Override
    public Optional<Contact> find(UUID userId, boolean closed) {
        Optional<Contact> contact = identity.get(Contact.class, "/internal/contacts/{id}?closed={closed}", userId, closed);
        if (contact.isPresent() && contact.get().email() == null) {
            throw new EmailSendException("identity-service gave no address");
        }
        return contact;
    }
}
