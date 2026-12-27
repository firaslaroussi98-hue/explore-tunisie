package tn.exploretunisia.identity.account.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.identity.account.application.AccountArchive;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Instant;
import java.util.UUID;

/** For SUPER_ADMIN, see ServiceSecurityAutoConfiguration. */
@RestController
@RequestMapping("/api/v1/admin/archive/accounts")
@Tag(name = "Archive (super administrator)")
public class AccountArchiveController {

    /** In the body, because addresses of pages and requests end up in logs. */
    public record FindArchivedRequest(@NotBlank @Email @Size(max = 254) String email) {

        @Override
        public String toString() {
            return "FindArchivedRequest[]";
        }
    }

    /** @param reason kept for good in the audit log, so it must not name anybody */
    public record RestoreAccountRequest(@NotBlank @Size(max = 500) String reason) {
    }

    /**
     * @param email           empty once it is erased, like the names
     * @param restorableUntil empty once it is erased
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ArchivedAccountResponse(UUID id, String email, String firstName, String lastName, Instant validFrom, Instant validTo,
                                          Instant restorableUntil, Instant erasedAt) {

        static ArchivedAccountResponse from(AccountArchive.Archived archived) {
            UserProfile user = archived.user();
            return new ArchivedAccountResponse(user.getKeycloakUserId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                    user.getValidFrom(), user.getValidTo(), archived.restorableUntil(), user.getErasedAt());
        }
    }

    private final AccountArchive archive;

    public AccountArchiveController(AccountArchive archive) {
        this.archive = archive;
    }

    @GetMapping
    @Operation(summary = "Closed accounts, the latest first")
    public ResponseEntity<PageResponse<ArchivedAccountResponse>> list(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<AccountArchive.Archived> found = archive.list(PageRequest.of(page, size));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(PageResponse.of(
                found.map(ArchivedAccountResponse::from).getContent(), page, size, found.getTotalElements()));
    }

    @PostMapping("/find")
    @Operation(summary = "Find a closed account by its whole email address")
    public ResponseEntity<ArchivedAccountResponse> find(@Valid @RequestBody FindArchivedRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ArchivedAccountResponse.from(archive.find(request.email().strip())));
    }

    @PostMapping("/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove the end of an account: the person can sign in again and their reviews come back")
    public void restore(@PathVariable UUID id, @Valid @RequestBody RestoreAccountRequest request) {
        archive.restore(id, request.reason().strip());
    }
}
