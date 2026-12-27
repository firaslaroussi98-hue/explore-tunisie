package tn.exploretunisia.identity.user.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserDomainException;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** The address of a profile is the one Keycloak verified, never one typed in a request. */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    private UserProfileRepository repository;
    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, new CurrentPrincipal(), Clock.systemUTC());
        lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrationUsesTheVerifiedAddressOfTheToken() {
        signIn("Traveler@Example.test", true);

        assertThat(service.registerCurrentUser("A", "B", "FR").getEmail()).isEqualTo("traveler@example.test");
    }

    @Test
    void anUnverifiedAddressCannotBeRegistered() {
        signIn("someone@example.test", false);

        assertThatThrownBy(() -> service.registerCurrentUser("A", "B", "FR"))
                .isInstanceOfSatisfying(UserDomainException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo("EMAIL_NOT_VERIFIED"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void anUpdateFollowsAnAddressChangedInKeycloak() {
        signIn("new@example.test", true);
        UserProfile profile = UserProfile.create(USER, "old@example.test", "A", "B", "FR", Clock.systemUTC().instant());
        lenient().when(repository.findByKeycloakUserId(USER)).thenReturn(Optional.of(profile));

        assertThat(service.updateCurrentUser("C", null, null).getEmail()).isEqualTo("new@example.test");
    }

    /** Otherwise a closed account could only be found in the archive by an address its owner no longer has. */
    @Test
    void aVisitFollowsAnAddressChangedInKeycloak() {
        signIn("new@example.test", true);
        UserProfile profile = UserProfile.create(USER, "old@example.test", "A", "B", "FR", Clock.systemUTC().instant());
        lenient().when(repository.findByKeycloakUserId(USER)).thenReturn(Optional.of(profile));

        UserProfile seen = service.registerCurrentUser(null, null, null);

        assertThat(seen.getEmail()).isEqualTo("new@example.test");
        assertThat(seen.getFirstName()).isEqualTo("A");
        verify(repository).saveAndFlush(profile);
    }

    @Test
    void anAddressThatAnotherAccountHoldsDoesNotBlockTheVisit() {
        signIn("taken@example.test", true);
        UserProfile profile = UserProfile.create(USER, "old@example.test", "A", "B", "FR", Clock.systemUTC().instant());
        lenient().when(repository.findByKeycloakUserId(USER)).thenReturn(Optional.of(profile));
        lenient().when(repository.existsByEmail("taken@example.test")).thenReturn(true);

        assertThat(service.registerCurrentUser(null, null, null).getEmail()).isEqualTo("old@example.test");
        verify(repository, never()).saveAndFlush(any());
    }

    private static void signIn(String email, boolean verified) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(USER.toString())
                .claim("email", email).claim("email_verified", verified).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
