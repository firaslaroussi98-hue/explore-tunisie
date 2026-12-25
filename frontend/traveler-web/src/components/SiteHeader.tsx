import { useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, NavLink, useLocation } from 'react-router';
import { languageNames, languages, translatedPath } from '@/i18n/languages';
import { csrfToken } from '@shared/api/client';
import { useLanguage } from '@/lib/useLanguage';
import { useSession } from '@shared/useSession';

export function SiteHeader({ siteName }: { siteName: string }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { data: session } = useSession();
  const { pathname, search } = useLocation();
  const link = 'inline-flex min-h-11 items-center hover:underline aria-[current=page]:underline underline-offset-8 decoration-sun decoration-2';

  return (
    <header className="bg-deep text-white">
      <a href="#content" className="sr-only focus:not-sr-only focus:absolute focus:z-10 focus:bg-white focus:p-3 focus:text-ink">{t('nav.skip')}</a>
      <div className="page flex flex-wrap items-center gap-x-6 py-2">
        <Link to={`/${language}`} className="me-auto inline-flex min-h-11 items-center text-lg font-medium">{siteName}</Link>
        <nav aria-label={t('nav.language')} className="flex gap-4 text-sm">
          {languages.map((other) => (
            <a key={other} lang={other} hrefLang={other} href={translatedPath(pathname, other) + search}
               aria-current={other === language ? 'true' : undefined}
               className="inline-flex min-h-11 items-center underline-offset-8 hover:underline aria-[current=true]:underline aria-[current=true]:decoration-sun aria-[current=true]:decoration-2">
              {languageNames[other]}
            </a>
          ))}
        </nav>
        <nav aria-label={t('nav.main')} className="flex w-full flex-wrap items-center gap-x-5 text-sm">
          <NavLink className={link} to={`/${language}/activities`}>{t('nav.explore')}</NavLink>
          {session?.authenticated && (
            <>
              <NavLink className={link} to={`/${language}/bookings`}>{t('nav.bookings')}</NavLink>
              <NavLink className={link} to={`/${language}/notifications`}>{t('nav.notifications')}</NavLink>
            </>
          )}
          <span className="ms-auto flex min-h-11 items-center gap-4">
            {session?.authenticated && <><bdi>{session.name}</bdi><SignOut /></>}
            {session && !session.authenticated && (
              <a className={link} href={`/login?returnTo=${encodeURIComponent(pathname)}`}>{t('nav.signIn')}</a>
            )}
          </span>
        </nav>
      </div>
    </header>
  );
}

/** A real form post: the gateway ends its session, then sends the browser to Keycloak to end that one. */
function SignOut() {
  const { t } = useTranslation();
  const token = useRef<HTMLInputElement>(null);
  return (
    <form method="post" action="/logout" onSubmit={() => { if (token.current) token.current.value = csrfToken(); }}>
      <input ref={token} type="hidden" name="_csrf" defaultValue="" />
      <button className="min-h-11 cursor-pointer underline-offset-8 hover:underline">{t('nav.signOut')}</button>
    </form>
  );
}
