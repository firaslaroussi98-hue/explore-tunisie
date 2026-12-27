import { photoWidths } from '../activity';
import type { Destination } from '../api/types';
import type { Language } from '../languages';

/**
 * What the site itself brings for a destination: a drawn chart, and first photos with their credits. The photos that
 * administrators add take the place of these. A folder with the slug of the destination needs no code. Without one
 * its pages still work, with less to look at.
 */
type Words = Record<Language, string>;

interface PlacePhoto {
  width: number;
  height: number;
  alt: Words;
  title: string;
  author: string;
  licence: string;
  licenceUrl: string;
  source: string;
}

interface PlaceFile {
  /** Edges of chart.svg in degrees. */
  bounds: { west: number; south: number; east: number; north: number };
  names: (Words & { longitude: number; latitude: number; kind: 'land' | 'sea'; always?: boolean })[];
  photos: { home: string; cover: string; wide: string; more: string[] };
  credits: Record<string, PlacePhoto>;
}

export interface Picture extends PlacePhoto {
  name: string;
  src: string;
  srcSet: string;
  /** Upright, for the top of a page on a phone: sharper and lighter than cutting a wide one. */
  tall?: string;
}

/** What a page needs to show a photo, wherever it comes from. */
export type Shown = Pick<Picture, 'src' | 'srcSet' | 'alt'> & Partial<Pick<Picture, 'width' | 'height' | 'tall'>>;

export interface Place extends PlaceFile {
  slug: string;
  chart: string;
  picture: (name: string) => Picture;
}

const files = import.meta.glob<PlaceFile>('./*/place.json', { eager: true, import: 'default' });
const addresses = import.meta.glob<string>('./*/*.{webp,avif,svg}', { eager: true, query: '?url', import: 'default' });
const widths = [640, 1080, 1600];

function open(slug: string, file: PlaceFile): Place {
  const address = (name: string) => {
    const found = addresses[`./${slug}/${name}`];
    if (!found) throw new Error(`Missing file ${slug}/${name}`);
    return found;
  };
  return {
    ...file,
    slug,
    chart: address('chart.svg'),
    picture: (name) => ({
      ...file.credits[name]!,
      name,
      src: address(`${name}-1080.webp`),
      tall: addresses[`./${slug}/${name}-tall.avif`],
      srcSet: widths.map((width) => `${address(`${name}-${width}.webp`)} ${width}w`).join(', '),
    }),
  };
}

export const places: Place[] = Object.entries(files).map(([path, file]) => open(path.split('/')[1]!, file));

export const placeOf = (slug: string | undefined) => places.find((place) => place.slug === slug);

/** The photos of a destination by their use. Those of the administrators come first, in their order; without any, the ones of the site. */
export function picturesOf({ slug, photos }: Destination): { home?: Shown; cover?: Shown; wide?: Shown; more: Shown[] } {
  if (photos.length > 0) {
    const [first, ...more] = photos.map((photo): Shown => ({
      src: photo.medium, srcSet: photoWidths(photo), alt: { fr: photo.altFr, ar: photo.altAr, en: photo.altEn },
    }));
    return { home: first, cover: first, wide: more[0] ?? first, more };
  }
  const place = placeOf(slug);
  if (!place) return { more: [] };
  const { home, cover, wide, more } = place.photos;
  return { home: place.picture(home), cover: place.picture(cover), wide: place.picture(wide), more: more.map(place.picture) };
}

export function isOnChart({ bounds }: Place, latitude: number, longitude: number): boolean {
  return longitude >= bounds.west && longitude <= bounds.east && latitude >= bounds.south && latitude <= bounds.north;
}
