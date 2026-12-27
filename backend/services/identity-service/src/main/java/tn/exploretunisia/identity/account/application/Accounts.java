package tn.exploretunisia.identity.account.application;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The accounts of the login server, which owns them. */
public interface Accounts {

    /** @param roles only those of this site, with the ones that a staff role includes */
    record Account(UUID id, String email, boolean emailVerified, boolean enabled, Instant createdAt, Set<String> roles) {

        /** Every staff role includes STAFF, see the realm. */
        public boolean isStaff() {
            return roles.contains("STAFF");
        }

        @Override
        public String toString() {
            return "Account[" + id + "]";
        }
    }

    Optional<Account> find(UUID id);

    /** @param email the whole address: nobody can browse the accounts */
    Optional<UUID> findByEmail(String email);

    /** Blocking also ends the open sessions. May be repeated without harm; an account that is gone is left alone. */
    void setEnabled(UUID id, boolean enabled);

    /** @param firstName empty: it stays, and so does the other one */
    void rename(UUID id, String firstName, String lastName);

    /** For good. An account that is gone already is fine. */
    void delete(UUID id);
}
