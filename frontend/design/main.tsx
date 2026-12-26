import { StrictMode, useEffect, useSyncExternalStore } from 'react';
import { createRoot } from 'react-dom/client';
import '@fontsource-variable/alexandria';
import '@fontsource-variable/markazi-text';
import '@fontsource/ibm-plex-sans-arabic/400.css';
import '@fontsource/ibm-plex-sans-arabic/500.css';
import '@fontsource/ibm-plex-sans-arabic/600.css';
import './style.css';
import * as Chart from './DirectionChart';
import * as Coast from './DirectionCoast';
import { words, type Shown } from './data';

const pages = ['home', 'search', 'activity'] as const;
type PageName = (typeof pages)[number];
const names = { home: 'Accueil', search: 'Recherche', activity: 'Activité' };

function useHash() {
  return useSyncExternalStore((changed) => {
    window.addEventListener('hashchange', changed);
    return () => window.removeEventListener('hashchange', changed);
  }, () => window.location.hash);
}

function Review() {
  const hash = useHash();
  const [, first, second, third] = hash.split('/');
  const direction = first === 'b' ? 'b' : 'a';
  const page: PageName = pages.find((name) => name === second) ?? 'home';
  const language: Shown = third === 'ar' ? 'ar' : 'fr';
  useEffect(() => {
    document.documentElement.lang = language;
    document.documentElement.dir = language === 'ar' ? 'rtl' : 'ltr';
    window.scrollTo(0, 0);
  }, [hash, language]);
  const to = (d: string, p: string, l: string) => `#/${d}/${p}/${l}`;
  const Screen = (direction === 'a' ? Coast : Chart)[page === 'home' ? 'Home' : page === 'search' ? 'Search' : 'Activity'];
  const link = (label: string, href: string, on: boolean) => (
    <a key={href} href={href} aria-current={on || undefined} className="px-2 py-1 underline-offset-4 aria-[current=true]:font-bold aria-[current=true]:underline">{label}</a>
  );
  return (
    <>
      <nav dir="ltr" lang="fr" aria-label="Maquette" className="flex flex-wrap items-center gap-x-4 bg-black px-3 py-1 font-chart text-xs text-white">
        <span>{link('A La côte', to('a', page, language), direction === 'a')}{link('B La carte marine', to('b', page, language), direction === 'b')}</span>
        <span>{pages.map((name) => link(names[name], to(direction, name, language), name === page))}</span>
        <span>{link('FR', to(direction, page, 'fr'), language === 'fr')}{link('AR', to(direction, page, 'ar'), language === 'ar')}</span>
        <span lang={language} dir="auto" className="opacity-80">{words[language].example}</span>
      </nav>
      <Screen language={language} go={(name) => to(direction, name, language)} />
    </>
  );
}

createRoot(document.getElementById('root')!).render(<StrictMode><Review /></StrictMode>);
