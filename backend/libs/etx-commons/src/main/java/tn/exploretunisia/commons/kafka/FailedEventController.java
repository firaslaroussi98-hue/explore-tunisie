package tn.exploretunisia.commons.kafka;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

/** For ADMIN only, see ServiceSecurityAutoConfiguration. Each service answers for itself. */
@RestController
@RequestMapping("/api/v1/admin/failed-events/${spring.application.name}")
@Tag(name = "Failed events (admin)")
public class FailedEventController {

    public record GiveUpRequest(@NotBlank @Size(max = 500) String reason) {
    }

    private final FailedEvents events;

    public FailedEventController(FailedEvents events) {
        this.events = events;
    }

    @GetMapping
    @Operation(summary = "Events that this service could not handle, oldest first")
    public PageResponse<FailedEvents.FailedEvent> waiting(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return events.waiting(page, size);
    }

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Handle the event again, in this service only")
    public void tryAgain(@PathVariable UUID id) {
        events.tryAgain(id);
    }

    @PostMapping("/{id}/give-up")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Close an event that can never be handled")
    public void giveUp(@PathVariable UUID id, @Valid @RequestBody GiveUpRequest request) {
        events.giveUp(id, request.reason().strip());
    }
}
