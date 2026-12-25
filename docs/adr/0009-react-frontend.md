# ADR-0009: React frontend with a server-rendered public site

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

The brief names Angular 22, but the existing code is React and the owner decided to keep React.
Public pages must be rendered on the server in three languages.

## Decision

- One npm workspace, `frontend/`, with React 19, Vite 8 and Tailwind CSS 4.
- `traveler-web` uses React Router in framework mode for server rendering.
- `provider-portal` and `admin-portal` stay separate static applications for now. They merge into one
  `backoffice` application when their first real screens are built (milestone 2).
- `shared/` holds the API client, the session check and the types generated from OpenAPI.
- Interface texts use i18next, with one instance per request so languages never mix on the server.

## Consequences

- Every Angular item of the brief is read as its React equivalent.
- Server rendering calls the API without any cookie, so a rendered page can never hold personal data.
  Personal pages load in the browser.
- Portal screens without a service behind them say "Not built yet" instead of showing empty data.
