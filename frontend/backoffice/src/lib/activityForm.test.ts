import { expect, it } from 'vitest';
import type { ActivityContent } from '@shared/api/types';
import { isReady, missingTexts, toForm, toRequest } from './activityForm';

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

it('never turns half a price into another price', () => {
  const form = toForm(content, 'fr');
  expect(toRequest({ ...form, price: '45,' }, content, 1).priceAmount).toBeUndefined();
  expect(isReady({ ...form, price: '0' })).toBe(false);
});

it('needs a translation to be complete or absent', () => {
  const form = toForm({ ...content, texts: { FR: { ...french, included: 'Gilet' } } }, 'fr');
  expect(isReady(form)).toBe(true);
  const started = { ...form, texts: { ...form.texts, EN: { ...french } } };
  expect(missingTexts(started, 'EN')).toEqual(['included']);
  expect(isReady(started)).toBe(false);
});
