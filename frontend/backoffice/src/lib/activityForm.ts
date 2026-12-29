import { textLanguage, textLanguages, type TextLanguage } from '@shared/activity';
import type { ActivityContent, ActivityText, Meal, SaveActivity } from '@shared/api/types';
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
/** Only for a trip with nights. The programme has one text for each day. */
export const tripFields = [
  { name: 'lodging', required: true, rows: 2, max: 2000 },
  { name: 'programme', required: true, rows: 3, max: 2000 },
] as const;
type TextName = (typeof textFields | typeof tripFields)[number]['name'];
export const policies = ['FLEXIBLE', 'MODERATE', 'STRICT', 'TRIP'] as const;
export const meals = ['BREAKFAST', 'LUNCH', 'DINNER'] as const;
/** Hours before the start. The first is the usual one. */
export const notices = [12, 24, 48, 72, 120, 168, 336] as const;
export const maxNights = 29;
export const maxPickupPlaces = 20;
const day = 24 * 60;
export const spokenLanguages = ['AR', 'FR', 'EN', 'IT', 'DE', 'ES'] as const;
export const maxPhotos = 10;

/** What is typed, still as text: half a number must not disappear while somebody writes it. */
export interface ActivityForm {
  categoryId: string;
  destinationId: string;
  hours: string;
  minutes: string;
  nights: string;
  /** What is included on each day. It may have more days than the trip, after nights were taken away. */
  meals: Meal[][];
  notice: string;
  pickup: { place: string; minutesBefore: string }[];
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

export const nightsOf = (form: Pick<ActivityForm, 'nights'>) => Math.min(maxNights, Math.max(0, Math.trunc(Number(form.nights)) || 0));
/** One entry for each day of the trip. */
export const perDay = <T>(form: Pick<ActivityForm, 'nights'>, values: readonly T[] | null | undefined, empty: T): T[] =>
  nightsOf(form) === 0 ? [] : Array.from({ length: nightsOf(form) + 1 }, (_, index) => values?.[index] ?? empty);

/** The service may also say null for what is missing. */
const number = (value: number | null | undefined) => (value == null ? '' : String(value));

export function toForm(content: ActivityContent | undefined, language: Language): ActivityForm {
  const minutes = content?.durationMinutes;
  return {
    categoryId: content?.categoryId ?? '',
    destinationId: content?.destinationId ?? '',
    hours: minutes == null ? '' : String(Math.floor(minutes / 60)),
    minutes: minutes == null ? '' : String(minutes % 60),
    nights: number(content?.trip?.nights),
    meals: content?.trip?.meals ?? [],
    notice: number(content?.bookingNoticeHours),
    pickup: content?.pickup?.map(({ place, minutesBefore }) => ({ place, minutesBefore: String(minutesBefore) })) ?? [],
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
  const nights = nightsOf(form);
  const ofThisTrip = ({ lodging, programme, ...text }: ActivityText): ActivityText =>
    nights === 0 ? text : { ...text, lodging, programme: programme && perDay(form, programme, '') };
  const pickup = form.pickup.filter(({ place }) => place.trim())
    .map(({ place, minutesBefore }) => ({ place, minutesBefore: Number(minutesBefore) }));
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
    cancellationPolicy: (nights === 0 && form.cancellationPolicy === 'TRIP' ? undefined : form.cancellationPolicy || undefined) as SaveActivity['cancellationPolicy'],
    languages: form.languages as SaveActivity['languages'],
    originalLanguage: form.originalLanguage,
    texts: { FR: ofThisTrip(form.texts.FR), AR: ofThisTrip(form.texts.AR), EN: ofThisTrip(form.texts.EN) },
    photos: form.photos,
    nights: nights || undefined,
    meals: nights === 0 ? undefined : perDay(form, form.meals, []),
    bookingNoticeHours: typed(form.notice),
    pickup: pickup.length > 0 ? pickup : undefined,
  };
}

const filled = (text: ActivityText, name: Exclude<TextName, 'programme'>) => !!text[name]?.trim();
/** Whether something is written, also when it is not complete. */
export const started = (form: ActivityForm, language: TextLanguage) => {
  const text = form.texts[language];
  return textFields.some(({ name }) => filled(text, name))
    || (nightsOf(form) > 0 && (filled(text, 'lodging') || perDay(form, text.programme, '').some((written) => written.trim())));
};

/** Fields that a language still needs. A translation needs what the original has; an empty one needs nothing. */
export function missingTexts(form: ActivityForm, language: TextLanguage): TextName[] {
  const text = form.texts[language];
  const isOriginal = language === form.originalLanguage;
  if (!isOriginal && !started(form, language)) return [];
  const missing: TextName[] = textFields
    .filter(({ name, required }) => (required || (!isOriginal && filled(form.texts[form.originalLanguage], name))) && !filled(text, name))
    .map(({ name }) => name);
  if (nightsOf(form) > 0) {
    if (!filled(text, 'lodging')) missing.push('lodging');
    if (perDay(form, text.programme, '').some((written) => !written.trim())) missing.push('programme');
  }
  return missing;
}

/** Friday evening to Saturday morning is one night, and so is Friday morning to Saturday evening. */
const fits = (minutes: number, nights: number) => Math.abs(minutes - nights * day) < day;

/** Facts that staff need before they can look at it. */
export function missingFacts(form: ActivityForm): string[] {
  const request = toRequest(form, undefined, undefined);
  const { durationMinutes: minutes, nights = 0 } = request;
  return [
    !minutes && 'duration',
    !!minutes && !fits(minutes, nights) && (nights === 0 ? 'nights' : 'nightsFit'),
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
