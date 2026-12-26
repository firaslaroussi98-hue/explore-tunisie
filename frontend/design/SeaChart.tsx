import { bounds, land } from './coast';
import { outings, words, type Shown } from './data';

const x = (longitude: number) => ((longitude - bounds.west) / (bounds.east - bounds.west)) * bounds.width;
const y = (latitude: number) => ((bounds.north - latitude) / (bounds.north - bounds.south)) * bounds.height;
const percent = (at: [number, number]) => ({ left: `${x(at[0]) / bounds.width * 100}%`, top: `${y(at[1]) / bounds.height * 100}%` });
const steps = (from: number, to: number, step: number) =>
  Array.from({ length: Math.ceil((to - from) / step) }, (_, index) => from + index * step);

const places: { fr: string; ar: string; at: [number, number]; kind: 'sea' | 'land'; small?: boolean }[] = [
  { fr: 'El Haouaria', ar: 'الهوارية', at: [11.008, 37.035], kind: 'land', small: true },
  { fr: 'Zembra', ar: 'زمبرة', at: [10.806, 37.104], kind: 'sea', small: true },
  { fr: 'Cap Bon', ar: 'الرأس الطيب', at: [11.085, 37.108], kind: 'sea' },
  { fr: 'Sidi Daoud', ar: 'سيدي داود', at: [10.95, 37.014], kind: 'land' },
  { fr: 'Kerkouane', ar: 'كركوان', at: [11.06, 36.96], kind: 'land' },
  { fr: 'Golfe de Tunis', ar: 'خليج تونس', at: [10.85, 37.055], kind: 'sea' },
];

interface Props { language: Shown; href: string; only?: number }

/** The real coast, with the scale along its edge that every nautical chart has: one bar is one minute of arc. */
export function SeaChart({ language, href, only }: Props) {
  const minute = 1 / 60;
  const shown = outings.filter((outing) => only === undefined || outing.id === only);
  return (
    <figure>
      <div dir="ltr" className="@container relative border border-ink bg-water font-chart" style={{ aspectRatio: `${bounds.width} / ${bounds.height}` }}>
        <svg viewBox={`0 0 ${bounds.width} ${bounds.height}`} className="absolute inset-0 size-full" aria-hidden="true">
          <defs><clipPath id="frame"><rect width={bounds.width} height={bounds.height} /></clipPath></defs>
          <g clipPath="url(#frame)">
            {steps(10.8, bounds.east, 0.1).map((longitude) => <path key={longitude} d={`M${x(longitude)} 0V${bounds.height}`} stroke="#16283a" strokeOpacity=".18" />)}
            {steps(37, bounds.north, 0.1).map((latitude) => <path key={latitude} d={`M0 ${y(latitude)}H${bounds.width}`} stroke="#16283a" strokeOpacity=".18" />)}
            <path d={land} fill="none" stroke="#b5d6e8" strokeWidth="46" strokeLinejoin="round" />
            <path d={land} fill="none" stroke="#9cc8df" strokeWidth="18" strokeLinejoin="round" />
            <path d={land} fill="#f4e6bb" stroke="#16283a" strokeWidth="1.6" strokeLinejoin="round" />
            <rect width={bounds.width} height="12" fill="#fff" /><rect width="12" height={bounds.height} fill="#fff" />
            {steps(Math.ceil(bounds.west / minute) * minute, bounds.east, minute * 2).map((longitude) =>
              <rect key={longitude} x={x(longitude)} width={x(bounds.west + minute)} height="12" fill="#16283a" />)}
            {steps(Math.ceil(bounds.south / minute) * minute, bounds.north, minute * 2).map((latitude) =>
              <rect key={latitude} y={y(latitude + minute)} width="12" height={y(bounds.north - minute)} fill="#16283a" />)}
          </g>
        </svg>
        {places.map((place) => (
          <span key={place.fr} lang={language} style={percent(place.at)}
                className={`absolute -translate-x-1/2 -translate-y-1/2 whitespace-nowrap font-name leading-none ${place.kind === 'sea' ? 'text-sea' : 'text-ink'} ${place.small ? 'text-base @xl:text-2xl' : 'hidden text-xl @xl:block'}`}>
            {place[language]}
          </span>
        ))}
        {shown.map((outing) => (
          <a key={outing.id} href={href} style={percent(outing.at)} aria-label={`${outing.id}. ${outing.title[language]}`}
             className="absolute grid size-7 -translate-x-1/2 -translate-y-1/2 place-items-center rounded-full border-2 border-mark bg-white text-sm font-semibold text-mark hover:bg-mark hover:text-white @xl:size-9 @xl:text-base">
            {outing.id}
          </a>
        ))}
      </div>
      <figcaption className="mt-2 text-xs text-ink/75">{words[language].approx} · <bdi>© OpenStreetMap contributors</bdi></figcaption>
    </figure>
  );
}
