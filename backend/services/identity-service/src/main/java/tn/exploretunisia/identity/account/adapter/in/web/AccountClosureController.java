package tn.exploretunisia.identity.account.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.account.application.AccountClosing;

import java.time.Instant;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/me/closure")
@Tag(name = "Closing the own account")
public class AccountClosureController {

    /** @param language of the page, for the last email */
    public record CloseAccountRequest(@NotNull @Pattern(regexp = "fr|ar|en") String language) {
    }

    /** @param restorableUntil then the personal details are erased for good */
    public record ClosedResponse(Instant restorableUntil) {
    }

    /**
     * @param obstacles  why it cannot be closed now
     * @param freshLogin whether the person signed in during the last five minutes, which closing needs
     */
    public record ClosureResponse(Set<AccountClosing.Obstacle> obstacles, boolean freshLogin, Instant restorableUntil) {
    }

    private final AccountClosing closing;

    public AccountClosureController(AccountClosing closing) {
        this.closing = closing;
    }

    @GetMapping
    @Operation(summary = "Whether the caller can close the account now")
    public ClosureResponse look() {
        AccountClosing.Outlook outlook = closing.look();
        return new ClosureResponse(outlook.obstacles(), outlook.freshLogin(), outlook.restorableUntil());
    }

    @PostMapping
    @Operation(summary = "Close the caller's account. It is archived, and its personal details are erased when that time is over")
    public ClosedResponse close(@Valid @RequestBody CloseAccountRequest request) {
        return new ClosedResponse(closing.close(request.language()));
    }
}
