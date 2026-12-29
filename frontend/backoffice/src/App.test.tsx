import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, expect, it, vi } from 'vitest';
import type { ActivityContent, ActivityWork, ProviderApplication, ProviderBooking, ProviderSession, SupportBooking } from '@shared/api/types';
import en from './i18n/en.json';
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
    // A refusal is given as a whole answer.
    if (all[request] instanceof Response) return Promise.resolve(all[request].clone());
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

const session: ProviderSession = {
  id: 's1', activityId: 'k1', activityTitle: 'Kayak', startAt: '2027-01-31T23:30:00Z', endAt: '2027-02-01T01:30:00Z', bookingClosesAt: '2027-01-31T11:30:00Z',
  status: 'OPEN', capacity: 8, reserved: 3, priceAmount: 45000, priceCurrency: 'TND', maxParticipants: 10, activityAvailable: true,
};

it('puts a session on its day in Tunisia', async () => {
  open('/en/sessions?month=2027-02', ['PROVIDER'], { 'GET /provider/schedules': [session] });
  const link = await screen.findByRole('link', { name: /^00:30 Kayak/ });
  expect(link).toHaveAttribute('href', '/en/sessions/s1');
  expect(link.closest('ol > li')).toHaveTextContent(/1 February/);
});

it('opens a session at the price and time that were typed', async () => {
  open('/en/sessions/new?day=2999-01-31', ['PROVIDER'], {
    'GET /provider/activities': { items: [{ id: 'k1', status: 'PUBLISHED', title: 'Kayak', priceAmount: 45000, priceCurrency: 'TND' }, { id: 'k2', status: 'DRAFT', title: 'Draft' }] },
    'POST /provider/activities/k1/schedules': [session],
  });
  fireEvent.change(await screen.findByLabelText(/^Departure time/), { target: { value: '09:30' } });
  expect(screen.queryByRole('option', { name: 'Draft' })).toBeNull();
  fireEvent.change(screen.getByLabelText('Number of places'), { target: { value: '8' } });
  fireEvent.change(screen.getByLabelText(/^Reduced price/), { target: { value: '40,5' } });
  fireEvent.change(screen.getByLabelText(/^Number of weeks/), { target: { value: '3' } });
  fireEvent.click(screen.getByRole('button', { name: 'Open' }));
  await waitFor(() => expect(bodies).toHaveLength(1));
  expect(JSON.parse(bodies[0] as string)).toEqual({ startAt: '2999-01-31T09:30:00', capacity: 8, priceAmount: 40500, repeatWeeks: 2 });
});

it('asks who came only after the outing', async () => {
  const booking: ProviderBooking = {
    id: 'b1', scheduleId: 's1', activityTitle: 'Kayak', status: 'CONFIRMED', sessionStartAt: '2020-01-01T08:00:00Z', sessionEndAt: '2020-01-01T10:00:00Z',
    adults: 2, children: 1, participantsCount: 3, totalAmount: 135000, totalCurrency: 'TND', createdAt: '2019-12-01T08:00:00Z', contactName: 'Amel', contactPhone: '+216 20 000 000',
  };
  open('/en/sessions/s1', ['PROVIDER'], {
    'GET /provider/schedules/s1': session, 'POST /provider/bookings/b1/completion': booking,
    'GET /provider/schedules/s1/bookings': [booking, { ...booking, id: 'b2', sessionEndAt: '2999-01-01T10:00:00Z' }, { ...booking, id: 'b3', status: 'PENDING_PAYMENT', contactName: undefined, contactPhone: undefined }],
  });
  fireEvent.click(await screen.findByRole('button', { name: 'Came' }));
  await waitFor(() => expect(requests).toContain('POST /provider/bookings/b1/completion'));
  expect(screen.getByText('Not paid')).toBeVisible();
  expect(screen.getAllByRole('link', { name: '+216 20 000 000' })[0]).toHaveAttribute('href', 'tel:+21620000000');
});

it('lets finance clear a payment and a refund, with a note', async () => {
  const money = { id: 'm1', bookingId: 'b1', amount: 100000, currency: 'TND', provider: 'sandbox', providerReference: 'sbx_1' };
  const list = (item: object) => ({ items: [item], page: 0, totalPages: 1, totalElements: 1 });
  open('/en/finance/payments', ['FINANCE'], {
    'GET /admin/payments/to-check': list({ ...money, problem: 'NO_ANSWER', createdAt: '2026-12-26T10:00:00Z' }), 'POST /admin/payments/to-check/m1/check': {},
  });
  fireEvent.click(await screen.findByRole('button', { name: 'Ask again' }));
  await waitFor(() => expect(requests).toContain('POST /admin/payments/to-check/m1/check'));
  expect(screen.queryByRole('link', { name: 'Provider applications' })).toBeNull();
  cleanup();
  open('/en/finance/refunds', ['FINANCE'], {
    'GET /admin/refunds': list({ ...money, paidAmount: 100000, status: 'MANUAL_REQUIRED', reason: 'PAID_TWICE', requestedAt: '2026-12-26T10:00:00Z' }), 'POST /admin/refunds/m1/complete': {},
  });
  expect(await screen.findByText('Result unknown')).toBeVisible();
  HTMLDialogElement.prototype.close = vi.fn(); // jsdom has none
  const note = screen.getByLabelText(/^What you checked/);
  fireEvent.change(note, { target: { value: 'Bank transfer' } });
  fireEvent.submit(note.closest('form')!);
  await waitFor(() => expect(bodies).toEqual(['{"note":"Bank transfer"}']));
});

it('lets finance enter the euro rate, and look again at an unusual one', async () => {
  const rates = { items: [{ millimesPerEuro: 3380, enteredAt: '2026-12-20T10:00:00Z', validUntil: '2027-01-03T10:00:00Z' }], page: 0, totalPages: 1, totalElements: 1 };
  open('/en/finance/euro', ['ADMIN'], { 'GET /admin/euro-rates': rates });
  expect(await screen.findByText(/€1 = TND.3\.380/)).toBeVisible();
  expect(screen.queryByLabelText('Price of one euro, in dinars')).toBeNull();
  cleanup();
  open('/en/finance/euro', ['FINANCE'], { 'GET /admin/euro-rates': rates, 'POST /admin/euro-rates': new Response(JSON.stringify({ code: 'EURO_RATE_UNUSUAL', previous: 3380 }), { status: 409 }) });
  const price = await screen.findByLabelText('Price of one euro, in dinars');
  fireEvent.change(price, { target: { value: '8,380' } });
  expect(screen.getByText(/shown as about €12/)).toBeVisible();
  fireEvent.submit(price.closest('form')!);
  expect(await screen.findByRole('alert')).toHaveTextContent(/far from the last rate/);
  fireEvent.click(screen.getByRole('button', { name: 'The rate is right, save it' }));
  await waitFor(() => expect(bodies).toEqual(['{"millimesPerEuro":8380,"confirmed":false}', '{"millimesPerEuro":8380,"confirmed":true}']));
  fireEvent.change(price, { target: { value: '3,4' } });
  expect(screen.queryByRole('alert')).toBeNull();
  expect(screen.getByRole('button', { name: 'Save this rate' })).toBeVisible();
});

it('returns a part by hand when the payment partner cannot', async () => {
  open('/en/finance/refunds', ['FINANCE'], { 'GET /admin/refunds': { items: [{
    id: 'm1', bookingId: 'b1', amount: 50000, paidAmount: 100000, currency: 'TND', provider: 'sandbox', status: 'MANUAL_REQUIRED', reason: 'BOOKING_CANCELLED',
    byHand: true, requestedAt: '2026-12-26T10:00:00Z',
  }], page: 0, totalPages: 1, totalElements: 1 } });
  expect(await screen.findByText(/Send back exactly this amount another way/)).toBeVisible();
  expect(screen.getByText('To return by hand')).toBeVisible();
  expect(screen.getByText(/A part of the TND.100\.000/)).toBeVisible();
  expect(screen.queryByRole('button', { name: 'Send again', hidden: true })).toBeNull();
});

it('records a transfer once, also when the answer was lost', async () => {
  const keys: string[] = [];
  const answers: Record<string, unknown> = {
    'GET /admin/earnings/p1': { id: 'p1', businessName: 'Djerba Kayak', balance: 85000, currency: 'TND' },
    'GET /admin/earnings/p1/entries': { items: [], page: 0, totalPages: 0, totalElements: 0 },
  };
  open('/en/finance/earnings/p1', ['FINANCE'], answers);
  const answer = globalThis.fetch;
  vi.stubGlobal('fetch', (url: string, init: RequestInit = {}) => {
    const key = (init.headers as Record<string, string>)['Idempotency-Key'];
    if (key) keys.push(key);
    return answer(url, init);
  });
  fireEvent.change(await screen.findByLabelText(/^Amount sent/), { target: { value: '40,5' } });
  fireEvent.change(screen.getByLabelText(/^Reference/), { target: { value: 'Transfer 12' } });
  const record = screen.getByRole('button', { name: 'Record a transfer' });
  fireEvent.click(record);
  expect(await screen.findByRole('alert')).toBeVisible();
  answers['POST /admin/earnings/p1/payouts'] = {};
  fireEvent.click(record);
  await waitFor(() => expect(keys).toHaveLength(2));
  expect(keys[1]).toBe(keys[0]);
  expect(bodies).toEqual(Array(2).fill('{"amount":40500,"note":"Transfer 12"}'));
});

it('lets support cancel with the refund that was shown, or a full one', async () => {
  const booking: SupportBooking = {
    id: '0b6e1f4e-0000-4000-8000-000000000001', scheduleId: 's1', activityTitle: 'Kayak', status: 'CONFIRMED', sessionStartAt: '2999-01-01T08:00:00Z', participantsCount: 2,
    totalAmount: 100000, totalCurrency: 'TND', cancellationPolicy: 'STRICT', createdAt: '2026-12-01T08:00:00Z', refundByRule: 50000, sessionCancellable: true, sessionPaidBookings: 3,
  };
  const path = `/admin/bookings/${booking.id}`;
  HTMLDialogElement.prototype.close = vi.fn(); // jsdom has none
  open(`/en/support/bookings?number=${booking.id}`, ['SUPPORT'], { [`GET ${path}`]: booking, [`POST ${path}/cancellation`]: booking, 'POST /admin/schedules/s1/cancellation': {} });
  for (const name of [/return TND.50/, /return everything/, /whole date/]) {
    const dialog = await screen.findByLabelText(name, { selector: 'dialog' });
    fireEvent.change(dialog.querySelector('textarea')!, { target: { value: 'Storm' } });
    await waitFor(() => expect(screen.getByRole('button', { name })).toBeEnabled());
    fireEvent.submit(dialog.querySelector('form')!);
  }
  await waitFor(() => expect(bodies.map((body) => JSON.parse(body as string))).toEqual([
    { reason: 'Storm', refund: 'BY_RULE', refundAmount: 50000 }, { reason: 'Storm', refund: 'FULL', refundAmount: 100000 }, { reason: 'Storm' },
  ]));
  expect(requests).toContain('POST /admin/schedules/s1/cancellation');
  expect(screen.queryByRole('link', { name: 'Refunds' })).toBeNull();
});

const page = (item: object) => ({ items: [item], page: 0, totalPages: 1, totalElements: 1 });

it('lets a moderator keep or remove what was reported, each text on its own', async () => {
  HTMLDialogElement.prototype.close = vi.fn(); // jsdom has none
  open('/en/staff/reviews?status=REPORTED', ['MODERATOR'], {
    'GET /admin/reviews/reported': page({
      id: 'r1', activityId: 'k1', activityTitle: 'Kayak', rating: 1, comment: 'Bad words', status: 'APPROVED', createdAt: '2027-01-10T08:00:00Z',
      reply: { text: 'Worse words', status: 'APPROVED', createdAt: '2027-01-11T08:00:00Z' },
      reports: [{ id: 'p1', target: 'REVIEW', reason: 'Insult', createdAt: '2027-01-12T08:00:00Z' }, { id: 'p2', target: 'REPLY', reason: 'A phone number', createdAt: '2027-01-12T08:00:00Z' }],
    }),
    'POST /admin/reviews/r1/reports/decision': {},
  });
  fireEvent.click(await screen.findByRole('button', { name: 'Keep the review' }));
  await waitFor(() => expect(bodies).toHaveLength(1));
  const dialog = screen.getByLabelText('Remove the answer', { selector: 'dialog' });
  fireEvent.change(dialog.querySelector('textarea')!, { target: { value: 'Personal data' } });
  await waitFor(() => expect(screen.getByRole('button', { name: 'Remove the answer' })).toBeEnabled());
  fireEvent.submit(dialog.querySelector('form')!);
  await waitFor(() => expect(bodies.map((body) => JSON.parse(body as string))).toEqual([
    { target: 'REVIEW', reportIds: ['p1'], decision: 'KEEP' }, { target: 'REPLY', reportIds: ['p2'], decision: 'REMOVE', moderatorNotes: 'Personal data' },
  ]));
});

it('lets a provider answer a review once', async () => {
  HTMLDialogElement.prototype.close = vi.fn(); // jsdom has none
  const review = { id: 'r1', activityId: 'k1', activityTitle: 'Kayak', rating: 4, comment: 'Nice', outingMonth: '2027-01' };
  const answers: Record<string, unknown> = { 'GET /provider/reviews': page(review), 'POST /provider/reviews/r1/reply': {} };
  open('/en/reviews', ['PROVIDER'], answers);
  const answer = await screen.findByLabelText('Answer', { selector: 'dialog' });
  expect(screen.getByText(/January 2027/)).toBeVisible();
  answers['GET /provider/reviews'] = page({ ...review, reply: { text: 'Thank you', status: 'PENDING', createdAt: '2027-02-01T08:00:00Z' } });
  fireEvent.change(answer.querySelector('textarea')!, { target: { value: 'Thank you' } });
  fireEvent.submit(answer.querySelector('form')!);
  expect(await screen.findByText('Being checked')).toBeVisible();
  expect(bodies).toEqual(['{"text":"Thank you"}']);
  expect(screen.queryByRole('button', { name: 'Answer' })).toBeNull();
});

it('shows staff pages to moderators only', async () => {
  open('/en/staff/applications', ['PROVIDER']);
  expect(await screen.findByText('Your account has no access to this page.')).toBeVisible();
  // Only their own unread count: nothing that belongs to the staff.
  await waitFor(() => expect(requests).toEqual(['GET /session', 'GET /notifications/unread-count']));
});

it('reads from right to left in Arabic', async () => {
  open('/ar', []);
  expect(await screen.findByLabelText('اسم المؤسسة')).toBeVisible();
  expect(document.documentElement).toHaveAttribute('dir', 'rtl');
});

it('shows a provider what happened, and counts it as read once opened', async () => {
  open('/en/notifications', ['PROVIDER'], {
    'GET /notifications/unread-count': { unread: 1 },
    'GET /notifications': { page: 0, size: 20, totalItems: 1, totalPages: 1, items: [{
      id: 'n1', type: 'PROVIDER_BOOKING_CONFIRMED', isRead: false, createdAt: '2026-12-26T10:00:00Z',
      details: { bookingId: 'b1', scheduleId: 's1', activityTitle: 'Kayak', startAt: '2027-01-10T08:30:00Z', participants: 2 },
    }] },
    'POST /notifications/n1/read': {},
  });
  expect(await screen.findByRole('link', { name: 'Notifications (1)' })).toBeVisible();
  const link = await screen.findByRole('link', { name: 'New booking' });
  expect(link).toHaveAttribute('href', '/en/sessions/s1');
  expect(screen.getByText('Kayak')).toBeVisible();
  fireEvent.click(link);
  await waitFor(() => expect(requests).toContain('POST /notifications/n1/read'));
});

const nobody = { items: [], page: 0, totalPages: 0, totalElements: 0 };

it.each(['admin/users', 'admin/categories', 'admin/regions', 'admin/destinations', 'admin/failures', 'admin/audit'])('shows %s to administrators only', async (page) => {
  open(`/en/${page}`, ['MODERATOR', 'FINANCE', 'SUPPORT']);
  expect(await screen.findByText('Your account has no access to this page.')).toBeVisible();
  expect(requests.filter((request) => request.includes('/admin/'))).toEqual([]);
});

it('asks only the chosen part of the site for its log', async () => {
  open('/en/admin/audit?area=payment', ['ADMIN'], {
    'GET /admin/audit-log/payment-service': { ...nobody, items: [
      { id: 'e1', occurredAt: '2027-01-05T10:00:00Z', actorId: 'u1', action: 'PAYOUT_RECORDED', targetType: 'Payout', targetId: 'x1', detail: 'TR-9' },
      { id: 'e2', occurredAt: '2027-01-05T09:00:00Z', action: 'NEW_ACTION', targetType: 'User', targetId: 'u2' },
    ] },
  });
  expect(await screen.findByRole('heading', { name: 'Transfer recorded' })).toBeVisible();
  expect(screen.getByRole('heading', { name: 'NEW_ACTION' })).toBeVisible();
  expect(screen.getByRole('link', { name: 'u2' })).toHaveAttribute('href', '/en/admin/users?id=u2');
  expect(requests.filter((request) => request.includes('audit-log'))).toEqual(['GET /admin/audit-log/payment-service']);
});

it('has a failed message handled again by its own service only', async () => {
  const path = '/admin/failed-events/catalog-service';
  open('/en/admin/failures?area=catalog', ['ADMIN'], {
    [`GET ${path}`]: { ...nobody, totalElements: 1, items: [
      { id: 'f1', topic: 'identity.provider.v1', payload: '{}', error: 'Broken', attempts: 1, failedAt: '2027-01-05T10:00:00Z' }] },
    [`POST ${path}/f1/retry`]: {},
  });
  expect(await screen.findByRole('link', { name: 'Activities (1)' })).toHaveAttribute('aria-current', 'true');
  fireEvent.click(screen.getAllByRole('button', { name: 'Handle again', hidden: true }).at(-1)!);
  await waitFor(() => expect(requests.filter((request) => request.startsWith('POST'))).toEqual([`POST ${path}/f1/retry`]));
});

it('saves a category with the version that was opened, even when the list loads again', async () => {
  const category = { id: 'c1', code: 'sea', nameFr: 'Mer', nameAr: 'بحر', nameEn: 'Sea', sortOrder: 10, validFrom: '2026-01-01', publishedActivities: 2, version: 3 };
  const answers: Record<string, unknown> = { 'GET /admin/categories': [category], 'PUT /admin/categories/c1': {} };
  const queries = open('/en/admin/categories', ['ADMIN'], answers);
  fireEvent.click(await screen.findByRole('button', { name: 'Change Sea' }));
  answers['GET /admin/categories'] = [{ ...category, nameEn: 'Ocean', version: 4 }];
  await queries.invalidateQueries();
  fireEvent.change(screen.getByLabelText('Valid to (optional)'), { target: { value: '2999-05-01' } });
  fireEvent.click(screen.getByRole('button', { name: 'Save' }));
  expect(await screen.findByText('Saved.')).toBeVisible();
  expect(JSON.parse(String(bodies[0]))).toEqual({ version: 3, content: { nameFr: 'Mer', nameAr: 'بحر', nameEn: 'Sea', sortOrder: 10, validFrom: '2026-01-01', validTo: '2999-05-01' } });
});

const account = { id: '11111111-1111-4111-8111-111111111111', email: 'a@example.test', emailVerified: true, roles: ['TRAVELER'], staff: false, blocked: false, closed: false, changing: false };

it('finds an account by its address without putting it into the address of a page', async () => {
  open('/en/admin/users', ['ADMIN'], {
    'POST /admin/users/find': { id: account.id }, [`GET /admin/users/${account.id}`]: account,
    [`POST /admin/users/${account.id}/block`]: { ...account, blocked: true, changing: true },
  });
  fireEvent.change(await screen.findByLabelText('Email or account number'), { target: { value: ' a@example.test ' } });
  fireEvent.click(screen.getByRole('button', { name: 'Find' }));
  expect(await screen.findByRole('heading', { name: /a@example.test/ })).toHaveTextContent('Active');
  expect(vi.mocked(fetch).mock.calls.some(([url]) => String(url).includes('example.test'))).toBe(false);
  fireEvent.change(screen.getByLabelText(/^Reason/), { target: { value: 'Insults' } });
  fireEvent.click(screen.getAllByRole('button', { name: 'Block the account', hidden: true }).at(-1)!);
  expect(await screen.findByText(/applying the decision/)).toBeVisible();
  expect(screen.getByRole('heading', { name: /a@example.test/ })).toHaveTextContent('Blocked');
  expect(bodies.at(-1)).toBe('{"reason":"Insults"}');
});

it('offers no block for the team', async () => {
  open(`/en/admin/users?id=${account.id}`, ['ADMIN'], { [`GET /admin/users/${account.id}`]: { ...account, roles: ['FINANCE'], staff: true } });
  expect(await screen.findByText(/managed only in the login server/)).toBeVisible();
  expect(screen.queryByRole('button', { name: 'Block the account' })).toBeNull();
});

it('says that a category was withdrawn, instead of showing another one as chosen', async () => {
  open('/en/activities/k1', ['PROVIDER'], { ...choices, 'GET /provider/activities/k1': { ...activity, live: { ...content, categoryId: 'gone' } } });
  const field = await screen.findByLabelText('Category');
  await waitFor(() => expect(field).toHaveDisplayValue('Current choice, withdrawn by the administration'));
  fireEvent.change(field, { target: { value: 'c1' } });
  expect(field).toHaveDisplayValue('Sea');
});

it('tells staff that the category of an activity was withdrawn', async () => {
  open('/en/staff/activities/k1', ['MODERATOR'], { ...choices, 'GET /admin/activities/k1': {
    ...activity, status: 'PENDING_REVIEW', live: undefined, open: { status: 'PENDING_REVIEW', content: { ...content, categoryId: 'gone' } } } });
  expect(await screen.findByText('Current choice, withdrawn by the administration')).toBeVisible();
});

it('says when a category begins and ends, and shows no end that is not there', async () => {
  const category = { id: 'c1', code: 'sea', nameFr: 'Mer', nameAr: 'بحر', nameEn: 'Sea', sortOrder: 10, validFrom: '2026-01-01', publishedActivities: 2, version: 3 };
  open('/en/admin/categories', ['ADMIN'], { 'GET /admin/categories': [category, { ...category, id: 'c2', nameEn: 'Snow', validFrom: '2999-01-01', validTo: '2999-05-01' }] });
  expect(await screen.findByRole('heading', { name: 'Sea' })).toBeVisible();
  expect(screen.getByRole('heading', { name: /Snow/ })).toHaveTextContent('Snow' + 'From 1 January 2999' + 'Ends on 1 May 2999');
});

it.each(['super/archive', 'super/history'])('keeps %s from a normal administrator', async (page) => {
  open(`/en/${page}`, ['ADMIN']);
  expect(await screen.findByText('Your account has no access to this page.')).toBeVisible();
  expect(screen.queryByRole('link', { name: 'Archive' })).toBeNull();
  expect(requests.filter((request) => request.includes('/admin/'))).toEqual([]);
});

it('restores a closed account with a reason, and offers nothing for an erased one', async () => {
  HTMLDialogElement.prototype.close = vi.fn(); // jsdom has none
  const path = '/admin/archive/accounts';
  const closed = { id: account.id, email: 'a@example.test', firstName: 'Amel', lastName: 'Test', validTo: '2027-01-05T10:00:00Z', restorableUntil: '2028-01-05T10:00:00Z' };
  open('/en/super/archive', ['ADMIN', 'SUPER_ADMIN'], {
    [`GET ${path}`]: { ...nobody, items: [closed, { id: 'u2', validTo: '2025-01-05T10:00:00Z', restorableUntil: '2026-01-05T10:00:00Z', erasedAt: '2026-01-06T10:00:00Z' }] },
    [`POST ${path}/${account.id}/restore`]: {},
  });
  expect(await screen.findByText(/can be restored until 5 January 2028/)).toBeVisible();
  expect(screen.getByText(/personal details erased on 6 January 2026/)).toBeVisible();
  const dialogs = screen.getAllByLabelText('Restore', { selector: 'dialog' });
  expect(dialogs).toHaveLength(1);
  fireEvent.change(dialogs[0]!.querySelector('textarea')!, { target: { value: 'Asked by email' } });
  fireEvent.submit(dialogs[0]!.querySelector('form')!);
  await waitFor(() => expect(requests).toContain(`POST ${path}/${account.id}/restore`));
  expect(bodies).toEqual(['{"reason":"Asked by email"}']);
});

it('shows what a record said before, and names a personal detail without its value', async () => {
  open('/en/super/history?area=booking', ['ADMIN', 'SUPER_ADMIN'], { 'GET /admin/history/booking-service': { ...nobody, items: [{
    table: 'booking', recordId: 'b1', operation: 'UPDATE', validFrom: '2027-01-01T10:00:00Z', validTo: '2027-01-05T10:00:00Z', changedBy: 'u1',
    changed: ['contact_phone', 'status'], data: { id: 'b1', status: 'CONFIRMED', cancelled_at: null },
  }] } });
  const change = (await screen.findByRole('heading', { name: 'Booking: changed' })).closest('article')!;
  expect(change).toHaveTextContent('contact_phone: personal detail, not kept here');
  expect(change).toHaveTextContent('status: CONFIRMED');
  expect(change).toHaveTextContent('cancelled_at: empty');
  expect(screen.queryByRole('link', { name: 'Notifications' })).toBeNull();
});

const months = {
  'GET /provider/bookings/months': { months: [{ month: '2027-02', bookings: 5, participants: 12, places: 20, cancellations: 1 }] },
  'GET /provider/reviews/months': { months: [{ month: '2027-02', reviews: 2, averageRating: 4.5 }] },
};
const quiet = {
  'GET /provider/bookings/overview': { next: [], attendance: [] }, 'GET /provider/reviews/overview': { unanswered: 0, totalReviews: 0 },
  'GET /provider/activities': { ...nobody, items: [{ id: 'k1', status: 'PUBLISHED', published: true, title: 'Kayak' }] },
};

it('tells a provider what waits for them', async () => {
  open('/en/overview', ['PROVIDER'], {
    ...quiet, ...months,
    'GET /provider/bookings/overview': { next: [session], attendance: [{ scheduleId: 's9', activityTitle: 'Diving', startAt: '2027-01-02T08:00:00Z', bookings: 2 }] },
    'GET /provider/reviews/overview': { unanswered: 3, averageRating: 4.25, totalReviews: 8 },
    'GET /provider/activities': { ...nobody, items: [{ id: 'k1', status: 'PUBLISHED', published: true, openStatus: 'REJECTED', title: 'Kayak' }, { id: 'k2', status: 'PUBLISHED', published: true, title: 'Fine' }] },
  });
  expect(await screen.findByRole('link', { name: 'Note who came' })).toHaveAttribute('href', '/en/sessions/s9');
  expect(screen.getByRole('link', { name: 'Correct this activity' })).toHaveAttribute('href', '/en/activities/k1');
  expect(screen.getByRole('link', { name: 'Reviews without an answer: 3' })).toHaveAttribute('href', '/en/reviews');
  expect(screen.getByRole('link', { name: 'Kayak' })).toHaveAttribute('href', '/en/sessions/s1');
  expect(screen.queryByText('Fine')).toBeNull();
  expect(screen.queryByText('Nothing to do at the moment.')).toBeNull();
});

it('keeps the figures of the other services when one does not answer', async () => {
  open('/en/overview?until=2027-03', ['PROVIDER'], { ...quiet, ...months });
  const february = (await screen.findByRole('heading', { name: 'February 2027' })).closest('li')!;
  expect(february).toHaveTextContent('12 of 20 places taken');
  expect(february).toHaveTextContent('Bookings: 5 · Cancelled: 1 · Rating: 4.5 out of 5 (reviews: 2)');
  expect(screen.queryByText(/Earned/)).toBeNull();
  expect(screen.getByRole('alert')).toBeVisible();
  expect(screen.getByText('Nothing to do at the moment.')).toBeVisible();
});

it('does not say that nothing waits when it could not ask', async () => {
  open('/en/overview', ['PROVIDER'], { ...months, 'GET /provider/activities': quiet['GET /provider/activities'], 'GET /provider/bookings/overview': quiet['GET /provider/bookings/overview'] });
  expect((await screen.findAllByRole('alert')).length).toBeGreaterThan(0);
  expect(screen.queryByText('Nothing to do at the moment.')).toBeNull();
});

it('leads support from a suspended date to one of its bookings', async () => {
  open('/en/support/suspended', ['SUPPORT'], { 'GET /admin/schedules/suspended': { ...nobody, items: [
    { scheduleId: 's1', bookingId: 'b1', activityTitle: 'Kayak', startAt: '2999-01-01T08:00:00Z', suspended: 'PROVIDER', paidBookings: 2, participants: 5, totalAmount: 100000, currency: 'TND' }] } });
  expect(await screen.findByText('Provider suspended')).toBeVisible();
  expect(screen.getByRole('link', { name: 'Open a booking of this date' })).toHaveAttribute('href', '/en/support/bookings?number=b1');
});

it('offers no decision about a closed account', async () => {
  open(`/en/admin/users?id=${account.id}`, ['ADMIN'], { [`GET /admin/users/${account.id}`]: { ...account, blocked: true, closed: true } });
  expect(await screen.findByRole('heading', { name: /a@example.test/ })).toHaveTextContent('Closed');
  expect(screen.queryByRole('button', { name: /lock the account/ })).toBeNull();
});

it('accepts exactly the business name that was read', async () => {
  open('/en/staff/names', ['MODERATOR'], {
    'GET /admin/provider-names': { items: [{ providerId: 'p1', name: 'Djerba Kayak', proposedName: 'Djerba Sea', proposedAt: '2026-12-25T10:00:00Z' }], page: 0, totalPages: 1, totalElements: 1 },
    'POST /admin/providers/p1/name/accept': {},
  });
  fireEvent.click(await screen.findByRole('button', { name: 'Approve' }));
  await waitFor(() => expect(requests).toContain('POST /admin/providers/p1/name/accept'));
  expect(bodies).toEqual(['{"name":"Djerba Sea"}']);
});

it('asks for a new login before bank details can be changed', async () => {
  const answers: Record<string, unknown> = { 'GET /provider/payout-account': { lastDigits: '1234', changedAt: '2026-12-25T10:00:00Z', freshLogin: false } };
  open('/en/earnings', ['PROVIDER'], answers);
  expect(await screen.findByRole('link', { name: 'Sign in again' })).toHaveAttribute('href', '/login?action=login&returnTo=%2Fbackoffice%2Fen%2Fearnings');
  expect(screen.queryByLabelText('Account holder')).toBeNull();
});

it('opens bank details for finance only, and names their version in the transfer', async () => {
  const answers = {
    'GET /admin/earnings/p1': { id: 'p1', businessName: 'Djerba Kayak', balance: 40500, currency: 'TND', accountDigits: '1234' },
    'POST /admin/earnings/p1/payout-account/opening': { holder: 'Amel', iban: 'TN5910006035183598478831', version: 3, changedAt: '2026-12-25T10:00:00Z' },
    'POST /admin/earnings/p1/payouts': {},
  };
  open('/en/finance/earnings/p1', ['ADMIN'], answers);
  expect(await screen.findByText(/1234/)).toBeVisible();
  expect(screen.queryByRole('button', { name: en.payouts.open })).toBeNull();
  cleanup();

  open('/en/finance/earnings/p1', ['FINANCE'], answers);
  fireEvent.click(await screen.findByRole('button', { name: en.payouts.open }));
  expect(await screen.findByText('TN59 1000 6035 1835 9847 8831')).toBeVisible();
  fireEvent.change(screen.getByLabelText(en.payouts.amount), { target: { value: '40.5' } });
  fireEvent.change(screen.getByLabelText(en.payouts.note), { target: { value: 'Transfer 12' } });
  fireEvent.click(screen.getByRole('button', { name: en.payouts.record }));
  await waitFor(() => expect(bodies).toEqual(['{"amount":40500,"note":"Transfer 12","accountVersion":3}']));
});

const stays: ProviderApplication = {
  ...draft, id: 's1', purpose: 'STAYS', requiredDocuments: ['TRAVEL_LICENCE'], documents: [], provider: { ...draft.provider, status: 'ACTIVE' },
};

it('sends the licence for trips with nights to its own application', async () => {
  open('/en/stays', ['PROVIDER'], {
    'GET /provider/stays-application': stays,
    'POST /provider/stays-application/documents': { document: { id: 'd9' }, url: 'https://storage.test/x', headers: {} },
  });
  expect(await screen.findByRole('button', { name: 'Send the application' })).toBeDisabled();
  fireEvent.change(screen.getByLabelText('Choose a file Licence for trips with nights'), { target: { files: [new File(['%PDF-'], 'l.pdf', { type: 'application/pdf' })] } });
  await waitFor(() => expect(requests).toContain('DELETE /provider/stays-application/documents/d9'));
  expect(requests.filter((request) => request.includes('/me/provider-application'))).toEqual([]);
});

it('takes the permission for nights back only from who has it, with a reason', async () => {
  const path = '/admin/provider-applications/s1';
  const answers = (staysAllowed: boolean) => ({
    [`GET ${path}`]: { ...stays, status: 'APPROVED', provider: { ...stays.provider, staysAllowed } }, 'POST /admin/providers/p1/stays/withdraw': {},
  });
  open('/en/staff/applications/s1', ['MODERATOR'], answers(false));
  expect(await screen.findByText('Trips with nights')).toBeVisible();
  expect(screen.queryByRole('button', { name: 'Take the permission back' })).toBeNull();
  cleanup();
  open('/en/staff/applications/s1', ['MODERATOR'], answers(true));
  expect((await screen.findAllByRole('button', { name: 'Take the permission back' }))[0]).toBeVisible();
});

it('asks for each day of a trip, and says that a licence is needed', async () => {
  open('/en/activities/k1', ['PROVIDER'], {
    ...choices, 'GET /provider/activities/k1': activity, 'GET /provider/profile': { ...stays.provider, staysAllowed: false }, 'PUT /provider/activities/k1': { ...activity, version: 5 },
  });
  expect(await screen.findByLabelText('Title')).toBeVisible();
  expect(screen.queryByRole('radio', { name: /^Trip/ })).toBeNull();
  fireEvent.change(screen.getByLabelText('Number of nights', { exact: false }), { target: { value: '1' } });
  expect(await screen.findByText(/it can be sent only with an accepted licence/)).toBeVisible();
  expect(screen.getByRole('radio', { name: /^Trip/ })).toBeVisible();
  fireEvent.change(screen.getByLabelText('Day 2'), { target: { value: 'Home' } });
  fireEvent.click(screen.getAllByLabelText('Dinner')[0]!);
  fireEvent.click(screen.getByRole('button', { name: 'Save' }));
  await waitFor(() => expect(bodies).toHaveLength(1));
  expect(JSON.parse(String(bodies[0]))).toMatchObject({ nights: 1, meals: [['DINNER'], []], texts: { EN: { programme: ['', 'Home'] } } });
});

const hotel = {
  id: 'h1', name: 'Dar Jasmin', contactEmail: 'dar@example.test', phone: '71', address: 'Rue 1', registrationNumber: 'B1', status: 'SUBMITTED',
  submittedAt: '2026-12-25T10:00:00Z', version: 3,
};
const mine = 'GET /me/partner-application';

it('lets a hotel ask, and a newcomer finds the way', async () => {
  open('/en', [], { 'PUT /me/partner-application': hotel });
  fireEvent.click(await screen.findByRole('link', { name: en.partner.invite }));
  fireEvent.change(await screen.findByLabelText(en.business.name), { target: { value: ' Dar Jasmin ' } });
  for (const field of ['registrationNumber', 'contactEmail', 'phone', 'address'] as const) {
    fireEvent.change(screen.getByLabelText(en.business[field]), { target: { value: field === 'contactEmail' ? 'dar@example.test' : 'x' } });
  }
  fireEvent.click(screen.getByRole('button', { name: en.partner.send }));
  await waitFor(() => expect(bodies).toHaveLength(1));
  expect(JSON.parse(String(bodies[0]))).toEqual({ name: 'Dar Jasmin', registrationNumber: 'x', contactEmail: 'dar@example.test', phone: 'x', address: 'x' });
});

it('does not invite hotels while partners are not open', async () => {
  open('/en', [], { [mine]: new Response(JSON.stringify({ code: 'PARTNERS_NOT_OPEN' }), { status: 409 }) });
  expect(await screen.findByLabelText(en.business.registrationNumber)).toBeVisible();
  await waitFor(() => expect(requests).toContain(mine));
  expect(screen.queryByRole('link', { name: en.partner.invite })).toBeNull();
});

it('says that partners are not open instead of showing a form', async () => {
  open('/en/partner', [], { [mine]: new Response(JSON.stringify({ code: 'PARTNERS_NOT_OPEN' }), { status: 409 }) });
  expect(await screen.findByText(en.problem.PARTNERS_NOT_OPEN)).toBeVisible();
  expect(screen.queryByLabelText(en.business.name)).toBeNull();
});

it('shows a refused hotel the reason and lets it ask again', async () => {
  open('/en/partner', [], { [mine]: { ...hotel, status: 'REFUSED', reason: 'Wrong number' } });
  expect(await screen.findByText('Wrong number')).toBeVisible();
  expect(screen.getByLabelText(en.business.name)).toHaveValue('Dar Jasmin');
});

it('gives an accepted hotel its link and its code, after the next login', async () => {
  const accepted = { ...hotel, status: 'ACTIVE', code: 'abcdefgh' };
  open('/en/partner', [], { [mine]: accepted });
  expect(await screen.findByText(en.partner.signInAgain)).toBeVisible();
  cleanup();
  const write = vi.fn(() => Promise.resolve());
  vi.stubGlobal('navigator', Object.assign(Object.create(navigator) as Navigator, { clipboard: { writeText: write } }));
  open('/en', ['PARTNER'], { [mine]: accepted });
  const link = `${window.location.origin}/h/abcdefgh`;
  expect(await screen.findByLabelText(en.partner.link)).toHaveValue(link);
  expect(screen.getByRole('img', { name: `QR code that opens ${link}` })).toBeVisible();
  fireEvent.click(screen.getByRole('button', { name: en.partner.copy }));
  expect(await screen.findByText(en.partner.copied)).toBeVisible();
  expect(write).toHaveBeenCalledWith(link);
});

it('shows a hotel its shares by month and activity, never a date', async () => {
  open('/en/partner/earnings?until=2027-06', ['PARTNER'], {
    'GET /partner/earnings': { id: 'h1', balance: 7500, currency: 'TND' },
    'GET /partner/earnings/months': { currency: 'TND', months: [
      { month: '2027-06', activityId: 'a', activityTitle: 'Kayak', earned: 5000 }, { month: '2027-06', activityId: 'b', activityTitle: 'Hike', earned: 2500 }] },
    'GET /partner/earnings/entries': { items: [{ id: 'l1', type: 'SHARE', amount: 5000, currency: 'TND', month: '2027-06', activityTitle: 'Kayak', percent: 5, reversed: false }], page: 0, totalPages: 1, totalElements: 1 },
    'GET /partner/payout-account': { freshLogin: false },
  });
  expect(await screen.findByText('Share of the hotel: 5% of the price')).toBeVisible();
  expect(await screen.findByText(/^Total of the month: .*7\.500/)).toBeVisible();
  expect(await screen.findByRole('link', { name: en.bank.signIn })).toHaveAttribute('href', '/login?action=login&returnTo=%2Fbackoffice%2Fen%2Fpartner%2Fearnings');
  expect(document.body.textContent).not.toMatch(/\d{1,2} June 2027/);
});

it('accepts exactly the request that was read, and gives a reason to refuse', async () => {
  const path = '/admin/partners/h1';
  open('/en/staff/partners/h1', ['MODERATOR'], { [`GET ${path}`]: hotel, [`POST ${path}/accept`]: {} });
  expect(await screen.findByText(en.staffPartner.check)).toBeVisible();
  fireEvent.click(screen.getByRole('button', { name: en.staffPartner.accept }));
  await waitFor(() => expect(bodies).toEqual(['{"version":3}']));
});

it('pays a hotel from its own book', async () => {
  open('/en/finance/partners/h1', ['FINANCE'], {
    'GET /admin/partner-earnings/h1': { id: 'h1', name: 'Dar Jasmin', balance: 5000, currency: 'TND' },
    'GET /admin/partner-earnings/h1/entries': { items: [], page: 0, totalPages: 0, totalElements: 0 },
    'POST /admin/partner-earnings/h1/payouts': {},
  });
  expect(await screen.findByRole('heading', { name: 'Dar Jasmin' })).toBeVisible();
  fireEvent.change(screen.getByLabelText(en.payouts.amount), { target: { value: '5' } });
  fireEvent.change(screen.getByLabelText(en.payouts.note), { target: { value: 'Transfer 3' } });
  fireEvent.click(screen.getByRole('button', { name: en.payouts.record }));
  await waitFor(() => expect(bodies).toEqual(['{"amount":5000,"note":"Transfer 3"}']));
  expect(requests).toContain('POST /admin/partner-earnings/h1/payouts');
});

it('shows an administrator that an account belongs to a hotel', async () => {
  open('/en/admin/users?id=u7', ['ADMIN'], { 'GET /admin/users/u7': {
    id: 'u7', email: 'dar@example.test', emailVerified: true, roles: ['PARTNER', 'TRAVELER'], staff: false, blocked: false, closed: false, changing: false,
    partner: { id: 'h1', name: 'Dar Jasmin', status: 'ACTIVE' },
  } });
  expect(await screen.findByRole('link', { name: 'Dar Jasmin' })).toHaveAttribute('href', '/en/staff/partners/h1');
  expect(screen.getByText(`${en.users.role.PARTNER}, ${en.users.role.TRAVELER}`)).toBeVisible();
});

it.each(['/en/partner/earnings', '/en/staff/partners', '/en/finance/partners'])('keeps %s closed to a provider', async (path) => {
  open(path, ['PROVIDER']);
  expect(await screen.findByText(en.common.noAccess)).toBeVisible();
});
