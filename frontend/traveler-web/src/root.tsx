import type { ReactNode } from 'react';
import { data, isRouteErrorResponse, Links, Meta, Outlet, Scripts, ScrollRestoration, useParams } from 'react-router';
import type { Route } from './+types/root';
import './app.css';
import { ErrorPage } from './components/ErrorPage';
import { I18n } from './components/I18n';
import { useNonce } from './lib/nonce';
import { unlessBusy } from './lib/busy.server';
import { onBehalfOf } from './lib/visitor.server';
import { defaultLanguage, directionOf, isLanguage } from '@shared/languages';

export const middleware: Route.MiddlewareFunction[] = [({ request }, next) => unlessBusy(() => onBehalfOf(request, next) as Promise<Response>)];

export function loader() {
  return data({
    siteName: process.env.SITE_NAME ?? 'Explore Tunisia',
    assistant: process.env.ASSISTANT_ENABLED === 'true',
    publicUrl: process.env.PUBLIC_URL ?? 'http://localhost:8080',
  });
}

function useLanguage() {
  const { lang } = useParams();
  return isLanguage(lang) ? lang : defaultLanguage;
}

export function Layout({ children }: { children: ReactNode }) {
  const language = useLanguage();
  const nonce = useNonce();
  return (
    <html lang={language} dir={directionOf(language)}>
      <head>
        <meta charSet="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1" />
        <meta name="theme-color" content="#052a38" />
        <link rel="icon" href="/icon.svg" type="image/svg+xml" />
        <Meta />
        <Links nonce={nonce} />
      </head>
      <body>
        {children}
        <ScrollRestoration nonce={nonce} />
        <Scripts nonce={nonce} />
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
