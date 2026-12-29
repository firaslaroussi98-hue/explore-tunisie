import { useMutation } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useRevalidator } from 'react-router';
import { Euros } from '@/components/Euros';
import { HotelNote, useHotel } from '@/components/Hotel';
import { meetingPoint, PickupChoice } from '@/components/PickupChoice';
import { PersonalPage } from '@/components/PersonalPage';
import { createI18n } from '@/i18n';
import { phoneDigits, requestKeys } from '@/lib/bookingForm';
import { pageMeta } from '@/lib/pageMeta';
import { textFor } from '@shared/activity';
import { api, ApiError, loadOrFail } from '@shared/api/client';
import { cancellationText, type CancellationRules, type CancellationStep } from '@shared/cancellation';
import type { ActivityDetail, CreateBooking, MyBooking, Schedule } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { formatDateTime, formatLength, formatMoney } from '@shared/format';
import { defaultLanguage, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/book';

export async function loader({ params }: Route.LoaderArgs) {
  const path = `/activities/${encodeURIComponent(params.id)}`;
  const [activity, rules, session] = await Promise.all([
    loadOrFail<ActivityDetail>(path),
    // Nobody books under a rule that the page cannot show.
    loadOrFail<CancellationRules>('/cancellation-policies'),
    api<Schedule>(`${path}/schedules/${encodeURIComponent(params.session)}`).catch((error: unknown) => {
      if (error instanceof ApiError && error.status < 500) return null; // no longer bookable: the page says so
      throw new Response(null, { status: 503 });
    }),
  ]);
  return { activity, session, steps: rules.find(({ policy }) => policy === activity.cancellationPolicy)?.steps };
}

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('book.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function Book({ loaderData: { activity, session, steps } }: Route.ComponentProps) {
  const { t } = useTranslation();
  const language = useLanguage();
  const dates = `/${language}/activities/${activity.id}#dates`;
  return (
    <PersonalPage title={t('book.title')}>
      {session && session.remainingCapacity > 0 ? <BookingForm key={session.id} activity={activity} session={session} steps={steps} dates={dates} /> : (
        <>
          <Notice>{t('book.gone')}</Notice>
          <Link className="button mt-6" to={dates}>{t('activity.seeDates')}</Link>
        </>
      )}
    </PersonalPage>
  );
}

/** The session's own length: it was opened before the activity may have changed. */
const minutesOf = ({ startAt, endAt }: Schedule) => Math.round((Date.parse(endAt) - Date.parse(startAt)) / 60_000);

function BookingForm({ activity, session, steps, dates }: { activity: ActivityDetail; session: Schedule; steps: CancellationStep[] | undefined; dates: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const navigate = useNavigate();
  const { revalidate } = useRevalidator();
  const hotel = useHotel();
  const [adults, setAdults] = useState('1');
  const [children, setChildren] = useState('0');
  const [contactName, setName] = useState('');
  const [contactPhone, setPhone] = useState('');
  const [place, setPlace] = useState(meetingPoint);
  const [address, setAddress] = useState('');
  const [keyFor] = useState(() => requestKeys());
  const book = useMutation({
    mutationFn: (body: string) => api<MyBooking>('/bookings', { method: 'POST', body, headers: { 'Idempotency-Key': keyFor(body) } }),
    onSuccess: (booking) => navigate(`/${language}/bookings/${booking.id}`, { replace: true }),
    // Someone was faster, or the price is another one: show what is true now, without losing what was typed.
    onError: (error) => { if (error instanceof ApiError && error.status === 409) void revalidate(); },
  });
  const { text, language: written } = textFor(activity.texts, activity.originalLanguage, language);
  const people = (Number(adults) || 0) + (Number(children) || 0);
  const total = people * session.priceAmount;
  const most = Math.min(session.remainingCapacity, activity.maxParticipants);
  const tooMany = people > most;
  const fetched = activity.pickup.find((one) => one.place === place);
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    if (tooMany || book.isPending) return;
    book.mutate(JSON.stringify({
      scheduleId: session.id, adults: Number(adults), children: Number(children), contactName: contactName.trim(),
      contactPhone: phoneDigits(contactPhone).trim(), totalAmount: total,
      cancellationPolicy: activity.cancellationPolicy, cancellationSteps: steps, language,
      ...(fetched && { pickup: { ...fetched, address: address.trim() } }),
      ...(hotel.code && { partnerCode: hotel.code }),
    } satisfies CreateBooking));
  };
  const number = { type: 'number', inputMode: 'numeric', step: 1, required: true, dir: 'ltr' } as const;
  return (
    <form onSubmit={onSubmit} className="grid gap-10 lg:grid-cols-[1fr_24rem] lg:gap-16">
      <div className="min-w-0 space-y-10">
        <section>
          <h2 className="text-2xl"><bdi lang={written}>{text?.title ?? activity.title}</bdi></h2>
          <p className="mt-2 text-lg first-letter:uppercase">{formatDateTime(session.startAt, language)}</p>
          <p className="text-muted">{formatLength(minutesOf(session), activity.trip?.nights, language)}</p>
          {activity.trip && <p className="text-muted">{t('book.back', { date: formatDateTime(session.endAt, language) })}</p>}
          <Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={dates}>{t('book.otherDate')}</Link>
        </section>
        <fieldset className="space-y-3">
          <legend className="mb-3 text-xl font-medium">{t('book.people')}</legend>
          <div className="flex gap-4">
            <label className="flex-1"><span className="mb-1 block">{t('book.adults')}</span>
              <input {...number} min={1} max={most} value={adults} onChange={(event) => setAdults(event.target.value)} className="input" />
            </label>
            <label className="flex-1"><span className="mb-1 block">{t('book.children')}</span>
              <input {...number} min={0} max={most - 1} value={children} onChange={(event) => setChildren(event.target.value)} className="input" />
            </label>
          </div>
          <p className="text-sm text-muted">{t('book.samePrice')}</p>
          <p role="status" className={tooMany ? 'font-medium text-red-800' : 'text-sm text-muted'}>{t('book.most', { people: most })}</p>
        </fieldset>
        <fieldset className="space-y-4">
          <legend className="mb-3 text-xl font-medium">{t('book.contact')}</legend>
          <label className="block"><span className="mb-1 block">{t('book.name')}</span>
            <input required maxLength={120} autoComplete="name" dir="auto" value={contactName} onChange={(event) => setName(event.target.value)} className="input" />
          </label>
          <label className="block"><span className="mb-1 block">{t('book.phone')}</span>
            <input required type="tel" autoComplete="tel" dir="ltr" maxLength={30} pattern="\+?[0-9٠-٩۰-۹][0-9٠-٩۰-۹ \(\)\.\-]{6,28}[0-9٠-٩۰-۹]" title={t('book.phoneFormat')} value={contactPhone}
                   onChange={(event) => setPhone(event.target.value)} className="input" />
          </label>
          <p className="text-sm text-muted">{t('book.privacy')}</p>
        </fieldset>
        {(activity.pickup.length > 0 || place !== meetingPoint) && (
          <fieldset>
            <legend className="mb-3 text-xl font-medium">{t('pickup.title')}</legend>
            <PickupChoice offered={activity.pickup} startAt={session.startAt} place={place} address={address} onPlace={setPlace} onAddress={setAddress} />
          </fieldset>
        )}
      </div>
      <aside className="self-start bg-surf p-7" aria-label={t('book.summary')}>
        <p>{t('book.sum', { people, price: formatMoney(session.priceAmount, session.priceCurrency, language) })}</p>
        <p className="mt-2 text-sm">{t('book.total')}</p>
        <p className="text-3xl font-semibold" aria-live="polite">{formatMoney(total, session.priceCurrency, language)}</p>
        <Euros of={total} note className="mt-1 block text-sm" />
        {steps && (
          <p className="mt-4 text-sm"><span className="font-medium">{t('activity.cancellation')}</span><br />{cancellationText(steps, language)}</p>
        )}
        <HotelNote className="mt-4" />
        <button className="button mt-6 min-h-12 w-full" disabled={book.isPending || tooMany}>{t('book.submit')}</button>
        <p className="mt-3 text-sm">{t('book.hold')}</p>
        <p className="mt-3 flex flex-wrap items-center gap-x-4 text-sm">
          <span>{t('book.accept')}</span>
          {(['terms', 'privacy'] as const).map((page) => (
            // Another tab: what was typed here stays.
            <a key={page} className="inline-flex min-h-8 items-center text-sea underline underline-offset-4" href={`/${language}/${page}`} target="_blank" rel="noreferrer">
              {t(`legal.${page}`)}<span className="sr-only"> {t('common.newTab')}</span>
            </a>
          ))}
        </p>
        <div className="mt-4"><Failure error={book.error} /></div>
      </aside>
    </form>
  );
}
