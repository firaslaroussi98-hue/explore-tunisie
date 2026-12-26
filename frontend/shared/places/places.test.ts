import { expect, it } from 'vitest';
import { apart } from '../components/SeaChart';
import { isOnChart, placeOf, places } from '.';

it.each(places.map((place) => [place.slug, place] as const))('%s has every photo it names, with its author', (_, place) => {
  const { home, cover, wide, more } = place.photos;
  for (const name of [home, cover, wide, ...more]) {
    const picture = place.picture(name);
    expect(picture.srcSet.split(', ')).toHaveLength(3);
    expect(picture.author && picture.licenceUrl && picture.source).toBeTruthy();
    expect(picture.alt.fr && picture.alt.ar && picture.alt.en).toBeTruthy();
  }
  expect(place.picture(home).tall && place.picture(cover).tall, 'upright photos for phones').toBeTruthy();
  expect(place.names.every((name) => isOnChart(place, name.latitude, name.longitude))).toBe(true);
});

it('knows what is on a chart', () => {
  const place = placeOf('el-haouaria')!;
  expect(isOnChart(place, 37.05, 11.01)).toBe(true);
  expect(isOnChart(place, 36.8, 10.18)).toBe(false);
  expect(placeOf('unknown')).toBeUndefined();
});

it('moves marks of the same place apart, and only those', () => {
  const marks = apart([{ x: 50, y: 50 }, { x: 50, y: 50 }, { x: 51, y: 50 }, { x: 20, y: 20 }], 0.7);
  expect(marks[0]).toEqual({ x: 50, y: 50 });
  expect(marks[3]).toEqual({ x: 20, y: 20 });
  for (const [index, one] of marks.entries()) {
    for (const other of marks.slice(index + 1)) {
      expect(Math.hypot(one.x - other.x, (one.y - other.y) * 0.7)).toBeGreaterThanOrEqual(7.9);
    }
  }
});

it('never lets two marks overlap on a phone', () => {
  const chartWidth = 320, markWidth = 28, ratio = 0.7;
  const marks = apart([{ x: 50, y: 50 }, { x: 50, y: 50 }, { x: 53, y: 48 }, { x: 45, y: 52 }, { x: 50, y: 50 }], ratio);
  const distances = marks.flatMap((a, i) => marks.slice(i + 1).map((b) => (Math.hypot(a.x - b.x, (a.y - b.y) * ratio) / 100) * chartWidth));
  expect(Math.min(...distances)).toBeGreaterThanOrEqual(markWidth);
});
