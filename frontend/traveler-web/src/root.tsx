import type { ReactNode } from 'react';
import { data, isRouteErrorResponse, Links, Meta, Outlet, Scripts, ScrollRestoration, useParams } from 'react-router';
import type { Route } from './+types/root';
import './app.css';
import { ErrorPage } from './components/ErrorPage';
import { I18n } from './components/I18n';
import { defaultLanguage, directionOf, isLanguage } from '@shared/languages';

export function loader() {
  return data({
    siteName: process.env.SITE_NAME ?? 'Explore Tunisia',
    publicUrl: process.env.PUBLIC_URL ?? 'http://localhost:8080',
  });
}

function useLanguage() {
  const { lang } = useParams();
  return isLanguage(lang) ? lang : defaultLanguage;
}

export function Layout({ children }: { children: ReactNode }) {
  const language = useLanguage();
  return (
    <html lang={language} dir={directionOf(language)}>
      <head>
        <meta charSet="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1" />
        <meta name="theme-color" content="#07323c" />
        <link rel="icon" href="/icon.svg" type="image/svg+xml" />
        <Meta />
        <Links />
      </head>
      <body>
        {children}
        <ScrollRestoration />
        <Scripts />
      </body>
    </html>
  );
}

export default function App() {
  return <Outlet />;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  const language = useLanguage();
  const notFound = isRouteErrorResponse(error) && error.status === 404;
  return (
    <I18n language={language} siteName="">
      <main className="on-light"><ErrorPage kind={notFound ? 'notFound' : 'unavailable'} /></main>
    </I18n>
  );
}
