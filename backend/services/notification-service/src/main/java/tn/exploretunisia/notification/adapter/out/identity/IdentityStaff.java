package tn.exploretunisia.notification.adapter.out.identity;

import org.springframework.stereotype.Component;
import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.StaffDirectory;

import java.util.Set;
import java.util.UUID;

@Component
class IdentityStaff implements StaffDirectory {

    private final IdentityHttp identity;

    IdentityStaff(IdentityHttp identity) {
        this.identity = identity;
    }

    @Override
    public Set<UUID> membersOf(String role) {
        return Set.of(identity.get(UUID[].class, "/internal/staff/{role}", role)
                .orElseThrow(() -> new EmailSendException("identity-service is too old to know the team")));
    }
}
