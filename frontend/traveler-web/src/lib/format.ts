const localeByLanguage: Record<string, string> = {
  en: 'en-TN',
  fr: 'fr-TN',
  ar: 'ar-TN',
};

export function formatMoney(amount: number, currency: string, language = 'en'): string {
  return new Intl.NumberFormat(localeByLanguage[language] ?? 'en', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(amount);
}

export function formatPrice(amount: number, currency = 'TND', language = 'en'): string {
  return formatMoney(amount, currency, language);
}
