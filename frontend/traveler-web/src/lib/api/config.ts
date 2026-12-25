const gatewayUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

export const apiConfig = {
  // The browser talks to the API gateway only. Per-service URLs are escape hatches for
  // local debugging and are not part of the deployed frontend configuration.
  catalogApiUrl: import.meta.env.VITE_CATALOG_API_URL ?? gatewayUrl,
  bookingApiUrl: import.meta.env.VITE_BOOKING_API_URL ?? gatewayUrl,
  keycloak: {
    url: import.meta.env.VITE_KEYCLOAK_URL ?? 'http://localhost:8081',
    realm: import.meta.env.VITE_KEYCLOAK_REALM ?? 'explore-tunisia',
    clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID ?? 'explore-tunisia-web',
  },
} as const;
