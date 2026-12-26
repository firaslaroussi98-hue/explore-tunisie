import type { ReactNode } from 'react';
import { formatDuration, formatMoney } from '@shared/format';
import { kinds, outings, photos, words, type Outing, type ScreenProps, type Shown } from './data';

/* Direction A. The photo sells the outing: full screens, few words, and the page gets darker as you go down, like water. */

function Header({ language, go, over = false }: ScreenProps & { over?: boolean }) {
  const t = words[language];
  return (
    <header className={`${over ? 'absolute inset-x-0 top-0 z-10 text-white' : 'bg-abyss text-white'}`}>
      <div className="mx-auto flex max-w-7xl items-center gap-6 px-5 py-4">
        <a href={go('home')} className="me-auto text-lg font-semibold">{t.site}</a>
        <a href={go('search')} className="inline-flex min-h-11 items-center">{t.activities}</a>
        <span lang={language === 'fr' ? 'ar' : 'fr'} className="inline-flex min-h-11 items-center">{t.otherLanguage}</span>
        <span className="hidden min-h-11 items-center sm:inline-flex">{t.signIn}</span>
      </div>
    </header>
  );
}

function Footer({ language }: { language: Shown }) {
  return <footer className="bg-abyss px-5 pb-10 pt-6 text-center text-sm text-white/70">{words[language].site}</footer>;
}

function Tile({ outing, language, go, shape, light = false }: ScreenProps & { outing: Outing; shape: string; light?: boolean }) {
  return (
    <article className="group relative">
      <img src={photos[outing.photo]} alt={outing.alt[language]} className={`w-full object-cover sm:rounded-sm ${shape}`} />
      <div className="px-5 pt-4 sm:px-0">
        <h3 className="text-xl font-medium leading-snug sm:text-2xl">
          <a href={go('activity')} className="after:absolute after:inset-0 group-hover:underline">{outing.title[language]}</a>
        </h3>
        <p className={`mt-1 ${light ? 'text-white/80' : 'text-ink/75'}`}>
          {formatDuration(outing.minutes, language)} · {formatMoney(outing.price, 'TND', language)}
        </p>
      </div>
    </article>
  );
}

const Page = ({ children }: { children: ReactNode }) => <main className="bg-white font-coast font-light text-ink">{children}</main>;

export function Home({ language, go }: ScreenProps) {
  const t = words[language];
  const [first, second, third, fourth] = [outings[0]!, outings[5]!, outings[2]!, outings[3]!];
  const tile = { language, go };
  return (
    <Page>
      <section className="relative flex min-h-[min(92svh,60rem)] items-end overflow-hidden bg-abyss text-white">
        <Header language={language} go={go} over />
        <img src={photos.arch} alt="" className="absolute inset-0 size-full object-cover" />
        <div className="shade absolute inset-0" />
        <div className="absolute inset-x-0 top-0 h-28 bg-linear-to-b from-abyss/80 to-transparent" />
        <div className="relative mx-auto w-full max-w-7xl px-5 pb-8 sm:pb-14">
          <h1 className="coast-title max-w-4xl text-[clamp(2.75rem,9vw,6.5rem)]">{t.homeTitle}</h1>
          <p className="mt-4 max-w-md text-lg">{t.homeText}</p>
          <form action={go('search')} className="mt-7 flex max-w-2xl rounded-sm bg-white text-ink" role="search">
            <label className="min-w-0 flex-1 px-4 py-2">
              <span className="block text-xs text-ink/70">{t.what}</span>
              <input name="q" className="w-full" />
            </label>
            <label className="hidden w-44 border-s border-ink/15 px-4 py-2 sm:block">
              <span className="block text-xs text-ink/70">{t.when}</span>
              <select className="w-full"><option>{t.anyDay}</option></select>
            </label>
            <a href={go('search')} className="grid min-h-14 place-items-center rounded-e-sm bg-glow px-6 font-medium text-abyss">{t.find}</a>
          </form>
        </div>
      </section>

      <section className="mx-auto max-w-7xl py-14 sm:px-5 sm:py-24">
        <h2 className="coast-title mb-8 px-5 text-3xl sm:px-0 sm:text-5xl">{t.outings}</h2>
        <div className="grid gap-10 sm:grid-cols-12 sm:gap-x-8 sm:gap-y-16">
          <div className="sm:col-span-7"><Tile outing={first} shape="aspect-4/5 sm:aspect-square" {...tile} /></div>
          <div className="sm:col-span-5 sm:self-end"><Tile outing={second} shape="aspect-4/3 sm:aspect-4/5" {...tile} /></div>
          <div className="sm:col-span-5"><Tile outing={third} shape="aspect-4/3 sm:aspect-4/5" {...tile} /></div>
          <div className="sm:col-span-7 sm:self-end"><Tile outing={fourth} shape="aspect-4/5 sm:aspect-4/3" {...tile} /></div>
        </div>
        <p className="mt-12 px-5 sm:px-0"><a href={go('search')} className="inline-flex min-h-12 items-center rounded-sm bg-sea px-6 font-medium text-white hover:bg-abyss">{t.seeAll}</a></p>
      </section>

      <section className="bg-sea text-white">
        <img src={photos.zembra} alt={outings[1]!.alt[language]} className="h-[70svh] max-h-[44rem] w-full object-cover" />
        <div className="mx-auto grid max-w-7xl gap-6 px-5 py-14 sm:grid-cols-2 sm:py-20">
          <h2 className="coast-title text-3xl sm:text-5xl">{t.placeTitle}</h2>
          <div className="max-w-md sm:justify-self-end">
            <p className="text-lg leading-relaxed">{t.placeText}</p>
            <p className="mt-5"><span className="inline-flex min-h-11 items-center underline underline-offset-4">{t.placeLink}</span></p>
          </div>
        </div>
      </section>

      <section className="bg-abyss text-white">
        <div className="mx-auto max-w-7xl px-5 py-14 sm:py-24">
          <h2 className="mb-4 text-lg text-white/75">{t.ideas}</h2>
          <ul>
            {kinds.map((kind) => (
              <li key={kind.fr}><a href={go('search')} className="coast-title block border-t border-white/20 py-4 text-3xl hover:text-glow sm:text-6xl">{kind[language]}</a></li>
            ))}
          </ul>
        </div>
      </section>
      <Footer language={language} />
    </Page>
  );
}

export function Search({ language, go }: ScreenProps) {
  const t = words[language];
  const filters = [[t.when, t.anyDay], [t.category, t.all], [t.price, t.anyPrice], [t.duration, t.anyTime]];
  return (
    <Page>
      <Header language={language} go={go} />
      <div className="sticky top-0 z-10 border-b border-ink/10 bg-white">
        <div className="mx-auto flex max-w-7xl gap-2 overflow-x-auto px-5 py-3">
          {filters.map(([label, value]) => (
            <label key={label} className="shrink-0 rounded-sm border border-ink/25 px-3 py-1">
              <span className="block text-xs text-ink/70">{label}</span>
              <select className="min-h-7"><option>{value}</option></select>
            </label>
          ))}
        </div>
      </div>
      <div className="mx-auto max-w-7xl pb-20 pt-8 sm:px-5 sm:pt-12">
        <h1 className="coast-title px-5 text-3xl sm:px-0 sm:text-5xl">{t.results(outings.length)}</h1>
        <h2 className="sr-only">{t.list}</h2>
        <div className="mt-8 grid gap-10 sm:grid-cols-2 sm:gap-x-6 sm:gap-y-12 lg:grid-cols-3">
          {outings.map((outing) => <Tile key={outing.id} outing={outing} language={language} go={go} shape="aspect-4/3 sm:aspect-4/5" />)}
        </div>
      </div>
      <Footer language={language} />
    </Page>
  );
}

export function Activity({ language, go }: ScreenProps) {
  const t = words[language];
  const outing = outings[0]!;
  const price = formatMoney(outing.price, 'TND', language);
  const details = [[t.included, t.includedText], [t.bring, t.bringText], [t.meet, t.meetText], [t.cancel, t.cancelText]];
  return (
    <Page>
      <section className="relative flex min-h-[78svh] items-end overflow-hidden bg-abyss text-white">
        <Header language={language} go={go} over />
        <img src={photos.cape} alt={outing.alt[language]} className="absolute inset-0 size-full object-cover" />
        <div className="shade absolute inset-0" />
        <div className="absolute inset-x-0 top-0 h-28 bg-linear-to-b from-abyss/80 to-transparent" />
        <div className="relative mx-auto w-full max-w-7xl px-5 pb-8 sm:pb-12">
          <h1 className="coast-title max-w-4xl text-[clamp(2.25rem,7vw,5rem)]">{outing.title[language]}</h1>
          <p className="mt-4 text-lg">{formatDuration(outing.minutes, language)} · {t.upTo(outing.group)}</p>
        </div>
      </section>
      <div className="mx-auto grid max-w-7xl gap-12 px-5 py-12 sm:py-20 lg:grid-cols-[1fr_22rem] lg:gap-20">
        <div>
          <p className="max-w-2xl text-xl leading-relaxed">{t.aboutText}</p>
          <p className="mt-6">{t.by} <span className="font-medium">{outing.provider[language]}</span> · {t.verified}</p>
          <div className="mt-12 grid grid-cols-2 gap-3">
            <img src={photos.water} alt={outings[5]!.alt[language]} className="aspect-4/5 size-full rounded-sm object-cover" />
            <img src={photos.beach} alt="" className="aspect-4/5 size-full rounded-sm object-cover" />
          </div>
          <h2 className="coast-title mt-14 text-3xl">{t.plan}</h2>
          <ol className="mt-5">{t.steps.map((step) => <li key={step} className="border-t border-ink/15 py-4 text-lg">{step}</li>)}</ol>
          <dl className="mt-10 grid gap-8 sm:grid-cols-2">
            {details.map(([name, text]) => <div key={name}><dt className="font-medium">{name}</dt><dd className="mt-1 text-ink/80">{text}</dd></div>)}
          </dl>
        </div>
        <aside className="hidden lg:block">
          <div className="sticky top-8 bg-surf p-7">
            <p className="text-sm">{t.from}</p>
            <p><span className="text-3xl font-semibold">{price}</span> {t.person}</p>
            <button type="button" className="mt-6 min-h-12 w-full rounded-sm bg-glow font-medium text-abyss">{t.choose}</button>
            <p className="mt-4 text-sm">{t.cancelText}</p>
          </div>
        </aside>
      </div>
      <Footer language={language} />
      <div className="sticky bottom-0 flex items-center gap-4 bg-abyss px-5 py-3 text-white lg:hidden">
        <p className="me-auto leading-tight"><span className="text-xl font-semibold">{price}</span><span className="block text-xs">{t.person}</span></p>
        <button type="button" className="min-h-12 rounded-sm bg-glow px-5 font-medium text-abyss">{t.choose}</button>
      </div>
    </Page>
  );
}
