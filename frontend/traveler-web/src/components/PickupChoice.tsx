import { useTranslation } from 'react-i18next';
import type { PickupPlace } from '@shared/api/types';
import { formatDateTime } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

/** Coming to the meeting point is a choice of its own, so it differs from a place that is no longer offered. */
export const meetingPoint = '-';

interface Props {
  offered: PickupPlace[];
  /** Of the outing. */
  startAt: string;
  place: string;
  address: string;
  onPlace: (place: string) => void;
  onAddress: (address: string) => void;
  /** A booking that already has a pickup removes it with a button of its own. */
  withMeetingPoint?: boolean;
}

/** Where the traveler is fetched. The time comes from the place that was chosen. */
export function PickupChoice({ offered, startAt, place, address, onPlace, onAddress, withMeetingPoint = true }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const chosen = offered.find((one) => one.place === place);
  const comes = withMeetingPoint && place === meetingPoint;
  return (
    <div className="space-y-4">
      <label className="block"><span className="mb-1 block">{t('pickup.where')}</span>
        <select required value={chosen || comes ? place : ''} onChange={(event) => onPlace(event.target.value)} className="input">
          <option value="" disabled>{t('pickup.choose')}</option>
          {withMeetingPoint && <option value={meetingPoint}>{t('pickup.meetingPoint')}</option>}
          {offered.map((one) => <option key={one.place} value={one.place}>{`${one.place} — ${t('pickup.before', { minutes: one.minutesBefore })}`}</option>)}
        </select>
      </label>
      {chosen && <p role="status" className="font-medium first-letter:uppercase">{formatDateTime(new Date(Date.parse(startAt) - chosen.minutesBefore * 60_000).toISOString(), language)}</p>}
      {chosen && (
        <label className="block"><span className="mb-1 block">{t('pickup.address')}</span>
          <input required maxLength={300} dir="auto" autoComplete="off" value={address} onChange={(event) => onAddress(event.target.value)} className="input" />
          <span className="mt-1 block text-sm text-muted">{t('pickup.privacy')}</span>
        </label>
      )}
    </div>
  );
}
