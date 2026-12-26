import { createInstance, type i18n } from 'i18next';
import { initReactI18next } from 'react-i18next';
import ar from './ar.json';
import en from './en.json';
import fr from './fr.json';
import type { Language } from '@shared/languages';

/** One instance per render: a shared one would mix languages between server requests. */
export function createI18n(language: Language, siteName: string): i18n {
  const instance = createInstance();
  void instance.use(initReactI18next).init({
    lng: language,
    fallbackLng: false,
    initAsync: false,
    resources: { ar: { translation: ar }, en: { translation: en }, fr: { translation: fr } },
    interpolation: { escapeValue: false, defaultVariables: { siteName } },
  });
  return instance;
}
