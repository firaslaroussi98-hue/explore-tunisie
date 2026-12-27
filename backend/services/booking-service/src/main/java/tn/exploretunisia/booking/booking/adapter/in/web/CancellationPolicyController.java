package tn.exploretunisia.booking.booking.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CancellationPolicyResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CancellationStep;
import tn.exploretunisia.booking.booking.application.CancellationPolicies;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cancellation-policies")
@Tag(name = "Cancellation rules (public)")
public class CancellationPolicyController {

    private final CancellationPolicies policies;

    public CancellationPolicyController(CancellationPolicies policies) {
        this.policies = policies;
    }

    @GetMapping
    @Operation(summary = "What comes back when a traveler cancels, for new bookings. A booking keeps the rule it was made with.")
    public List<CancellationPolicyResponse> list() {
        return policies.all().entrySet().stream()
                .map(policy -> new CancellationPolicyResponse(policy.getKey(), CancellationStep.of(policy.getValue()))).toList();
    }
}
