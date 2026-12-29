import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useRouteLoaderData } from 'react-router';
import { fill, legalTextsOf, type Part } from '@/legal';
import type { loader as rootLoader } from '@/root';
import { formatDate } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';

interface Props {
  title: string;
  parts: Part[];
  owner: string | undefined;
  /** The day the lawyer approved it. */
  approved: string | undefined;
  /** The cancellation rules in words. */
  rules?: string[];
  children?: ReactNode;
}

/** The terms and the privacy text: plain words, with a list of parts to jump to. */
export function LegalPage({ title, parts, owner, approved, rules = [], children }: Props) {
  const { t } = useTranslation();
  const language = useLanguage();
  const site = useRouteLoaderData<typeof rootLoader>('root')?.siteName ?? '';
  const words = (text: string) => fill(text, { site, owner: owner ?? t('legal.ownerMissing') });
  const id = (index: number) => `part-${index + 1}`;
  return (
    <div className="page max-w-3xl py-12">
      <h1 className="display text-4xl sm:text-5xl">{title}</h1>
      <p className="mt-4 text-muted">{t('legal.version', { date: formatDate(legalTextsOf, language) })}</p>
      {!approved && <p role="note" className="mt-6 border-s-4 border-sun py-2 ps-5">{t('legal.draft')}</p>}
      <nav aria-label={t('legal.parts')} className="mt-8">
        <ol className="list-decimal ps-6">
          {parts.map((part, index) => <li key={part.title}><a className="inline-flex min-h-9 items-center text-sea underline underline-offset-4" href={`#${id(index)}`}>{part.title}</a></li>)}
        </ol>
      </nav>
      {parts.map((part, index) => {
        const [first, ...rest] = part.text ?? [];
        return (
          <section key={part.title} id={id(index)} className="mt-10 scroll-mt-4 space-y-4">
            <h2 className="text-2xl">{part.title}</h2>
            {first && <p>{words(first)}</p>}
            {part.rules && (rules.length > 0
              ? <ul className="list-disc space-y-2 ps-6">{rules.map((rule) => <li key={rule}>{rule}</li>)}</ul>
              : <p className="border-s-4 border-line ps-5 text-muted">{t('activity.policyUnavailable')}</p>)}
            {part.points && <ul className="list-disc space-y-2 ps-6">{part.points.map((point) => <li key={point}>{words(point)}</li>)}</ul>}
            {rest.map((text) => <p key={text}>{words(text)}</p>)}
          </section>
        );
      })}
      {children}
      <p className="mt-12"><Link className="button-quiet" to={`/${language}/contact`}>{t('contact.title')}</Link></p>
    </div>
  );
}
