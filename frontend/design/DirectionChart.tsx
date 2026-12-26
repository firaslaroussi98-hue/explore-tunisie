import type { ReactNode } from 'react';
import { formatDuration, formatMoney } from '@shared/format';
import { outings, photos, words, type Outing, type ScreenProps } from './data';
import { SeaChart } from './SeaChart';

/* Direction B. A sea chart one can read: where it is, what it costs, who takes you. Magenta marks, as on nautical charts. */

const Page = ({ children }: { children: ReactNode }) => <main className="min-h-screen bg-white font-chart text-ink">{children}</main>;
const heading = 'font-name font-medium leading-[.95]';
const Mark = ({ id }: { id: number }) => (
  <span className="grid size-8 shrink-0 place-items-center rounded-full border-2 border-mark font-semibold text-mark">{id}</span>
);

function Header({ language, go }: ScreenProps) {
  const t = words[language];
  return (
    <header className="border-b border-ink">
      <div className="mx-auto flex max-w-7xl items-center gap-6 px-5 py-2">
        <a href={go('home')} className="me-auto font-name text-2xl font-medium">{t.site}</a>
        <a href={go('search')} className="inline-flex min-h-11 items-center">{t.activities}</a>
        <span lang={language === 'fr' ? 'ar' : 'fr'} className="inline-flex min-h-11 items-center">{t.otherLanguage}</span>
        <span className="hidden min-h-11 items-center sm:inline-flex">{t.signIn}</span>
      </div>
    </header>
  );
}
const Footer = ({ language }: Pick<ScreenProps, 'language'>) => (
  <footer className="mt-16 border-t border-ink px-5 py-8 text-center text-sm">{words[language].site}</footer>
);

/** One line of the index; its number is the one on the chart. */
function Line({ outing, language, go }: ScreenProps & { outing: Outing }) {
  const t = words[language];
  return (
    <li className="group relative grid grid-cols-[2rem_1fr_5.5rem] gap-x-4 border-t border-ink/25 py-5 sm:grid-cols-[2rem_1fr_9rem]">
      <Mark id={outing.id} />
      <div>
        <h3 className="font-name text-2xl font-medium leading-none sm:text-3xl">
          <a href={go('activity')} className="after:absolute after:inset-0 group-hover:text-mark">{outing.title[language]}</a>
        </h3>
        <p className="mt-2 hidden sm:block">{outing.summary[language]}</p>
        <p className="mt-2 font-medium">{formatMoney(outing.price, 'TND', language)} <span className="font-normal">· {formatDuration(outing.minutes, language)}</span></p>
        <p className="text-sm text-ink/75">{t.by} {outing.provider[language]}</p>
      </div>
      <img src={photos[outing.photo]} alt={outing.alt[language]} className="aspect-square w-full object-cover sm:aspect-4/3" />
    </li>
  );
}

function Filters({ language }: Pick<ScreenProps, 'language'>) {
  const t = words[language];
  return (
    <div className="grid grid-cols-2 gap-4 lg:grid-cols-1">
      {[[t.when, t.anyDay], [t.category, t.all], [t.price, t.anyPrice], [t.duration, t.anyTime], [t.group, '2'], [t.language, t.all]].map(([label, value]) => (
        <label key={label} className="block">
          <span className="text-sm">{label}</span>
          <select className="min-h-11 w-full border-b border-ink"><option>{value}</option></select>
        </label>
      ))}
    </div>
  );
}

export function Home({ language, go }: ScreenProps) {
  const t = words[language];
  return (
    <Page>
      <Header language={language} go={go} />
      <section className="mx-auto grid max-w-7xl gap-8 px-5 pt-8 lg:grid-cols-[22rem_1fr] lg:gap-12 lg:pt-12">
        <div>
          <h1 className={`${heading} text-5xl sm:text-7xl`}>{t.chartTitle}</h1>
          <p className="mt-4 max-w-md leading-relaxed">{t.chartText}</p>
          <div className="mt-6 hidden lg:block" role="search">
            <label className="block text-sm">{t.what}<input className="block min-h-11 w-full border-b border-ink text-base" /></label>
            <label className="mt-4 block text-sm">{t.when}<select className="block min-h-11 w-full border-b border-ink text-base"><option>{t.anyDay}</option></select></label>
            <a href={go('search')} className="mt-6 inline-flex min-h-12 items-center bg-mark px-7 font-medium text-white hover:bg-ink">{t.find}</a>
          </div>
        </div>
        <SeaChart language={language} href={go('activity')} />
      </section>
      <section className="mx-auto max-w-7xl px-5 pt-10 lg:pt-16">
        <h2 className="sr-only">{t.outings}</h2>
        <ul className="grid lg:grid-cols-2 lg:gap-x-12">
          {outings.map((outing) => <Line key={outing.id} outing={outing} language={language} go={go} />)}
        </ul>
      </section>
      <section className="mt-14 bg-buff">
        <div className="mx-auto grid max-w-7xl gap-8 px-5 py-12 lg:grid-cols-[22rem_1fr] lg:gap-12 lg:py-16">
          <div>
            <h2 className={`${heading} text-4xl sm:text-5xl`}>{t.who}</h2>
            <p className="mt-4 leading-relaxed">{t.whoText}</p>
          </div>
          <ul className="grid gap-x-10 sm:grid-cols-2">
            {[outings[0]!, outings[1]!, outings[2]!, outings[3]!].map((outing) => (
              <li key={outing.id} className="border-t border-ink/40 py-4">
                <p className="font-name text-2xl font-medium leading-tight">{outing.provider[language]}</p>
                <p>{outing.kind[language]} · {t.verified}</p>
              </li>
            ))}
          </ul>
        </div>
      </section>
      <section className="mx-auto grid max-w-7xl gap-6 px-5 pt-14 lg:grid-cols-[1fr_22rem] lg:gap-12">
        <img src={photos.arch} alt="" className="aspect-3/2 w-full object-cover" />
        <div className="self-end">
          <h2 className={`${heading} text-4xl`}>{t.placeTitle}</h2>
          <p className="mt-4 leading-relaxed">{t.placeText}</p>
          <p className="mt-3"><span className="inline-flex min-h-11 items-center text-mark underline underline-offset-4">{t.placeLink}</span></p>
        </div>
      </section>
      <Footer language={language} />
    </Page>
  );
}

export function Search({ language, go }: ScreenProps) {
  const t = words[language];
  return (
    <Page>
      <Header language={language} go={go} />
      <div className="mx-auto max-w-[96rem] px-5 pt-6 lg:grid lg:grid-cols-[13rem_minmax(0,1fr)_minmax(0,1.1fr)] lg:gap-10 lg:pt-10">
        <h1 className={`${heading} text-5xl lg:col-span-3`}>{t.results(outings.length)}</h1>
        <div className="mt-5 lg:hidden">
          <details className="border-y border-ink"><summary className="flex min-h-12 cursor-pointer items-center font-medium">{t.filters}</summary><div className="pb-5"><Filters language={language} /></div></details>
        </div>
        <aside className="hidden lg:block"><Filters language={language} /></aside>
        <div className="mt-6 lg:order-last lg:mt-0"><div className="lg:sticky lg:top-6"><SeaChart language={language} href={go('activity')} /></div></div>
        <div className="mt-6 lg:mt-0"><h2 className="sr-only">{t.list}</h2><ul>{outings.map((outing) => <Line key={outing.id} outing={outing} language={language} go={go} />)}</ul></div>
      </div>
      <Footer language={language} />
    </Page>
  );
}

export function Activity({ language, go }: ScreenProps) {
  const t = words[language];
  const outing = outings[0]!;
  const price = formatMoney(outing.price, 'TND', language);
  const facts = [[t.duration, formatDuration(outing.minutes, language)], [t.group, t.upTo(outing.group)], [t.meet, t.meetText],
    [t.included, t.includedText], [t.bring, t.bringText], [t.cancel, t.cancelText]];
  return (
    <Page>
      <Header language={language} go={go} />
      <div className="mx-auto max-w-7xl px-5 pt-8 lg:pt-12">
        <div className="flex items-start gap-4">
          <Mark id={outing.id} />
          <h1 className={`${heading} max-w-3xl text-5xl sm:text-7xl`}>{outing.title[language]}</h1>
        </div>
        <div className="mt-8 grid gap-10 lg:grid-cols-[1fr_24rem] lg:gap-14">
          <div>
            <img src={photos.cape} alt={outing.alt[language]} className="aspect-3/2 w-full object-cover" />
            <div className="mt-2 grid grid-cols-3 gap-2">
              {(['water', 'beach', 'port'] as const).map((name) => <img key={name} src={photos[name]} alt="" className="aspect-3/2 w-full object-cover" />)}
            </div>
            <h2 className={`${heading} mt-10 text-4xl`}>{t.about}</h2>
            <p className="mt-3 max-w-2xl text-lg leading-relaxed">{t.aboutText}</p>
            <h2 className={`${heading} mt-10 text-4xl`}>{t.plan}</h2>
            <ol className="mt-4 border-s-2 border-mark">
              {t.steps.map((step) => <li key={step} className="relative py-2 ps-6 before:absolute before:-start-[7px] before:top-4 before:size-3 before:rounded-full before:border-2 before:border-mark before:bg-white">{step}</li>)}
            </ol>
          </div>
          <aside className="space-y-8">
            <div className="hidden border border-ink p-6 lg:block">
              <p><span className="font-name text-5xl font-medium">{price}</span> {t.person}</p>
              <button type="button" className="mt-4 min-h-12 w-full bg-mark font-medium text-white hover:bg-ink">{t.choose}</button>
            </div>
            <dl>
              {facts.map(([name, text]) => <div key={name} className="grid grid-cols-[7.5rem_1fr] gap-3 border-t border-ink/25 py-3"><dt className="text-ink/75">{name}</dt><dd className="font-medium">{text}</dd></div>)}
            </dl>
            <div className="bg-buff p-6">
              <p className="text-sm">{t.who}</p>
              <p className="font-name text-3xl font-medium leading-tight">{outing.provider[language]}</p>
              <p className="mt-1">{t.verified}</p>
            </div>
            <SeaChart language={language} href={go('activity')} only={outing.id} />
          </aside>
        </div>
      </div>
      <Footer language={language} />
      <div className="sticky bottom-0 flex items-center gap-4 border-t border-ink bg-white px-5 py-3 lg:hidden">
        <p className="me-auto leading-none"><span className="font-name text-3xl font-medium">{price}</span><span className="block text-xs">{t.person}</span></p>
        <button type="button" className="min-h-12 bg-mark px-5 font-medium text-white">{t.choose}</button>
      </div>
    </Page>
  );
}
