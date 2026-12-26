import { useParams } from 'react-router';
import { defaultLanguage, isLanguage, type Language } from './languages';

/** The language is the first part of every address, so it can be shared and needs no storage. */
export function useLanguage(): Language {
  const { lang } = useParams();
  return isLanguage(lang) ? lang : defaultLanguage;
}
