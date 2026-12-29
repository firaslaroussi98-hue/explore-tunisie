import { expect, it } from 'vitest';
import type { ActivityContent } from '@shared/api/types';
import { isReady, missingFacts, missingTexts, toForm, toRequest } from './activityForm';

const french = { title: 'Kayak', summary: 'Court', description: 'Long', meetingPoint: 'Port' };
const content: ActivityContent = {
  categoryId: 'c', destinationId: 'd', durationMinutes: 150, minParticipants: 1, maxParticipants: 8, priceAmount: 45500,
  latitude: 37.05, longitude: 11.01, tags: ['sea'], cancellationPolicy: 'FLEXIBLE', languages: ['FR'],
  originalLanguage: 'FR', texts: { FR: french }, photos: ['p1'],
};

it('sends back what it received, with the values that have no field', () => {
  const request = toRequest(toForm(content, 'en'), content, 3);
  expect(request).toEqual({ ...content, version: 3, texts: { FR: french, AR: {}, EN: {} } });
});

it('can move and remove the position', () => {
  const form = toForm(content, 'fr');
  expect(toRequest({ ...form, latitude: '37.0612345678' }, content, 1)).toMatchObject({ latitude: 37.061235, longitude: 11.01 });
  const removed = toRequest({ ...form, latitude: '', longitude: '' }, content, 1);
  expect([removed.latitude, removed.longitude]).toEqual([undefined, undefined]);
});

it('never turns half a price into another price', () => {
  const form = toForm(content, 'fr');
  expect(toRequest({ ...form, price: '45,' }, content, 1).priceAmount).toBeUndefined();
  expect(isReady({ ...form, price: '0' })).toBe(false);
});

it('opens a new draft with empty fields, not with zeros', () => {
  const nothing = { durationMinutes: null, minParticipants: null, maxParticipants: null, priceAmount: null, cancellationPolicy: null };
  const form = toForm({ ...content, ...nothing } as unknown as ActivityContent, 'fr');
  expect([form.hours, form.minutes, form.minParticipants, form.maxParticipants, form.price, form.cancellationPolicy]).toEqual(Array(6).fill(''));
});

it('needs a translation to be complete or absent', () => {
  const form = toForm({ ...content, texts: { FR: { ...french, included: 'Gilet' } } }, 'fr');
  expect(isReady(form)).toBe(true);
  const started = { ...form, texts: { ...form.texts, EN: { ...french } } };
  expect(missingTexts(started, 'EN')).toEqual(['included']);
  expect(isReady(started)).toBe(false);
});

const day = 1440;
const trip: ActivityContent = {
  ...content, durationMinutes: 2 * day + 480, cancellationPolicy: 'TRIP', trip: { nights: 2, meals: [['DINNER'], ['BREAKFAST', 'LUNCH'], []] },
  bookingNoticeHours: 72, pickup: [{ place: 'Douz', minutesBefore: 30 }],
  texts: { FR: { ...french, lodging: 'Un camp', programme: ['Route', 'Dunes', 'Retour'] } },
};

it('sends a trip with nights back as it was', () => {
  const { trip: { nights, meals } = {}, ...rest } = trip;
  expect(toRequest(toForm(trip, 'fr'), trip, 2)).toMatchObject({ ...rest, nights, meals, version: 2 });
  expect(isReady(toForm(trip, 'fr'))).toBe(true);
});

it('keeps only the days that a shorter trip has, and nothing of a trip without nights', () => {
  const form = toForm(trip, 'fr');
  const shorter = toRequest({ ...form, nights: '1' }, trip, 1);
  expect([shorter.meals, shorter.texts?.FR?.programme]).toEqual([[['DINNER'], ['BREAKFAST', 'LUNCH']], ['Route', 'Dunes']]);
  const none = toRequest({ ...form, nights: '0' }, trip, 1);
  expect([none.nights, none.meals, none.cancellationPolicy, none.texts?.FR?.lodging, none.texts?.FR?.programme]).toEqual(Array(5).fill(undefined));
  expect(toRequest({ ...form, nights: '3' }, trip, 1).texts?.FR?.programme).toEqual(['Route', 'Dunes', 'Retour', '']);
});

it('wants each day and the place to sleep in every language, and a length that fits the nights', () => {
  const form = toForm(trip, 'fr');
  expect(missingTexts({ ...form, nights: '3' }, 'FR')).toEqual(['programme']);
  expect(missingTexts({ ...form, texts: { ...form.texts, EN: { ...french, lodging: 'A camp' } } }, 'EN')).toEqual(['programme']);
  expect(missingFacts({ ...form, hours: '80' })).toEqual(['nightsFit']);
  expect(missingFacts({ ...toForm(content, 'fr'), hours: '24' })).toEqual(['nights']);
});

it('leaves out an empty line of the pickup places', () => {
  const form = toForm(content, 'fr');
  expect(toRequest({ ...form, pickup: [{ place: ' ', minutesBefore: '' }] }, content, 1).pickup).toBeUndefined();
  expect(toRequest({ ...form, pickup: [{ place: 'Douz', minutesBefore: '0' }] }, content, 1).pickup).toEqual([{ place: 'Douz', minutesBefore: 0 }]);
});
