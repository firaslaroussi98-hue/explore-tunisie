import { useRef, type ReactNode } from 'react';
import { csrfToken } from '../api/client';

/** A real form post: the gateway ends its session, then sends the browser to Keycloak to end that one. */
export function SignOut({ children, className }: { children: ReactNode; className?: string }) {
  const token = useRef<HTMLInputElement>(null);
  return (
    <form method="post" action="/logout" onSubmit={() => { if (token.current) token.current.value = csrfToken(); }}>
      <input ref={token} type="hidden" name="_csrf" defaultValue="" />
      <button className={className}>{children}</button>
    </form>
  );
}
