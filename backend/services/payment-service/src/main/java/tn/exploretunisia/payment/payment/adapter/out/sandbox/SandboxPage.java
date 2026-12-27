package tn.exploretunisia.payment.payment.adapter.out.sandbox;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.payment.adapter.out.sandbox.SandboxPaymentProvider.Outcome;
import tn.exploretunisia.payment.payment.adapter.out.sandbox.SandboxPaymentProvider.RefundOutcome;
import tn.exploretunisia.payment.payment.adapter.out.sandbox.SandboxPaymentProvider.Session;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.springframework.http.HttpStatus.NO_CONTENT;

/** Stands for the page of the payment company. Only developers see it, so it is in English only. */
@Hidden
@RestController
@ConditionalOnProperty(name = "etx.payment.provider", havingValue = "sandbox")
@RequestMapping("/api/v1/payments/sandbox/{reference}")
public class SandboxPage {

    private static final String PAGE = """
            <!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>Payment simulator</title>
            <meta name="viewport" content="width=device-width, initial-scale=1"><style>
            body{font:1rem/1.5 system-ui,sans-serif;max-width:30rem;margin:0 auto;padding:1.5rem;color:#1c2b33}
            .no-money{background:#fff3cd;padding:.75rem;border-radius:.25rem}
            button,select,a{display:block;box-sizing:border-box;width:100%%;min-height:2.75rem;margin:.75rem 0;font:inherit}
            button{background:#0b4f6c;color:#fff;border:0;border-radius:.25rem}button.other{background:#fff;color:#0b4f6c;border:1px solid}
            </style></head><body><main><h1>Payment simulator</h1><p class="no-money">This is not a real payment. No money moves.</p>
            <p>Amount: <strong>%s %s</strong></p>
            <button data-outcome="PAID">Pay</button>
            <button class="other" data-outcome="REFUSED">Card refused</button>
            <button class="other" data-outcome="PAID_TOLD_TWICE">Pay; the message comes twice</button>
            <button class="other" data-outcome="PAID_TOLD_LATE">Pay; the message comes 20 seconds late</button>
            <button class="other" data-outcome="PAID_NEVER_TOLD">Pay; the message never comes</button>
            <label for="refund">If the money must go back</label>
            <select id="refund"><option value="WORKS">the refund works</option><option value="REFUSED">the refund is refused</option>
            <option value="NO_ANSWER">the refund gets no answer</option></select>
            <a id="back" href="%s">Go back without paying</a><p role="alert" id="error"></p></main><script>
            const back = document.getElementById('back').href;
            for (const button of document.querySelectorAll('button')) button.onclick = async () => {
              const token = decodeURIComponent(document.cookie.match(/(?:^|; )__Host-XSRF-TOKEN=([^;]*)/)?.[1] ?? '');
              const query = new URLSearchParams({outcome: button.dataset.outcome, refund: document.getElementById('refund').value});
              const answer = await fetch(location.pathname + '?' + query, {method: 'POST', headers: {'X-XSRF-TOKEN': token}});
              if (answer.ok) location.assign(back); else document.getElementById('error').textContent = 'Failed: ' + answer.status;
            };
            </script></body></html>
            """;

    private final SandboxPaymentProvider sandbox;

    SandboxPage(SandboxPaymentProvider sandbox) {
        this.sandbox = sandbox;
    }

    @GetMapping
    public ResponseEntity<String> page(@PathVariable String reference) {
        Session session = require(reference);
        BigDecimal amount = BigDecimal.valueOf(session.checkout().amount(), 3);
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'")
                .body(PAGE.formatted(amount.toPlainString(), HtmlUtils.htmlEscape(session.checkout().currency()),
                        HtmlUtils.htmlEscape(session.checkout().returnUrl())));
    }

    @PostMapping
    @ResponseStatus(NO_CONTENT)
    public void decide(@PathVariable String reference, @RequestParam Outcome outcome,
                       @RequestParam(defaultValue = "WORKS") RefundOutcome refund) {
        require(reference);
        sandbox.decide(reference, outcome, refund);
    }

    private Session require(String reference) {
        return sandbox.session(reference).orElseThrow(() -> new ResourceNotFoundException("Sandbox payment", reference));
    }
}
