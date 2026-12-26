import type { MouseEvent } from 'react';
import { Link } from 'react-router';
import type { Language } from '../languages';
import { isOnChart, type Place } from '../places';

export interface Mark {
  id: string;
  latitude: number;
  longitude: number;
  /** What the mark is, for people who cannot see it. */
  label: string;
  /** Shown inside the mark. */
  number?: number;
  to?: string;
}

interface Point { x: number; y: number }

/** Smallest distance between two marks, in percent of the width: 28 px marks do not overlap on a chart of 320 px. */
const gap = 9;

/** Several activities often start at the same port. Later marks move aside until none covers another. */
export function apart(points: Point[], ratio: number): Point[] {
  const placed: Point[] = [];
  for (const point of points) {
    const free = ({ x, y }: Point) => placed.every((other) => Math.hypot(x - other.x, (y - other.y) * ratio) >= gap - 0.05);
    const candidates = [point];
    for (let ring = 1; ring <= 4; ring++) {
      for (let step = 0; step < 8 * ring; step++) {
        const angle = (step / (8 * ring)) * 2 * Math.PI;
        candidates.push({ x: point.x + Math.cos(angle) * gap * ring, y: point.y + (Math.sin(angle) * gap * ring) / ratio });
      }
    }
    placed.push(candidates.find((one) => one.x > 3 && one.x < 97 && one.y > 4 && one.y < 96 && free(one)) ?? point);
  }
  return placed;
}

interface Props {
  place: Place;
  language: Language;
  marks: Mark[];
  onPick?: (latitude: number, longitude: number) => void;
}

/** The real coast, drawn like a nautical chart. It is one picture of ours: no map service sees the visitor. */
export function SeaChart({ place, language, marks, onPick }: Props) {
  const { bounds, chart, names } = place;
  // Degrees of longitude are shorter than degrees of latitude this far north.
  const ratio = ((bounds.north - bounds.south) / (bounds.east - bounds.west)) / Math.cos(((bounds.north + bounds.south) / 2) * Math.PI / 180);
  const toPoint = (latitude: number, longitude: number): Point => ({
    x: ((longitude - bounds.west) / (bounds.east - bounds.west)) * 100,
    y: ((bounds.north - latitude) / (bounds.north - bounds.south)) * 100,
  });
  const at = ({ x, y }: Point) => ({ left: `${x}%`, top: `${y}%` });
  const shown = marks.filter((mark) => isOnChart(place, mark.latitude, mark.longitude));
  const points = apart(shown.map((mark) => toPoint(mark.latitude, mark.longitude)), ratio);

  function pick(event: MouseEvent<HTMLDivElement>) {
    const box = event.currentTarget.getBoundingClientRect();
    const latitude = bounds.north - ((event.clientY - box.top) / box.height) * (bounds.north - bounds.south);
    const longitude = bounds.west + ((event.clientX - box.left) / box.width) * (bounds.east - bounds.west);
    onPick?.(Number(latitude.toFixed(5)), Number(longitude.toFixed(5)));
  }

  return (
    <figure>
      <div dir="ltr" onClick={onPick && pick} style={{ aspectRatio: 1 / ratio }}
           className={`@container relative border border-ink bg-water ${onPick ? 'cursor-crosshair' : ''}`}>
        <img src={chart} alt="" loading="lazy" className="absolute inset-0 size-full" />
        {names.map((name) => (
          <span key={name.fr} lang={language} dir="auto" style={at(toPoint(name.latitude, name.longitude))}
                className={`pointer-events-none absolute -translate-1/2 whitespace-nowrap font-chart leading-none ${name.kind === 'sea' ? 'text-sea' : 'text-ink'} ${name.always ? 'text-base @xl:text-2xl' : 'hidden text-xl @xl:block'}`}>
            {name[language]}
          </span>
        ))}
        {shown.map((mark, index) => {
          const look = 'absolute grid size-7 -translate-1/2 place-items-center rounded-full border-2 border-mark bg-white text-sm font-semibold text-mark @xl:size-9 @xl:text-base';
          const inside = mark.number ?? <span className="size-3 rounded-full bg-mark" />;
          return mark.to
            ? <Link key={mark.id} to={mark.to} style={at(points[index]!)} aria-label={mark.label} className={`${look} hover:bg-mark hover:text-white`}>{inside}</Link>
            : <span key={mark.id} role="img" aria-label={mark.label} style={at(points[index]!)} className={`${look} pointer-events-none`}>{inside}</span>;
        })}
      </div>
      <figcaption dir="ltr" className="mt-2 text-start text-xs text-muted">© <a className="underline" href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors</figcaption>
    </figure>
  );
}
