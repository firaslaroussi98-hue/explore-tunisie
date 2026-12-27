package tn.exploretunisia.notification.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.notification.adapter.in.web.dto.FailedEmailResponse;
import tn.exploretunisia.notification.application.FailedEmails;
import tn.exploretunisia.notification.domain.Notification;

import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/failed-emails")
@Tag(name = "Failed emails (admin)")
public class FailedEmailController {

    private final FailedEmails emails;

    public FailedEmailController(FailedEmails emails) {
        this.emails = emails;
    }

    @GetMapping
    @Operation(summary = "Emails that could not be sent, newest first")
    public PageResponse<FailedEmailResponse> list(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<Notification> found = emails.list(PageRequest.of(page, size));
        return PageResponse.of(found.getContent().stream().map(FailedEmailResponse::from).toList(), found.getNumber(),
                found.getSize(), found.getTotalElements());
    }

    @PostMapping("/{id}/send-again")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Put a failed email back in the queue")
    public void sendAgain(@PathVariable UUID id) {
        emails.sendAgain(id);
    }
}
