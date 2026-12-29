import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams, useSearchParams } from 'react-router';
import { Euros } from '@/components/Euros';
import { BookingPickup } from '@/components/BookingPickup';
import { Directions } from '@/components/Directions';
import { PaymentStep, Refunds } from '@/components/PaymentStep';
import { PersonalPage } from '@/components/PersonalPage';
import { createI18n } from '@/i18n';
import { timeLeft } from '@/lib/bookingForm';
import { pageMeta } from '@/lib/pageMeta';
import { paymentStep } from '@/lib/payment';
import { usePayment } from '@/lib/usePayment';
import { api, ApiError } from '@shared/api/client';
import { cancellationText } from '@shared/cancellation';
import { textFor } from '@shared/activity';
import type { ActivityDetail, MyBooking, Payment } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Loading, Notice } from '@shared/components/Notice';
import { formatDateTime, formatMoney, formatTime } from '@shared/format';
import { defaultLanguage, directionOf, isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { Route } from './+types/booking';

export function meta({ params, matches, location }: Route.MetaArgs) {
  const language = isLanguage(params.lang) ? params.lang : defaultLanguage;
  return [
    ...pageMeta({ title: createI18n(language, '').t('booking.title'), pathname: location.pathname, site: matches[0].loaderData }),
    { name: 'robots', content: 'noindex' },
  ];
}

export default function BookingPage() {
  const { t } = useTranslation();
  const { id = '' } = useParams();
  const language = useLanguage();
  return (
    <PersonalPage title={t('booking.title')}>
      <Booking key={id} id={id} />
      <p className="mt-10"><Link className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" to={`/${language}/bookings`}>{t('booking.all')}</Link></p>
    </PersonalPage>
  );
}

/** From the public page of the activity. */
function MeetingPoint({ activity }: { activity: ActivityDetail }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { text, language: written } = textFor(activity.texts, activity.originalLanguage, language);
  const { latitude, longitude } = activity;
  return (
    <section className="space-y-3">
      <h3 className="text-xl">{t('activity.meetingPoint')}</h3>
      <p className="whitespace-pre-line" lang={written} dir={directionOf(written)}>{text?.meetingPoint}</p>
      {latitude != null && longitude != null && <Directions latitude={latitude} longitude={longitude} />}
    </section>
  );
}

function useNow(running: boolean): number {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (!running) return;
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [running]);
  return now;
}

function Booking({ id }: { id: string }) {
  const path = `/bookings/${encodeURIComponent(id)}`;
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  // The address says that the traveler comes from the payment page, never how it went.
  const returned = useSearchParams()[0].get('payment') === 'return';
  const query = useQuery({
    queryKey: [path], queryFn: () => api<MyBooking>(path),
    retry: (count, error) => count < 1 && !(error instanceof ApiError && error.status < 500),
    // The service gives the places back some seconds after the end.
    refetchInterval: ({ state: { data } }) => {
      if (data && ['confirming', 'late'].includes(paymentStep(data, queries.getQueryData<Payment>(['payment', id]), false))) return 2_000;
      return data?.status === 'PENDING_PAYMENT' ? (Date.parse(data.holdExpiresAt ?? '') < Date.now() ? 5_000 : 30_000) : false;
    },
  });
  const payment = usePayment(id, query.data, returned);
  const step = paymentStep(query.data, payment.data, returned);
  const cancel = useMutation({
    // The amount that was read. When it is no longer true the service cancels nothing.
    mutationFn: (refundAmount: number | undefined) =>
      api<MyBooking>(`${path}/cancellation-requests`, { method: 'POST', body: JSON.stringify({ refundAmount }) }),
    onSuccess: (cancelled) => queries.setQueryData([path], cancelled),
    onError: () => void query.refetch(),
  });
  const booking = query.data;
  const activityPath = `/activities/${encodeURIComponent(booking?.activityId ?? '')}`;
  const alive = booking?.status === 'CONFIRMED' || booking?.status === 'PENDING_PAYMENT';
  // Nothing of it is shown when it is not public at the moment.
  const { data: activity } = useQuery({ queryKey: [activityPath], queryFn: () => api<ActivityDetail>(activityPath), enabled: alive, retry: false });
  const waiting = booking?.status === 'PENDING_PAYMENT';
  const now = useNow(waiting);
  if (query.isPending) return <Loading />;
  if (!booking) {
    const missing = query.error instanceof ApiError && (query.error.status === 404 || query.error.status === 400);
    return missing ? <Notice>{t('booking.missing')}</Notice> : <Notice onRetry={() => void query.refetch()}>{t('error.unavailable')}</Notice>;
  }
  const until = booking.holdExpiresAt;
  const over = !until || Date.parse(until) <= now;
  const money = (amount: number) => formatMoney(amount, booking.totalCurrency, language);
  const refund = booking.refundIfCancelled;
  const ifCancelled = refund !== undefined && t(`booking.ifCancelled.${refund === 0 ? 'nothing' : refund < booking.totalAmount ? 'part' : 'all'}`,
    { refund: money(refund), paid: money(booking.totalAmount) });
  const facts: [string, ReactNode][] = [
    [t('booking.date'), <span key="date" className="inline-block first-letter:uppercase">{formatDateTime(booking.sessionStartAt, language)}</span>],
    [t('book.people'), `${t('booking.adults', { number: booking.adults })}${booking.children ? ` · ${t('booking.children', { number: booking.children })}` : ''}`],
    [t('book.total'), money(booking.totalAmount)],
    [t('book.contact'), booking.contactName && <><bdi>{booking.contactName}</bdi><br /><span dir="ltr">{booking.contactPhone}</span></>],
    [t('activity.cancellation'), booking.cancellationSteps && cancellationText(booking.cancellationSteps, language)],
    [t('booking.number'), <span key="number" dir="ltr" className="text-sm break-all">{booking.id}</span>],
  ];
  return (
    <div className="max-w-2xl space-y-8">
      <div>
        <h2 className="text-2xl"><Link className="underline-offset-4 hover:underline" to={`/${language}/activities/${booking.activityId}`}><bdi>{booking.activityTitle}</bdi></Link></h2>
        <p role="status" className="mt-2 text-lg font-medium">{t(`bookings.status.${booking.status}`)}</p>
      </div>
      {waiting && (
        <section className="bg-surf p-7">
          {over ? <p>{t('booking.over')}</p> : (
            <>
              <p>{t('booking.held', { time: formatTime(until, language) })}</p>
              <p role="timer" dir="ltr" className="my-2 text-5xl font-semibold tabular-nums rtl:text-right">{timeLeft(until, now)}</p>
            </>
          )}
          <h3 className="mt-6 text-xl">{t('booking.payment')}</h3>
          {!over && <Euros of={booking.totalAmount} note className="mb-3 block text-sm" />}
          <PaymentStep step={step} over={over} payment={payment.data} failed={payment.error instanceof ApiError && payment.error.status >= 500} onChange={() => void payment.refetch()} />
          {/* The clock of the phone may be wrong, so it never decides what can be done. */}
          <div className="mt-6"><ConfirmDialog action={t('booking.cancel')} question={t('booking.cancelHint')} disabled={cancel.isPending} onConfirm={() => cancel.mutate(undefined)} /></div>
        </section>
      )}
      {booking.status === 'EXPIRED' && <Notice>{t('booking.expired')}</Notice>}
      {!waiting && (step === 'late' || step === 'unclear') && <p role="status" className="bg-surf p-7">{t(`payment.${step}Ended`)}</p>}
      {booking.status === 'CONFIRMED' && <Notice>{t('booking.confirmed')}</Notice>}
      {alive && <BookingPickup booking={booking} path={path} onRefused={() => void query.refetch()} />}
      {booking.status === 'CONFIRMED' && !booking.pickup && activity && <MeetingPoint activity={activity} />}
      {booking.status === 'COMPLETED' && (
        <section className="bg-surf p-7">
          <h3 className="text-xl">{t('review.invitation')}</h3>
          <Link className="button mt-4" to={`/${language}/bookings/${booking.id}/review`}>{t('review.title')}</Link>
        </section>
      )}
      {ifCancelled && (
        <section className="space-y-3">
          <h3 className="text-xl">{t('activity.cancellation')}</h3>
          <p>{ifCancelled} {booking.refundFallsAt && t('booking.refundUntil', { date: formatDateTime(booking.refundFallsAt, language) })}</p>
          <ConfirmDialog action={t('booking.cancel')} question={`${ifCancelled} ${t('booking.cancelFinal')}`} disabled={cancel.isPending} onConfirm={() => cancel.mutate(refund)} />
        </section>
      )}
      <Failure error={cancel.error} />
      {booking.cancelledBy && (
        <Notice>
          {t(`booking.cancelledBy.${booking.cancelledBy}`)}{' '}
          {booking.cancellationReason && <>{t('booking.message')} <bdi>{booking.cancellationReason}</bdi> </>}
          {booking.refundAmount === 0 && t('booking.nothingBack')}
          {step === 'returning' && t(booking.refundAmount === booking.totalAmount ? 'payment.refunding' : 'payment.refundingPart',
            { amount: money(booking.refundAmount ?? 0), paid: money(booking.totalAmount) })}
        </Notice>
      )}
      <Refunds of={payment.data} />
      <dl className="grid gap-6 sm:grid-cols-2">
        {facts.map(([label, value]) => value && <div key={label}><dt className="font-medium">{label}</dt><dd className="mt-1">{value}</dd></div>)}
      </dl>
    </div>
  );
}
