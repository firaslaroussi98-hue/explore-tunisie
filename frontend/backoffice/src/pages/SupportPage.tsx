import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router';
import { api } from '@shared/api/client';
import { cancellationText } from '@shared/cancellation';
import type { SupportBooking } from '@shared/api/types';
import { Failure } from '@shared/components/Failure';
import { formatDateTime, formatMoney } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { ReasonDialog } from '@shared/components/ReasonDialog';
import { numberPattern } from '../lib/areas';
import { Status } from '../components/Status';

/** Support finds a booking by the number that the traveler reads out, never by a name. */
export function SupportPage() {
  const { t } = useTranslation();
  const [search, setSearch] = useSearchParams();
  const number = search.get('number') ?? '';
  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSearch({ number: String(new FormData(event.currentTarget).get('number')).trim() });
  };
  return (
    <div className="max-w-3xl">
      <h1 className="mb-6 text-4xl">{t('nav.support/bookings')}</h1>
      <form onSubmit={onSubmit} className="mb-10 flex flex-wrap items-end gap-3">
        <label className="grow basis-72"><span className="mb-1 block">{t('support.number')}</span>
          <input name="number" key={number} defaultValue={number} required dir="ltr" autoComplete="off" spellCheck={false} aria-describedby="number-hint"
                 pattern={numberPattern} title={t('support.hint')} className="input" />
        </label>
        <button className="button">{t('support.find')}</button>
        <p id="number-hint" className="w-full text-sm text-muted">{t('support.hint')}</p>
      </form>
      {number && <Found key={number} number={number} />}
    </div>
  );
}

function Found({ number }: { number: string }) {
  const path = `/admin/bookings/${encodeURIComponent(number)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<SupportBooking>(path) });
  return <Loaded query={query}>{(booking) => <Booking booking={booking} path={path} />}</Loaded>;
}

function Booking({ booking, path }: { booking: SupportBooking; path: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const act = useMutation({
    mutationFn: ({ whole, ...body }: { whole?: boolean; reason: string; refund?: 'BY_RULE' | 'FULL'; refundAmount?: number }) =>
      api(whole ? `/admin/schedules/${booking.scheduleId}/cancellation` : `${path}/cancellation`, { method: 'POST', body: JSON.stringify(body) }),
    onSettled: () => queries.invalidateQueries({ queryKey: [path] }),
  });
  const money = (amount: number) => formatMoney(amount, booking.totalCurrency, language);
  const dialog = { hint: t('support.reason'), warning: t('support.final'), maxLength: 500, disabled: act.isPending };
  const byRule = booking.refundByRule;
  const facts: [string, string | undefined][] = [
    [t('support.price'), money(booking.totalAmount)],
    [t('support.policy'), booking.cancellationSteps && cancellationText(booking.cancellationSteps, language)],
  ];
  return (
    <div className="space-y-8">
      <div className="space-y-2">
        <h2 className="flex flex-wrap items-center gap-3 text-2xl"><bdi>{booking.activityTitle}</bdi> <Status of="booking" value={booking.status} /></h2>
        <p className="text-lg first-letter:uppercase">{formatDateTime(booking.sessionStartAt, language)}</p>
        <p>{t('bookings.participants', { participants: booking.participantsCount })} · {t('bookings.bookedOn', { date: formatDateTime(booking.createdAt, language) })}</p>
        {booking.cancelledBy && booking.cancelledAt && <p>{t(`support.cancelledBy.${booking.cancelledBy}`, { date: formatDateTime(booking.cancelledAt, language) })}</p>}
        {booking.refundAmount !== undefined && <p>{t('support.refunded', { amount: money(booking.refundAmount) })}</p>}
      </div>
      <dl className="grid gap-x-8 gap-y-4 sm:grid-cols-2">
        {facts.map(([label, value]) => value && <div key={label}><dt className="text-muted">{label}</dt><dd className="font-medium">{value}</dd></div>)}
      </dl>
      <div className="flex flex-wrap gap-3">
        {booking.status === 'PENDING_PAYMENT' && <ReasonDialog {...dialog} action={t('support.cancelUnpaid')} onConfirm={(reason) => act.mutate({ reason, refund: 'BY_RULE' })} />}
        {byRule !== undefined && byRule < booking.totalAmount && (
          <ReasonDialog {...dialog} action={t('support.cancelByRule', { amount: money(byRule) })} onConfirm={(reason) => act.mutate({ reason, refund: 'BY_RULE', refundAmount: byRule })} />
        )}
        {byRule !== undefined && (
          <ReasonDialog {...dialog} action={t('support.cancelFull', { amount: money(booking.totalAmount) })}
                        onConfirm={(reason) => act.mutate({ reason, refund: 'FULL', refundAmount: booking.totalAmount })} />
        )}
      </div>
      {booking.sessionCancellable && (
        <section className="space-y-3 border-t border-line pt-6">
          <h3 className="text-xl">{t('support.date')}</h3>
          <p>{t('support.dateHint', { number: booking.sessionPaidBookings })}</p>
          <ReasonDialog {...dialog} warning={t('support.dateWarning')} action={t('support.cancelDate')} onConfirm={(reason) => act.mutate({ whole: true, reason })} />
        </section>
      )}
      <Failure error={act.error} />
    </div>
  );
}
