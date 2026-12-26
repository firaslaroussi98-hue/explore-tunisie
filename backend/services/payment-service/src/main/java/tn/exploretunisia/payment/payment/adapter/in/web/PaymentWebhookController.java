package tn.exploretunisia.payment.payment.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.exploretunisia.payment.payment.application.AttemptService;

import java.io.IOException;
import java.util.Map;

/** Messages of the payment company. Anybody can call this address, so nothing is stored before the signature is checked. */
@RestController
@RequestMapping("/api/v1/webhooks/payments")
public class PaymentWebhookController {

    private static final int LARGEST = 64 * 1024;

    private final AttemptService attempts;

    public PaymentWebhookController(AttemptService attempts) {
        this.attempts = attempts;
    }

    @PostMapping("/{provider}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(@PathVariable String provider, @RequestHeader Map<String, String> headers, HttpServletRequest request)
            throws IOException {
        byte[] body = request.getInputStream().readNBytes(LARGEST + 1);
        if (body.length > LARGEST) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        }
        attempts.receive(provider, body, headers);
    }
}
