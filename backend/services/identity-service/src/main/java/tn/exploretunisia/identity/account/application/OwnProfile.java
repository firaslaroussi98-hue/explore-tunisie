package tn.exploretunisia.identity.account.application;

import org.springframework.stereotype.Service;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

/** What people change about themselves. The name belongs to the login server, which shows it, so it goes there first. */
@Service
public class OwnProfile {

    private final UserService users;
    private final Accounts accounts;

    public OwnProfile(UserService users, Accounts accounts) {
        this.users = users;
        this.accounts = accounts;
    }

    /** What is empty stays as it is. */
    public UserProfile change(String firstName, String lastName, String language) {
        UserProfile current = users.getCurrentUser();
        String first = given(firstName);
        String last = given(lastName);
        if (first != null || last != null) {
            accounts.rename(current.getKeycloakUserId(), first, last);
        }
        return users.updateCurrentUser(first, last, language);
    }

    private static String given(String name) {
        return name == null || name.isBlank() ? null : name.strip();
    }
}
