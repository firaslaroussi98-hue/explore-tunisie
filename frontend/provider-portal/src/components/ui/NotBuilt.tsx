import type { ReactNode } from 'react';

/** The screen is drawn but its form does not match the service yet, so nobody should fill it in. */
export function NotBuilt({ children }: { children?: ReactNode }) {
  return (
    <>
      <p role="status" className="mb-6 rounded-lg border border-yellow-300 bg-yellow-50 p-4 text-yellow-900">
        Not built yet. Nothing on this page can be saved.
      </p>
      {children && <div inert className="opacity-60">{children}</div>}
    </>
  );
}
