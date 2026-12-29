/**
 * Which hotel sent the visitor (ADR-0031). It is known in the browser only: rendered pages stay the same for everyone.
 * - asking: the question is on the page; it counts for this visit
 * - visit: the visitor said no to the cookie; it counts for this visit, and nothing is stored
 * - remembered: the visitor said yes, and a cookie holds the code for seven days
 * - off: the visitor does not want it to count
 */
export interface Visit { code: string; step: 'asking' | 'visit' | 'remembered' | 'off' }

const cookie = '__Host-hotel';
const attributes = 'Secure; SameSite=Lax';
const week = 7 * 24 * 60 * 60;

export const isCode = (code: string | null | undefined): code is string => /^[a-z2-9]{8}$/.test(code ?? '');

export function remembered(): string | null {
  const code = document.cookie.match(new RegExp(`(?:^|; )${cookie}=([^;]*)`))?.[1];
  return isCode(code) ? code : null;
}

/** Only after a yes. */
export function remember(code: string) {
  document.cookie = `${cookie}=${code}; Path=/; Max-Age=${week}; ${attributes}`;
}

export function forget() {
  document.cookie = `${cookie}=; Path=/; Max-Age=0; ${attributes}`;
}

/**
 * @param linked from the link of a hotel: the last one opened counts
 * @param via    the same after a new page load, when the visitor has already answered
 * @param kept   from the cookie
 */
export function arrive(before: Visit | null, linked: string | null, via: string | null, kept: string | null): Visit | null {
  const code = [linked, via].find(isCode);
  if (!code) return before ?? (kept ? { code: kept, step: 'remembered' } : null);
  if (before?.code === code) return before;
  if (kept === code) return { code, step: 'remembered' };
  return { code, step: code === linked ? 'asking' : 'visit' };
}

/** For links that load a new page: without a cookie, the address is all that is left. */
export function carry(path: string, visit: Visit | null): string {
  const [pathname, search] = path.split('?') as [string, string | undefined];
  const params = new URLSearchParams(search);
  params.delete('hotel');
  params.delete('via');
  if (visit?.step === 'asking') params.set('hotel', visit.code);
  if (visit?.step === 'visit') params.set('via', visit.code);
  return params.size > 0 ? `${pathname}?${params}` : pathname;
}
