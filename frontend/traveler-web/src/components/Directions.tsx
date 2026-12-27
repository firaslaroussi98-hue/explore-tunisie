import { useTranslation } from 'react-i18next';

/** Only links: no map service learns anything before somebody opens one. */
export function Directions({ latitude, longitude }: { latitude: number; longitude: number }) {
  const { t } = useTranslation();
  const maps = [
    ['Google Maps', `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`],
    ['OpenStreetMap', `https://www.openstreetmap.org/?mlat=${latitude}&mlon=${longitude}#map=16/${latitude}/${longitude}`],
  ] as const;
  return (
    <p className="flex flex-wrap items-center gap-x-6">
      <span>{t('activity.directions')}</span>
      {maps.map(([name, address]) => (
        <a key={name} className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" href={address} target="_blank" rel="noreferrer">
          <bdi>{name}</bdi><span className="sr-only"> {t('common.newTab')}</span>
        </a>
      ))}
    </p>
  );
}
