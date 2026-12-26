import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, expect, it, vi } from 'vitest';
import type { ProviderApplication } from '@shared/api/types';
import { routes } from './routes';

const draft: ProviderApplication = {
  id: 'a1', version: 1, status: 'DRAFT', offersSeaActivities: false, requiredDocuments: ['IDENTITY', 'BUSINESS_REGISTRATION'],
  provider: { id: 'p1', businessName: 'Djerba Kayak', contactEmail: 'a@example.test', status: 'APPLICANT' },
  documents: [{ id: 'd1', type: 'IDENTITY', status: 'READY', sizeBytes: 2000, createdAt: '2026-12-25T10:00:00Z' }],
};
const requests: string[] = [];
const bodies: unknown[] = [];

/** Answers by "METHOD path"; anything else is a 404, as the gateway would say. */
function open(path: string, roles: string[], answers: Record<string, unknown> = {}) {
  requests.length = 0;
  bodies.length = 0;
  const queries = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  vi.stubGlobal('fetch', vi.fn((url: string, init: RequestInit = {}) => {
    const request = `${init.method ?? 'GET'} ${url.replace(/^\/api\/v1/, '').replace(/\?.*/, '')}`;
    requests.push(request);
    if (init.body) bodies.push(init.body);
    const all: Record<string, unknown> = { 'GET /session': { authenticated: true, name: 'Amel', roles }, ...answers };
    return Promise.resolve(request in all
      ? new Response(JSON.stringify(all[request]), { status: 200 })
      : new Response(JSON.stringify({ code: 'NOT_FOUND' }), { status: 404 }));
  }));
  render(
    <QueryClientProvider client={queries}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </QueryClientProvider>,
  );
  return queries;
}
afterEach(() => { cleanup(); vi.unstubAllGlobals(); });

it('asks a newcomer only for the business first', async () => {
  open('/en', []);
  expect(await screen.findByLabelText('Business name')).toBeVisible();
  expect(screen.queryByRole('heading', { name: 'Documents' })).toBeNull();
});

it('cannot be sent while a document is missing', async () => {
  open('/en/application', [], { 'GET /me/provider-application': draft });
  expect(await screen.findByText('Documents still needed: Proof of business registration')).toBeVisible();
  expect(screen.getByRole('button', { name: 'Send the application' })).toBeDisabled();
});

it('refuses a wrong file before anything is sent', async () => {
  open('/en/application', [], { 'GET /me/provider-application': draft });
  const input = await screen.findByLabelText('Choose a file Identity document');
  fireEvent.change(input, { target: { files: [new File(['<html>'], 'page.html', { type: 'text/html' })] } });
  expect(await screen.findByRole('alert')).toHaveTextContent('This file is not accepted');
  expect(requests.filter((request) => request.startsWith('POST'))).toEqual([]);
});

it('removes the announced document when the storage refuses the file', async () => {
  open('/en/application', [], {
    'GET /me/provider-application': draft,
    'POST /me/provider-application/documents': { document: { id: 'd2' }, url: 'https://storage.test/x', headers: {} },
  });
  const input = await screen.findByLabelText('Choose a file Identity document');
  fireEvent.change(input, { target: { files: [new File(['%PDF-'], 'id.pdf', { type: 'application/pdf' })] } });
  expect(await screen.findByRole('alert')).toHaveTextContent('could not be sent');
  await waitFor(() => expect(requests).toContain('DELETE /me/provider-application/documents/d2'));
  expect(requests).not.toContain('POST /me/provider-application/documents/d2/complete');
});

it('keeps what was typed when the login ends', async () => {
  const answers: Record<string, unknown> = { 'GET /me/provider-application': draft };
  const queries = open('/en/application', [], answers);
  fireEvent.change(await screen.findByLabelText('Business name'), { target: { value: 'New name' } });
  answers['GET /session'] = { authenticated: false, roles: [] };
  await queries.invalidateQueries();
  expect(await screen.findByRole('link', { name: 'Sign in' })).toHaveAttribute('target', '_blank');
  expect(screen.getByLabelText('Business name')).toHaveValue('New name');
});

it('decides about the version that was read', async () => {
  const path = '/admin/provider-applications/a1';
  open('/en/staff/applications/a1', ['MODERATOR'], {
    [`GET ${path}`]: { ...draft, status: 'SUBMITTED', version: 7 }, [`POST ${path}/approve`]: {},
  });
  fireEvent.click(await screen.findByRole('button', { name: 'Approve' }));
  await waitFor(() => expect(bodies).toEqual(['{"version":7}']));
});

it('shows staff pages to moderators only', async () => {
  open('/en/staff/applications', ['PROVIDER']);
  expect(await screen.findByText('Your account has no access to this page.')).toBeVisible();
  expect(requests).toEqual(['GET /session']);
});

it('reads from right to left in Arabic', async () => {
  open('/ar', []);
  expect(await screen.findByLabelText('اسم المؤسسة')).toBeVisible();
  expect(document.documentElement).toHaveAttribute('dir', 'rtl');
});
