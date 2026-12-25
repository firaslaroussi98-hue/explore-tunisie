import { describe, expect, it } from 'vitest';
import ar from './ar.json';
import en from './en.json';
import fr from './fr.json';
import { directionOf, preferredLanguage, translatedPath } from './languages';

function entries(node: object, prefix = ''): [string, string][] {
  return Object.entries(node).flatMap(([key, value]) =>
    typeof value === 'string' ? [[prefix + key, value] as [string, string]] : entries(value, `${prefix}${key}.`),
  );
}
const variables = (text: string) => (text.match(/{{\w+}}/g) ?? []).sort();

describe('translations', () => {
  it.each([['ar', ar], ['en', en]])('%s has the same keys and variables as French', (_, translation) => {
    const french = new Map(entries(fr));
    const other = new Map(entries(translation));
    expect([...other.keys()].sort()).toEqual([...french.keys()].sort());
    for (const [key, text] of french) {
      expect(other.get(key), key).toBeTruthy();
      expect(variables(other.get(key)!), key).toEqual(variables(text));
    }
  });
});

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
