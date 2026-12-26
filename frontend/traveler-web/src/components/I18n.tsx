import { useMemo, type ReactNode } from 'react';
import { I18nextProvider } from 'react-i18next';
import { createI18n } from '@/i18n';
import type { Language } from '@shared/languages';

export function I18n({ language, siteName, children }: { language: Language; siteName: string; children: ReactNode }) {
  const instance = useMemo(() => createI18n(language, siteName), [language, siteName]);
  return <I18nextProvider i18n={instance}>{children}</I18nextProvider>;
}
