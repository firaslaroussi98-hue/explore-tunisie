import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, expect, it, vi } from 'vitest';
import type { ActivityContent, ActivityWork, ProviderApplication } from '@shared/api/types';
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

const content: ActivityContent = {
  categoryId: 'c1', destinationId: 'd1', durationMinutes: 120, minParticipants: 1, maxParticipants: 8, priceAmount: 45000,
  cancellationPolicy: 'FLEXIBLE', languages: ['FR'], originalLanguage: 'EN', photos: ['p1'],
  texts: { EN: { title: 'Old title', summary: 'S', description: 'D', meetingPoint: 'M' } },
};
const activity: ActivityWork = {
  id: 'k1', providerId: 'p1', providerName: 'Djerba Kayak', status: 'PUBLISHED', version: 4, live: content,
  photos: [{ id: 'p1', small: '/images/s', medium: '/images/m', large: '/images/l' }], history: [],
};
const choices = {
  'GET /categories': [{ id: 'c1', nameFr: 'Mer', nameAr: 'بحر', nameEn: 'Sea' }],
  'GET /destinations': [{ id: 'd1', slug: 'el-haouaria', nameFr: 'Haouaria', nameAr: 'الهوارية', nameEn: 'Haouaria' }],
};

it('saves the version that was opened, then sends the saved one', async () => {
  const path = '/provider/activities/k1';
  open('/en/activities/k1', ['PROVIDER'], {
    ...choices, [`GET ${path}`]: activity, [`PUT ${path}`]: { ...activity, version: 5 },
    [`POST ${path}/submit-review`]: { ...activity, version: 6, open: { status: 'PENDING_REVIEW', content } },
  });
  fireEvent.change(await screen.findByLabelText('Title'), { target: { value: 'New title' } });
  fireEvent.click(screen.getByRole('button', { name: 'Save and send' }));
  expect(await screen.findByText(/Your changes are sent/)).toBeVisible();
  const [saved, sent] = bodies.map((body) => JSON.parse(String(body)) as { version: number; texts?: typeof content.texts });
  expect(saved).toMatchObject({ version: 4, priceAmount: 45000, texts: { EN: { title: 'New title' } } });
  expect(sent).toEqual({ version: 5 });
});

it('takes the position from the chart, and lets people type it', async () => {
  open('/en/activities/k1', ['PROVIDER'], { ...choices, 'GET /provider/activities/k1': activity });
  const chart = (await screen.findByText('Kerkouane')).parentElement!;
  chart.getBoundingClientRect = () => new DOMRect(0, 0, 1000, 710);
  fireEvent.click(chart, { clientX: 500, clientY: 355 });
  expect(screen.getByLabelText('Latitude')).toHaveValue(37.055);
  expect(screen.getByLabelText('Longitude')).toHaveValue(10.945);
  fireEvent.change(screen.getByLabelText('Latitude'), { target: { value: '36' } });
  expect(screen.getByText(/outside the chart/)).toBeVisible();
  fireEvent.click(screen.getByRole('button', { name: 'Remove the position' }));
  expect(screen.getByLabelText('Longitude')).toHaveValue(null);
});

it('keeps the text when saving fails, and does not send it', async () => {
  open('/en/activities/k1', ['PROVIDER'], { ...choices, 'GET /provider/activities/k1': activity });
  fireEvent.change(await screen.findByLabelText('Title'), { target: { value: 'New title' } });
  fireEvent.click(screen.getByRole('button', { name: 'Save and send' }));
  expect(await screen.findByRole('alert')).toBeVisible();
  expect(screen.getByLabelText('Title')).toHaveValue('New title');
  expect(requests).not.toContain('POST /provider/activities/k1/submit-review');
});

it('shows staff what changes, and approves exactly that version', async () => {
  const path = '/admin/activities/k1';
  const proposed = { ...content, priceAmount: 90000 };
  open('/en/staff/activities/k1', ['MODERATOR'], {
    ...choices, [`GET ${path}`]: { ...activity, open: { status: 'PENDING_REVIEW', content: proposed } }, [`POST ${path}/publish`]: {},
  });
  expect(await screen.findAllByText('Changed')).toHaveLength(1);
  expect(screen.getByText(/45\.000/)).toBeVisible();
  expect(screen.getByText(/90\.000/)).toBeVisible();
  fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
  await waitFor(() => expect(bodies).toEqual(['{"version":4}']));
});

it('shows staff values that the editor has no field for', async () => {
  const proposed = { ...content, tags: ['call 98 123 456'], latitude: 37.05, longitude: 11.01 };
  open('/en/staff/activities/k1', ['MODERATOR'], {
    ...choices, 'GET /admin/activities/k1': { ...activity, open: { status: 'PENDING_REVIEW', content: proposed } },
  });
  expect(await screen.findByText('call 98 123 456')).toBeVisible();
  expect(screen.getByText('37.05, 11.01')).toBeVisible();
  expect(screen.getAllByText('Changed')).toHaveLength(2);
});

it('keeps unsaved text when another tab sent the activity', async () => {
  const answers: Record<string, unknown> = { ...choices, 'GET /provider/activities/k1': activity };
  const queries = open('/en/activities/k1', ['PROVIDER'], answers);
  fireEvent.change(await screen.findByLabelText('Title'), { target: { value: 'Long text' } });
  answers['GET /provider/activities/k1'] = { ...activity, version: 9, open: { status: 'PENDING_REVIEW', content } };
  await queries.invalidateQueries();
  expect(await screen.findByText(/Your changes are sent/)).toBeVisible();
  expect(screen.getByLabelText('Title')).toHaveValue('Long text');
});

it('can be sent before the lists of categories and destinations arrive', async () => {
  open('/en/activities/k1', ['PROVIDER'], { 'GET /provider/activities/k1': activity });
  await screen.findByLabelText('Title');
  expect(screen.getByLabelText('Category')).toBeValid();
});

it('does not show staff a change that was not sent', async () => {
  open('/en/staff/activities/k1', ['MODERATOR'], {
    ...choices, 'GET /admin/activities/k1': { ...activity, open: { status: 'DRAFT', content: { ...content, priceAmount: 90000 } } },
  });
  expect(await screen.findByText(/45\.000/)).toBeVisible();
  expect(screen.queryByText(/90\.000/)).toBeNull();
  expect(screen.queryByRole('button', { name: 'Approve' })).toBeNull();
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
