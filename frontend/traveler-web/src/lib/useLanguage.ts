import { useParams } from 'react-router';
import { defaultLanguage, isLanguage, type Language } from '@/i18n/languages';

export function useLanguage(): Language {
  const { lang } = useParams();
  return isLanguage(lang) ? lang : defaultLanguage;
}

type Named = { nameFr: string; nameAr: string; nameEn: string };
type Summarised = { summaryFr: string; summaryAr: string; summaryEn: string };

export function nameOf(item: Named, language: Language): string {
  return { fr: item.nameFr, ar: item.nameAr, en: item.nameEn }[language];
}

export function summaryOf(item: Summarised, language: Language): string {
  return { fr: item.summaryFr, ar: item.summaryAr, en: item.summaryEn }[language];
}
