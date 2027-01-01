import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { isRouteErrorResponse, Link, Outlet, useMatches, useRouteLoaderData } from 'react-router';
import { Assistant } from '@/components/Assistant';
import { ErrorPage } from '@/components/ErrorPage';
import { HotelProvider, HotelQuestion } from '@/components/Hotel';
import { I18n } from '@/components/I18n';
import { SiteHeader } from '@/components/SiteHeader';
import { euroRate } from '@/lib/euroRate.server';
import { isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { loader as rootLoader } from '@/root';
import type { ReactNode } from 'react';
import type { Route } from './+types/language-layout';

export async function loader({ params }: Route.LoaderArgs) {
  if (!isLanguage(params.lang)) throw new Response(null, { status: 404 });
  return { euroRate: await euroRate() };
}

function Frame({ children, overPhoto = false }: { children: ReactNode; overPhoto?: boolean }) {
  const root = useRouteLoaderData<typeof rootLoader>('root');
  const siteName = root?.siteName ?? '';
  const [queries] = useState(() => new QueryClient());
  return (
    <I18n language={useLanguage()} siteName={siteName}>
      <QueryClientProvider client={queries}>
        <HotelProvider>
          <div className="relative flex min-h-dvh flex-col">
            <SiteHeader siteName={siteName} overPhoto={overPhoto} />
            <main id="content" className="on-light flex-1">{children}</main>
            <HotelQuestion />
            <Footer />
            {root?.assistant && <Assistant />}
          </div>
        </HotelProvider>
      </QueryClientProvider>
    </I18n>
  );
}

function Footer() {
  const { t } = useTranslation();
  const language = useLanguage();
  const link = 'inline-flex min-h-11 items-center underline underline-offset-4';
  return (
    <footer className="on-dark bg-deep pt-8 pb-24 text-sm text-white/80">
      <div className="page flex flex-wrap items-center gap-x-8">
        <p className="me-auto">{t('footer.note')}</p>
        {([['contact', 'contact.title'], ['terms', 'legal.terms'], ['privacy', 'legal.privacy'], ['credits', 'credits.title']] as const).map(([page, name]) => (
          <Link key={page} className={link} to={`/${language}/${page}`}>{t(name)}</Link>
        ))}
        <a className={link} href={`/backoffice/${language}/application`}>{t('footer.provider')}</a>
      </div>
    </footer>
  );
}

export default function LanguageLayout() {
  const overPhoto = useMatches().some(({ handle }) => (handle as { overPhoto?: boolean } | undefined)?.overPhoto);
  return <Frame overPhoto={overPhoto}><Outlet /></Frame>;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  const notFound = isRouteErrorResponse(error) && error.status === 404;
  return <Frame><ErrorPage kind={notFound ? 'notFound' : 'unavailable'} /></Frame>;
}
