package tn.exploretunisia.identity.contact.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.identity.contact.application.ContactLookup;
import tn.exploretunisia.identity.contact.application.ContactLookup.StaffRole;
import tn.exploretunisia.identity.contact.application.Contacts.Contact;

import java.util.Set;
import java.util.UUID;

/** Only for notification-service, whose account has the role CONTACT_READER. The gateway never routes /internal. */
@Hidden
@RestController
class ContactController {

    private final ContactLookup contacts;

    ContactController(ContactLookup contacts) {
        this.contacts = contacts;
    }

    @GetMapping("/internal/contacts/{userId}")
    ResponseEntity<Contact> find(@PathVariable UUID userId, @RequestParam(defaultValue = "false") boolean closed) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(contacts.find(userId, closed).orElseThrow(() -> new ResourceNotFoundException("Contact", userId)));
    }

    /** Whom to tell when something of the team is wrong. */
    @GetMapping("/internal/staff/{role}")
    ResponseEntity<Set<UUID>> staff(@PathVariable StaffRole role) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(contacts.staff(role));
    }
}
