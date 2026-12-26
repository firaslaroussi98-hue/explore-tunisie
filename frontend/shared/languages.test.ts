import { describe, expect, it } from 'vitest';
import { directionOf, preferredLanguage, translatedPath } from './languages';

describe('language choice', () => {
  it('follows the browser and falls back to French', () => {
    expect(preferredLanguage('ar-TN,ar;q=0.9,en;q=0.8')).toBe('ar');
    expect(preferredLanguage('de-DE,en;q=0.7')).toBe('en');
    expect(preferredLanguage('de')).toBe('fr');
    expect(preferredLanguage(null)).toBe('fr');
  });

  it('keeps the page when the language changes', () => {
    expect(translatedPath('/fr/destinations/el-haouaria', 'ar')).toBe('/ar/destinations/el-haouaria');
    expect(translatedPath('/fr', 'en')).toBe('/en');
  });

  it('is right-to-left only in Arabic', () => {
    expect([directionOf('ar'), directionOf('fr'), directionOf('en')]).toEqual(['rtl', 'ltr', 'ltr']);
  });
});
