import type { Language } from '../languages';

/**
 * What the site shows of a destination besides the texts of the API: photos with their credits, and a chart.
 * A new destination needs a new folder with the slug of the destination, and no code. Without a folder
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

export function isOnChart({ bounds }: Place, latitude: number, longitude: number): boolean {
  return longitude >= bounds.west && longitude <= bounds.east && latitude >= bounds.south && latitude <= bounds.north;
}
