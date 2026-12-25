export const languages = ['fr', 'ar', 'en'] as const;
export type Language = (typeof languages)[number];

export const defaultLanguage: Language = 'fr';
export const languageNames: Record<Language, string> = { fr: 'Français', ar: 'العربية', en: 'English' };

export function isLanguage(value: string | undefined): value is Language {
  return languages.some((language) => language === value);
}

export function directionOf(language: Language): 'rtl' | 'ltr' {
  return language === 'ar' ? 'rtl' : 'ltr';
}

/** First supported language in an Accept-Language header, which lists them by preference. */
export function preferredLanguage(header: string | null): Language {
  const wanted = (header ?? '').split(',').map((part) => part.trim().slice(0, 2).toLowerCase());
  return wanted.find(isLanguage) ?? defaultLanguage;
}

/** The same page in another language. */
export function translatedPath(pathname: string, language: Language): string {
  return pathname.replace(/^\/[^/]+/, `/${language}`);
}
