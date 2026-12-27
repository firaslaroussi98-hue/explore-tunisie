package tn.exploretunisia.identity.user.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.account.application.OwnProfile;
import tn.exploretunisia.identity.user.adapter.in.web.dto.RegisterUserRequest;
import tn.exploretunisia.identity.user.adapter.in.web.dto.UpdateUserRequest;
import tn.exploretunisia.identity.user.adapter.in.web.dto.UserProfileResponse;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Users", description = "Application profile management for the authenticated identity")
public class UserController {

    private final UserService userService;
    private final OwnProfile ownProfile;

    public UserController(UserService userService, OwnProfile ownProfile) {
        this.userService = userService;
        this.ownProfile = ownProfile;
    }

    @PostMapping("/users/register")
    @Operation(summary = "Create the application profile for the authenticated identity",
            description = "Idempotent: calling it again for the same Keycloak subject returns the existing profile.")
    public ResponseEntity<UserProfileResponse> register(@Valid @RequestBody RegisterUserRequest request) {
        UserProfile profile = userService.registerCurrentUser(
                request.firstName(),
                request.lastName(),
                request.language()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(UserProfileResponse.from(profile));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the profile of the authenticated user")
    public ResponseEntity<UserProfileResponse> getCurrentUser() {
        return ResponseEntity.ok(UserProfileResponse.from(userService.getCurrentUser()));
    }

    @PatchMapping("/me")
    @Operation(summary = "Update the profile of the authenticated user")
    public ResponseEntity<UserProfileResponse> updateCurrentUser(@Valid @RequestBody UpdateUserRequest request) {
        UserProfile profile = ownProfile.change(
                request.firstName(),
                request.lastName(),
                request.language()
        );
        return ResponseEntity.ok(UserProfileResponse.from(profile));
    }
}
