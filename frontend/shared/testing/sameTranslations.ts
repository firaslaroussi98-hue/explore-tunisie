import { expect } from 'vitest';

function entries(node: object, prefix = ''): [string, string][] {
  return Object.entries(node).flatMap(([key, value]) =>
    typeof value === 'string' ? [[prefix + key, value] as [string, string]] : entries(value, `${prefix}${key}.`),
  );
}
const variables = (text: string) => (text.match(/{{\w+}}/g) ?? []).sort();

export function expectSameTranslations(reference: object, translation: object) {
  const expected = new Map(entries(reference));
  const actual = new Map(entries(translation));
  expect([...actual.keys()].sort()).toEqual([...expected.keys()].sort());
  for (const [key, text] of expected) {
    expect(actual.get(key), key).toBeTruthy();
    expect(variables(actual.get(key)!), key).toEqual(variables(text));
  }
}
