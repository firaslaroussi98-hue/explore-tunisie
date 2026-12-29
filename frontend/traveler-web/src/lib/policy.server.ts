/**
 * What a page may load: our own files, and the inline scripts that carry this page's number. An injected script has none.
 * `style-src-attr` is for positions on the sea chart, which are style attributes; it allows no style sheet.
 */
export function contentPolicy(nonce: string, development = process.env.NODE_ENV === 'development'): string {
  const login = new URL(process.env.KEYCLOAK_PUBLIC_URL ?? 'http://localhost:8081').origin;
  return [
    "default-src 'none'",
    // A number switches 'unsafe-inline' off, and the development server adds scripts of its own.
    `script-src 'self' ${development ? "'unsafe-inline' 'unsafe-eval'" : `'nonce-${nonce}'`}`,
    `style-src 'self'${development ? " 'unsafe-inline'" : ''}`,
    "style-src-attr 'unsafe-inline'",
    "font-src 'self'",
    "img-src 'self' data:",
    `connect-src 'self'${development ? ' ws:' : ''}`,
    "worker-src 'self'", // draws the map
    "manifest-src 'self'",
    `form-action 'self' ${login}`,
    "base-uri 'none'",
    "frame-ancestors 'none'",
  ].join('; ');
}
