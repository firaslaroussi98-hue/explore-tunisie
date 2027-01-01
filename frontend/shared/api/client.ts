/** An RFC 9457 error. `code` is stable; the page chooses the translated text. Some codes come with facts, like a new price. */
export class ApiError extends Error {
  constructor(readonly status: number, readonly code: string, readonly facts: Record<string, unknown> = {}) {
    super(`${status} ${code}`);
    this.name = 'ApiError';
  }
}

/** Set by the server of the public site, see lib/visitor.server.ts and lib/answers.server.ts there. */
export const siteServer = {
  /** Who the page is for, so that the gateway counts each visitor alone. */
  headers: (): Record<string, string> => ({}),
  /** May give the answer that another visitor got a moment ago. */
  answer: <T>(_path: string, ask: () => Promise<T>): Promise<T> => ask(),
};

export function csrfToken(): string {
  return decodeURIComponent(document.cookie.match(/(?:^|; )__Host-XSRF-TOKEN=([^;]*)/)?.[1] ?? '');
}

/** `wait`: milliseconds in the browser, for the few answers that take longer. */
type Init = Omit<RequestInit, 'headers'> & { headers?: Record<string, string>; wait?: number };

/**
 * Calls the gateway: same origin in the browser, GATEWAY_URL during server rendering. Server calls
 * carry no cookie, so a rendered page can never contain someone's personal data.
 */
export async function api<T>(path: string, init: Init = {}): Promise<T> {
  const onServer = typeof document === 'undefined';
  return onServer && init.method === undefined ? siteServer.answer(path, () => call<T>(path, init, onServer)) : call<T>(path, init, onServer);
}

/** A file that a person downloads, such as a statement. In the browser only. */
export const apiFile = async (path: string): Promise<Blob> => (await ask(path, { headers: { Accept: '*/*' } }, false)).blob();

async function call<T>(path: string, init: Init, onServer: boolean): Promise<T> {
  const text = await (await ask(path, init, onServer)).text();
  return (text ? JSON.parse(text) : undefined) as T;
}

async function ask(path: string, { wait = 15000, ...init }: Init, onServer: boolean): Promise<Response> {
  const base = onServer ? (process.env.GATEWAY_URL ?? 'http://localhost:8080') : '';
  const write = init.method !== undefined && init.method !== 'GET';
  let response: Response;
  try {
    response = await fetch(`${base}/api/v1${path}`, {
      ...init,
      signal: AbortSignal.timeout(onServer ? 4000 : wait),
      headers: {
        Accept: 'application/json',
        ...init.headers,
        ...(onServer ? siteServer.headers() : {}),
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
  return response;
}

/** For loaders: a missing object is a 404 page, anything else a temporary failure. */
export async function loadOrFail<T>(path: string, init?: Init): Promise<T> {
  try {
    return await api<T>(path, init);
  } catch (error) {
    const missing = error instanceof ApiError && (error.status === 404 || error.status === 400);
    throw new Response(null, { status: missing ? 404 : 503 });
  }
}

/** For secondary content: null means "could not be loaded" and the page says so. */
export async function loadOrNull<T>(path: string): Promise<T | null> {
  return api<T>(path).catch(() => null);
}
