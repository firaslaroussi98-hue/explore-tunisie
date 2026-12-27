package tn.exploretunisia.identity.contact.application;

import org.springframework.stereotype.Service;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class ContactLookup {

    /** Whom notification-service may ask for. Never travelers or providers: that would be a list of accounts. */
    public enum StaffRole { ADMIN, FINANCE, MODERATOR, SUPPORT }

    private final Contacts contacts;
    private final UserProfileRepository profiles;
    private final AccountBlocks blocks;

    ContactLookup(Contacts contacts, UserProfileRepository profiles, AccountBlocks blocks) {
        this.contacts = contacts;
        this.profiles = profiles;
        this.blocks = blocks;
    }

    /** @param closed for the message that the account was closed: then the closing is no reason for silence, a block is */
    public Optional<Contacts.Contact> find(UUID userId, boolean closed) {
        boolean closedByThem = closed && blocks.find(userId).filter(block -> block.closed() && !block.blocked()).isPresent();
        return contacts.find(userId, closedByThem).map(contact -> profiles.findByKeycloakUserId(userId).map(UserProfile::getLanguage)
                .map(chosen -> new Contacts.Contact(contact.email(), chosen.toLowerCase())).orElse(contact));
    }

    /** Only the numbers of the accounts. A super administrator is an administrator too. */
    public Set<UUID> staff(StaffRole role) {
        Set<UUID> members = new LinkedHashSet<>(contacts.membersOf(role.name()));
        if (role == StaffRole.ADMIN) {
            members.addAll(contacts.membersOf("SUPER_ADMIN"));
        }
        return members;
    }
}
