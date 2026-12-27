import type { Photo } from './api/types';
import { languages, type Language } from './languages';

/** The API writes languages in capitals. */
export type TextLanguage = 'FR' | 'AR' | 'EN';

export const textLanguage = (language: Language) => language.toUpperCase() as TextLanguage;
export const pageLanguage = (language: TextLanguage) => language.toLowerCase() as Language;
export const textLanguages = languages.map(textLanguage);

/** The text in the language of the page, or else the original, which the page then labels. */
export function textFor<T>(texts: Partial<Record<TextLanguage, T>> | undefined, original: TextLanguage, language: Language) {
  const wanted = textLanguage(language);
  const found = texts?.[wanted] ? wanted : original;
  return { text: texts?.[found], language: pageLanguage(found), isOriginal: found !== wanted };
}

const languageNames = new Map<Language, Intl.DisplayNames>();

/** "Italian" for IT, in the language of the page. */
export function spokenLanguage(code: string, language: Language): string {
  let names = languageNames.get(language);
  if (!names) languageNames.set(language, names = new Intl.DisplayNames([language], { type: 'language' }));
  return names.of(code.toLowerCase()) ?? code;
}

/** The copies of a photo with the widths the API makes, for the browser to choose from. */
export const photoWidths = (photo: Pick<Photo, 'small' | 'medium' | 'large'>) => `${photo.small} 480w, ${photo.medium} 800w, ${photo.large} 1600w`;
