import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { isRouteErrorResponse, Outlet, useRouteLoaderData } from 'react-router';
import { ErrorPage } from '@/components/ErrorPage';
import { I18n } from '@/components/I18n';
import { SiteHeader } from '@/components/SiteHeader';
import { isLanguage } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import type { loader as rootLoader } from '@/root';
import type { ReactNode } from 'react';
import type { Route } from './+types/language-layout';

export function loader({ params }: Route.LoaderArgs) {
  if (!isLanguage(params.lang)) throw new Response(null, { status: 404 });
  return null;
}

function Frame({ children }: { children: ReactNode }) {
  const siteName = useRouteLoaderData<typeof rootLoader>('root')?.siteName ?? '';
  const [queries] = useState(() => new QueryClient());
  return (
    <I18n language={useLanguage()} siteName={siteName}>
      <QueryClientProvider client={queries}>
        <div className="flex min-h-dvh flex-col">
          <SiteHeader siteName={siteName} />
          <main id="content" className="on-light flex-1">{children}</main>
          <Footer />
        </div>
      </QueryClientProvider>
    </I18n>
  );
}

function Footer() {
  const { t } = useTranslation();
  const language = useLanguage();
  return (
    <footer className="mt-16 border-t border-line py-6 text-sm text-muted">
      <div className="page on-light flex flex-wrap items-center justify-between gap-x-8">
        <p>{t('footer.note')}</p>
        <a className="inline-flex min-h-11 items-center text-sea underline" href={`/backoffice/${language}/application`}>{t('footer.provider')}</a>
      </div>
    </footer>
  );
}

export default function LanguageLayout() {
  return <Frame><Outlet /></Frame>;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  const notFound = isRouteErrorResponse(error) && error.status === 404;
  return <Frame><ErrorPage kind={notFound ? 'notFound' : 'unavailable'} /></Frame>;
}
