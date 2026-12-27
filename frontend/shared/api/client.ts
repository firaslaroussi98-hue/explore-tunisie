/** An RFC 9457 error. `code` is stable; the page chooses the translated text. Some codes come with facts, like a new price. */
export class ApiError extends Error {
  constructor(readonly status: number, readonly code: string, readonly facts: Record<string, unknown> = {}) {
    super(`${status} ${code}`);
    this.name = 'ApiError';
  }
}

/** Set by the server of the public site: who the page is for, so that the gateway counts each visitor alone. */
export const serverHeaders: { current: () => Record<string, string> } = { current: () => ({}) };

export function csrfToken(): string {
  return decodeURIComponent(document.cookie.match(/(?:^|; )__Host-XSRF-TOKEN=([^;]*)/)?.[1] ?? '');
}

/**
 * Calls the gateway: same origin in the browser, GATEWAY_URL during server rendering. Server calls
 * carry no cookie, so a rendered page can never contain someone's personal data.
 */
export async function api<T>(path: string, init: Omit<RequestInit, 'headers'> & { headers?: Record<string, string> } = {}): Promise<T> {
  const onServer = typeof document === 'undefined';
  const base = onServer ? (process.env.GATEWAY_URL ?? 'http://localhost:8080') : '';
  const write = init.method !== undefined && init.method !== 'GET';
  let response: Response;
  try {
    response = await fetch(`${base}/api/v1${path}`, {
      ...init,
      signal: AbortSignal.timeout(onServer ? 4000 : 15000),
      headers: {
        ...init.headers,
        ...(onServer ? serverHeaders.current() : {}),
        Accept: 'application/json',
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...(write && !onServer ? { 'X-XSRF-TOKEN': csrfToken() } : {}),
      },
    });
  } catch {
    throw new ApiError(503, 'UNREACHABLE');
  }
  if (!response.ok) {
    const problem: { code?: string; [fact: string]: unknown } = await response.json().catch(() => ({}));
    throw new ApiError(response.status, problem.code ?? `HTTP_${response.status}`, problem);
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** For loaders: a missing object is a 404 page, anything else a temporary failure. */
export async function loadOrFail<T>(path: string): Promise<T> {
  try {
    return await api<T>(path);
  } catch (error) {
    const missing = error instanceof ApiError && (error.status === 404 || error.status === 400);
    throw new Response(null, { status: missing ? 404 : 503 });
  }
}

/** For secondary content: null means "could not be loaded" and the page says so. */
export async function loadOrNull<T>(path: string): Promise<T | null> {
  return api<T>(path).catch(() => null);
}
