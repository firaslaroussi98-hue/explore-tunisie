import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { PickupChoice } from '@/components/PickupChoice';
import { api } from '@shared/api/client';
import type { MyBooking } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

/** Where the provider fetches the traveler, which can change until booking closes. */
export function BookingPickup({ booking, path, onRefused }: { booking: MyBooking; path: string; onRefused: () => void }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  const [changing, setChanging] = useState(false);
  const { pickup, pickupOpenUntil } = booking;
  const [place, setPlace] = useState(pickup?.place ?? '');
  const [address, setAddress] = useState(pickup?.address ?? '');
  const offered = booking.pickupPlaces ?? [];
  const save = useMutation({
    mutationFn: (wanted: object | null) => api<MyBooking>(`${path}/pickup`, wanted ? { method: 'PUT', body: JSON.stringify(wanted) } : { method: 'DELETE' }),
    onSuccess: (changed) => {
      queries.setQueryData([path], changed);
      setPlace(changed.pickup?.place ?? '');
      setAddress(changed.pickup?.address ?? '');
      setChanging(false);
    },
    // Too late, or the provider changed the places: show what is true now.
    onError: onRefused,
  });
  const open = !!pickupOpenUntil;
  if (!pickup && !(open && offered.length > 0)) return null;
  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const chosen = offered.find((one) => one.place === place);
    if (chosen) save.mutate({ ...chosen, address: address.trim() });
  };
  return (
    <section className="space-y-4">
      <h3 className="text-xl">{t('pickup.title')}</h3>
      {pickup ? (
        <p>
          <span className="inline-block font-medium first-letter:uppercase">{formatDateTime(pickup.at, language)}</span><br />
          <bdi>{pickup.place}</bdi>{pickup.address && <><br /><bdi>{pickup.address}</bdi></>}
        </p>
      ) : <p>{t('pickup.none')}</p>}
      {open && (
        <>
          <p className="text-sm text-muted">{t('pickup.until', { date: formatDateTime(pickupOpenUntil, language) })}</p>
          {changing ? (
            <form onSubmit={onSubmit} className="space-y-4">
              <PickupChoice offered={offered} startAt={booking.sessionStartAt} place={place} address={address} onPlace={setPlace} onAddress={setAddress} withMeetingPoint={false} />
              <div className="flex flex-wrap gap-3">
                <button className="button" disabled={save.isPending}>{t('pickup.save')}</button>
                <button type="button" className="button-quiet" onClick={() => { save.reset(); setChanging(false); }}>{t('common.cancel')}</button>
              </div>
            </form>
          ) : (
            <div className="flex flex-wrap gap-3">
              {offered.length > 0 && <button type="button" className="button-quiet" onClick={() => setChanging(true)}>{t(pickup ? 'pickup.change' : 'pickup.add')}</button>}
              {pickup && <ConfirmDialog action={t('pickup.remove')} question={t('pickup.removeHint')} disabled={save.isPending} onConfirm={() => save.mutate(null)} />}
            </div>
          )}
        </>
      )}
      <Failure error={save.error} />
    </section>
  );
}
