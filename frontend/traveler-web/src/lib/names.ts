import type { Language } from '@shared/languages';

type Named = { nameFr: string; nameAr: string; nameEn: string };
type Summarised = { summaryFr: string; summaryAr: string; summaryEn: string };

export function nameOf(item: Named, language: Language): string {
  return { fr: item.nameFr, ar: item.nameAr, en: item.nameEn }[language];
}

export function summaryOf(item: Summarised, language: Language): string {
  return { fr: item.summaryFr, ar: item.summaryAr, en: item.summaryEn }[language];
}
