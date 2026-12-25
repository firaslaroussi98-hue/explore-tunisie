import { expectSameTranslations } from '@shared/testing/sameTranslations';
import { it } from 'vitest';
import ar from './ar.json';
import en from './en.json';
import fr from './fr.json';

it.each([['ar', ar], ['en', en]])('%s has the same keys and variables as French', (_, translation) => {
  expectSameTranslations(fr, translation);
});
