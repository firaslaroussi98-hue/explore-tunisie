# ADR-0008: Payment provider port and development-only sandbox

- **Status:** Replaced by [ADR-0021](0021-payment-attempts.md)
- **Date:** 2026-10-20

## Context

Payment integration is security-critical and provider-specific. We do not have a verified
production provider contract in this repository, and inventing endpoint names, payloads or
signature schemes would create a false sense of correctness. At the same time, booking and
refund flows need an end-to-end development path.

## Decision

- Define a provider-neutral outbound port `PaymentGateway` in
  `payment/application/port/out` with checkout, webhook verification and refund operations.
- Only a verified provider webhook may move a payment to `SUCCEEDED` or `FAILED`. Frontend
  redirects are informational and never trusted.
- Provide `SandboxPaymentGateway`, enabled only with `etx.payment.provider=sandbox`, using
  HMAC-SHA256 (`X-Sandbox-Signature`) over the raw body. It requires a secret of at least
  16 characters and never contacts a real provider.
- Default to `etx.payment.provider=none`: checkout/refund return 503 rather than faking a
  provider.
- Production must either set `none` or add a real adapter after verifying the provider's
  documented API, amount/currency checks, idempotency and webhook signature scheme.

## Consequences

- No invented production integration ships as if it were real.
- Development and tests can exercise the full payment/refund workflow with signatures.
- Adding a real provider is an adapter-only change plus configuration and contract tests.
- Webhooks are idempotent (`provider, event_id` unique), amount/currency checked, and
  state conflicts emit `payment.reconciliation.required.v1`.
