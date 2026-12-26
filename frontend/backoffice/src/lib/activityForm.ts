import { textLanguage, textLanguages, type TextLanguage } from '@shared/activity';
import type { ActivityContent, ActivityText, SaveActivity } from '@shared/api/types';
import { parseDinars, toDinars } from '@shared/format';
import type { Language } from '@shared/languages';

/** The limits are the ones of catalog-service, which checks them again. */
export const textFields = [
  { name: 'title', required: true, rows: 1, max: 120 },
  { name: 'summary', required: true, rows: 2, max: 300 },
  { name: 'description', required: true, rows: 8, max: 5000 },
  { name: 'meetingPoint', required: true, rows: 1, max: 300 },
  { name: 'included', required: false, rows: 3, max: 2000 },
  { name: 'excluded', required: false, rows: 3, max: 2000 },
  { name: 'requirements', required: false, rows: 3, max: 2000 },
] as const;
export const policies = ['FLEXIBLE', 'MODERATE', 'STRICT'] as const;
export const spokenLanguages = ['AR', 'FR', 'EN', 'IT', 'DE', 'ES'] as const;
export const maxPhotos = 10;

/** What is typed, still as text: half a number must not disappear while somebody writes it. */
export interface ActivityForm {
  categoryId: string;
  destinationId: string;
  hours: string;
  minutes: string;
  minParticipants: string;
  maxParticipants: string;
  price: string;
  latitude: string;
  longitude: string;
  cancellationPolicy: string;
  languages: string[];
  originalLanguage: TextLanguage;
  texts: Record<TextLanguage, ActivityText>;
  photos: string[];
}

/** The service may also say null for what is missing. */
const number = (value: number | null | undefined) => (value == null ? '' : String(value));

export function toForm(content: ActivityContent | undefined, language: Language): ActivityForm {
  const minutes = content?.durationMinutes;
  return {
    categoryId: content?.categoryId ?? '',
    destinationId: content?.destinationId ?? '',
    hours: minutes == null ? '' : String(Math.floor(minutes / 60)),
    minutes: minutes == null ? '' : String(minutes % 60),
    minParticipants: number(content?.minParticipants),
    maxParticipants: number(content?.maxParticipants),
    price: content?.priceAmount == null ? '' : toDinars(content.priceAmount),
    latitude: number(content?.latitude),
    longitude: number(content?.longitude),
    cancellationPolicy: content?.cancellationPolicy ?? '',
    languages: content?.languages ?? [],
    originalLanguage: content?.originalLanguage ?? textLanguage(language),
    texts: { FR: { ...content?.texts.FR }, AR: { ...content?.texts.AR }, EN: { ...content?.texts.EN } },
    photos: content?.photos ?? [],
  };
}

/** Tags have no field here, so they are sent back as they were. */
export function toRequest(form: ActivityForm, before: ActivityContent | undefined, version: number | undefined): SaveActivity {
  const typed = (value: string) => (value.trim() ? Number(value) : undefined);
  // Six decimals are ten centimetres, and all that the service accepts.
  const degrees = (value: string) => (value.trim() ? Number(Number(value).toFixed(6)) : undefined);
  const duration = (typed(form.hours) ?? 0) * 60 + (typed(form.minutes) ?? 0);
  return {
    version,
    categoryId: form.categoryId,
    destinationId: form.destinationId,
    durationMinutes: duration || undefined,
    minParticipants: typed(form.minParticipants),
    maxParticipants: typed(form.maxParticipants),
    priceAmount: parseDinars(form.price) || undefined,
    latitude: degrees(form.latitude),
    longitude: degrees(form.longitude),
    tags: before?.tags,
    cancellationPolicy: (form.cancellationPolicy || undefined) as SaveActivity['cancellationPolicy'],
    languages: form.languages as SaveActivity['languages'],
    originalLanguage: form.originalLanguage,
    texts: form.texts,
    photos: form.photos,
  };
}

const filled = (text: ActivityText, name: keyof ActivityText) => !!text[name]?.trim();

/** Fields that a language still needs. A translation needs what the original has; an empty one needs nothing. */
export function missingTexts(form: ActivityForm, language: TextLanguage): (typeof textFields)[number]['name'][] {
  const text = form.texts[language];
  const isOriginal = language === form.originalLanguage;
  if (!isOriginal && !textFields.some(({ name }) => filled(text, name))) return [];
  return textFields
    .filter(({ name, required }) => (required || (!isOriginal && filled(form.texts[form.originalLanguage], name))) && !filled(text, name))
    .map(({ name }) => name);
}

/** Facts that staff need before they can look at it. */
export function missingFacts(form: ActivityForm): string[] {
  const request = toRequest(form, undefined, undefined);
  return [
    !request.durationMinutes && 'duration',
    !(request.minParticipants && request.maxParticipants) && 'group',
    !request.priceAmount && 'price',
    !request.cancellationPolicy && 'cancellationPolicy',
    form.languages.length === 0 && 'languages',
    form.photos.length === 0 && 'photos',
  ].filter((name) => name !== false);
}

export function isReady(form: ActivityForm): boolean {
  return missingFacts(form).length === 0 && textLanguages.every((language) => missingTexts(form, language).length === 0);
}
