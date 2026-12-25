import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { isRouteErrorResponse, Outlet, useRouteLoaderData } from 'react-router';
import { ErrorPage } from '@/components/ErrorPage';
import { I18n } from '@/components/I18n';
import { SiteHeader } from '@/components/SiteHeader';
import { isLanguage } from '@/i18n/languages';
import { useLanguage } from '@/lib/useLanguage';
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
  return <footer className="mt-16 border-t border-line py-6 text-sm text-muted"><p className="page">{t('footer.note')}</p></footer>;
}

export default function LanguageLayout() {
  return <Frame><Outlet /></Frame>;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  const notFound = isRouteErrorResponse(error) && error.status === 404;
  return <Frame><ErrorPage kind={notFound ? 'notFound' : 'unavailable'} /></Frame>;
}
