import { useQuery } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { notBuilt, Portal } from './Portal';

function answer(session: object) {
  vi.stubGlobal('fetch', vi.fn().mockImplementation(async () => new Response(JSON.stringify(session))));
}

afterEach(() => vi.unstubAllGlobals());

describe('portal access', () => {
  it('asks an anonymous visitor to sign in', async () => {
    answer({ authenticated: false, name: null, roles: [] });
    render(<Portal roles={['ADMIN', 'MODERATOR']}><p>staff only</p></Portal>);
    expect(await screen.findByRole('link', { name: 'Sign in' })).toHaveAttribute('href', expect.stringContaining('/login?returnTo='));
    expect(screen.queryByText('staff only')).toBeNull();
  });

  it('shows nothing to an account without the role', async () => {
    answer({ authenticated: true, name: 'T', roles: ['TRAVELER'] });
    render(<Portal roles={['ADMIN', 'MODERATOR']}><p>staff only</p></Portal>);
    expect(await screen.findByText(/no access/)).toBeVisible();
    expect(screen.queryByText('staff only')).toBeNull();
  });

  it('says when a section is not built instead of showing empty data', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
    answer({ authenticated: true, name: 'A', roles: ['ADMIN'] });
    function Section() {
      const { data } = useQuery({ queryKey: ['x'], queryFn: notBuilt });
      return <p>total: {data ?? 0}</p>;
    }
    render(<Portal roles={['ADMIN', 'MODERATOR']}><Section /></Portal>);
    expect(await screen.findByRole('alert')).toHaveTextContent('Not built yet');
  });
});
