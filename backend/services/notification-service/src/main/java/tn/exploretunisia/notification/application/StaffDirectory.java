package tn.exploretunisia.notification.application;

import java.util.Set;
import java.util.UUID;

public interface StaffDirectory {

    /** @throws EmailSendException when nobody could answer now */
    Set<UUID> membersOf(String role);
}
