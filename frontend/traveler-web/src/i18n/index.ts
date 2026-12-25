import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import { resources } from './resources';

export const supportedLanguages = ['en', 'fr', 'ar'] as const;
export type SupportedLanguage = (typeof supportedLanguages)[number];

export function applyDirection(language: string): void {
  document.documentElement.lang = language;
  document.documentElement.dir = language === 'ar' ? 'rtl' : 'ltr';
}

function initialLanguage(): SupportedLanguage {
  const stored = localStorage.getItem('etx.lang');
  if (stored && (supportedLanguages as readonly string[]).includes(stored)) {
    return stored as SupportedLanguage;
  }
  return 'en';
}

const initial = initialLanguage();

void i18n.use(initReactI18next).init({
  resources,
  lng: initial,
  fallbackLng: 'en',
  interpolation: { escapeValue: false },
});

i18n.on('languageChanged', (language) => {
  localStorage.setItem('etx.lang', language);
  applyDirection(language);
});

applyDirection(initial);

export default i18n;
