package tn.exploretunisia.identity.account.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.account.adapter.in.web.dto.AccountResponse;
import tn.exploretunisia.identity.account.application.AccountService;
import tn.exploretunisia.identity.account.application.AccountService.Found;

import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Users (admin)")
public class AdminUserController {

    /** In the body, because addresses of pages and requests end up in logs. */
    public record FindUserRequest(@NotBlank @Email @Size(max = 254) String email) {

        @Override
        public String toString() {
            return "FindUserRequest[]";
        }
    }

    /** @param reason for the audit log */
    public record BlockRequest(@NotBlank @Size(max = 500) String reason) {
    }

    public record FoundUserResponse(UUID id) {
    }

    private final AccountService accounts;

    public AdminUserController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/find")
    @Operation(summary = "Find an account by its whole email address")
    public FoundUserResponse find(@Valid @RequestBody FindUserRequest request) {
        return new FoundUserResponse(accounts.findByEmail(request.email().strip()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One account with its roles")
    public ResponseEntity<AccountResponse> get(@PathVariable UUID id) {
        return answer(accounts.get(id));
    }

    @PostMapping("/{id}/block")
    @Operation(summary = "Block an account that is not of the staff, and end its sessions; its bookings stay")
    public ResponseEntity<AccountResponse> block(@PathVariable UUID id, @Valid @RequestBody BlockRequest request) {
        return answer(accounts.block(id, request.reason().strip()));
    }

    @PostMapping("/{id}/unblock")
    @Operation(summary = "Let a blocked account sign in again")
    public ResponseEntity<AccountResponse> unblock(@PathVariable UUID id, @Valid @RequestBody BlockRequest request) {
        return answer(accounts.unblock(id, request.reason().strip()));
    }

    private static ResponseEntity<AccountResponse> answer(Found found) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AccountResponse.from(found));
    }
}
