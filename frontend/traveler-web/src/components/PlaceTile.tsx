import { Link } from 'react-router';
import { PlacePhoto } from '@/components/PlacePhoto';
import type { Destination } from '@shared/api/types';
import { nameOf, summaryOf } from '@shared/names';
import { picturesOf } from '@shared/places';
import { useLanguage } from '@shared/useLanguage';

/** Destinations next to each other, for a page with many of them. One without a photo keeps the colour of the sea. */
export function PlaceGrid({ destinations }: { destinations: Destination[] }) {
  const language = useLanguage();
  return (
    <ul className="grid gap-x-6 gap-y-10 sm:grid-cols-2 lg:grid-cols-3">
      {destinations.map((destination) => {
        const { home } = picturesOf(destination);
        return (
          <li key={destination.id} className="group relative">
            <div className="aspect-4/3 overflow-hidden rounded-sm bg-surf">
              {home && <PlacePhoto picture={home} sizes="(min-width: 80rem) 25rem, (min-width: 64rem) 33vw, (min-width: 40rem) 50vw, 100vw" className="size-full object-cover" decorative />}
            </div>
            <h3 className="mt-4 text-xl sm:text-2xl">
              <Link className="after:absolute after:inset-0 group-hover:underline" to={`/${language}/destinations/${destination.slug}`}>{nameOf(destination, language)}</Link>
            </h3>
            <p className="mt-1 line-clamp-3 text-muted">{summaryOf(destination, language)}</p>
          </li>
        );
      })}
    </ul>
  );
}
