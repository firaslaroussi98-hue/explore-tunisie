import { expect, it } from 'vitest';
import { textFor } from './activity';

it('shows the original text, and says so, when there is no translation', () => {
  const texts = { FR: { title: 'Sortie en mer' }, AR: { title: 'جولة بحرية' } };
  expect(textFor(texts, 'FR', 'ar')).toEqual({ text: texts.AR, language: 'ar', isOriginal: false });
  expect(textFor(texts, 'FR', 'en')).toEqual({ text: texts.FR, language: 'fr', isOriginal: true });
});
