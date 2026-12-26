package tn.exploretunisia.identity.contact.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.identity.contact.application.Contacts;
import tn.exploretunisia.identity.contact.application.Contacts.Contact;

import java.util.UUID;

/** Only for notification-service, whose account has the role CONTACT_READER. The gateway never routes /internal. */
@Hidden
@RestController
class ContactController {

    private final Contacts contacts;

    ContactController(Contacts contacts) {
        this.contacts = contacts;
    }

    @GetMapping("/internal/contacts/{userId}")
    ResponseEntity<Contact> find(@PathVariable UUID userId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(contacts.find(userId).orElseThrow(() -> new ResourceNotFoundException("Contact", userId)));
    }
}
