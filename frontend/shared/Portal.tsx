import { MutationCache, QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Component, useRef, useState, type ReactNode } from 'react';
import { ApiError, csrfToken } from './api/client';
import { useSession } from './useSession';

/** For a screen whose service does not exist yet: it says so instead of showing zeros or fake data. */
export class NotBuiltError extends Error {}

export function notBuilt(): Promise<never> {
  return Promise.reject(new NotBuiltError('This part has no service behind it yet.'));
}

/** Session, role check and error display for the provider and admin portals. */
export function Portal({ roles, children }: { roles: string[]; children: ReactNode }) {
  const [failedAction, setFailedAction] = useState<string>();
  const [queryClient] = useState(() => new QueryClient({
    defaultOptions: {
      queries: {
        refetchOnWindowFocus: false,
        staleTime: 30_000,
        throwOnError: true, // shown by SectionBoundary
        retry: (count, error) => count < 1 && error instanceof ApiError && error.status >= 500,
      },
    },
    mutationCache: new MutationCache({
      onMutate: () => setFailedAction(undefined),
      onError: (error) => setFailedAction(messageFor(error)),
    }),
  }));
  return (
    <QueryClientProvider client={queryClient}>
      {failedAction && (
        <p role="alert" style={{ position: 'fixed', insetBlockEnd: 16, insetInlineEnd: 16, zIndex: 2000, padding: 16, background: '#991b1b', color: '#fff', borderRadius: 6 }}>
          {failedAction}
        </p>
      )}
      <SectionBoundary><RoleGate roles={roles}>{children}</RoleGate></SectionBoundary>
    </QueryClientProvider>
  );
}

/** Only decides what to show. The services check the role and the ownership on every call. */
function RoleGate({ roles, children }: { roles: string[]; children: ReactNode }) {
  const { data: session } = useSession();
  if (!session) return <Message>Loading…</Message>;
  if (!session.authenticated) {
    return <Message>Please sign in to continue. <SignIn /></Message>;
  }
  if (!session.roles.some((role) => roles.includes(role))) {
    return <Message>Your account has no access to this portal. <SignOut /></Message>;
  }
  return children;
}

/** Give it a `key` that changes with the page, so moving on clears the error. */
export class SectionBoundary extends Component<{ children: ReactNode }, { error?: Error }> {
  state: { error?: Error } = {};

  static getDerivedStateFromError(error: Error) {
    return { error };
  }

  render() {
    const { error } = this.state;
    if (!error) return this.props.children;
    return (
      <Message>
        <span role="alert">{messageFor(error)}</span>{' '}
        {error instanceof ApiError && error.status === 401 && <SignIn />}
      </Message>
    );
  }
}

function messageFor(error: Error): string {
  if (error instanceof NotBuiltError) return `Not built yet. ${error.message}`;
  if (!(error instanceof ApiError)) return 'This page has a fault. Please reload it.';
  if (error.status === 401) return 'Your session has ended.';
  if (error.status === 403) return 'You are not allowed to do this.';
  if (error.status === 404) return 'Not found.';
  return `The request failed (${error.code}). Nothing was changed on this page.`;
}

function Message({ children }: { children: ReactNode }) {
  return <div style={{ maxWidth: 560, margin: '15vh auto', padding: 24, fontSize: 18 }}>{children}</div>;
}

function SignIn() {
  return <a href={`/login?returnTo=${encodeURIComponent(window.location.pathname)}`}>Sign in</a>;
}

/** A real form post: the gateway ends its session, then the browser ends the Keycloak one. */
export function SignOut({ className }: { className?: string }) {
  const token = useRef<HTMLInputElement>(null);
  return (
    <form method="post" action="/logout" onSubmit={() => { if (token.current) token.current.value = csrfToken(); }}>
      <input ref={token} type="hidden" name="_csrf" defaultValue="" />
      <button type="submit" className={className}>Sign out</button>
    </form>
  );
}
