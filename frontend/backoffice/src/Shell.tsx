import { useEffect, useMemo, useState } from 'react';
import { I18nextProvider, useTranslation } from 'react-i18next';
import { Link, Navigate, NavLink, Outlet, useLocation, useParams } from 'react-router';
import { Notice } from '@shared/components/Notice';
import { SignOut } from '@shared/components/SignOut';
import { directionOf, isLanguage, languageNames, languages, translatedPath } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import { useUnread } from '@shared/useNotifications';
import { useSession } from '@shared/useSession';
import { Loaded } from './components/Loaded';
import { createI18n } from './i18n';

export function Shell() {
  const { lang } = useParams();
  const language = useLanguage();
  const i18n = useMemo(() => createI18n(language), [language]);
  useEffect(() => {
    document.documentElement.lang = language;
    document.documentElement.dir = directionOf(language);
    document.title = i18n.t('nav.title');
  }, [language, i18n]);
  if (!isLanguage(lang)) return <Navigate to="/" replace />;
  return (
    <I18nextProvider i18n={i18n}>
      <Frame />
    </I18nextProvider>
  );
}

function Frame() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { pathname, search } = useLocation();
  const session = useSession();
  const roles = session.data?.roles ?? [];
  // When the login ends, the page stays: somebody may have typed a long form.
  const [wasSignedIn, setWasSignedIn] = useState(false);
  if (session.data?.authenticated && !wasSignedIn) setWasSignedIn(true);
  const signIn = `/login?returnTo=${encodeURIComponent(`/backoffice${pathname}${search}`)}`;
  const moderates = roles.includes('MODERATOR') || roles.includes('ADMIN');
  const handlesMoney = roles.includes('FINANCE') || roles.includes('ADMIN');
  const helps = roles.includes('SUPPORT') || roles.includes('ADMIN');
  const pages = [
    ...(moderates ? ['staff/applications', 'staff/partners', 'staff/activities', 'staff/reviews', 'staff/names'] : []),
    ...(handlesMoney ? ['finance/payments', 'finance/refunds', 'finance/earnings', 'finance/partners', 'finance/euro'] : []),
    ...(helps ? ['support/bookings', 'support/suspended'] : []),
    ...(roles.includes('ADMIN') ? ['admin/users', 'admin/categories', 'admin/regions', 'admin/destinations', 'admin/failures', 'admin/audit'] : []),
    ...(roles.includes('SUPER_ADMIN') ? ['super/archive', 'super/history'] : []),
    ...(roles.includes('PROVIDER') ? ['overview', 'activities', 'sessions', 'bookings', 'reviews', 'earnings', 'profile', 'notifications'] : []),
    ...(roles.includes('PARTNER') ? ['partner', 'partner/earnings', 'notifications'] : []),
    ...(session.data?.authenticated && !moderates && !handlesMoney && !helps && !roles.includes('PROVIDER') && !roles.includes('PARTNER') ? ['application', 'notifications'] : []),
  ];
  const unread = useUnread('PROVIDER', session.data?.authenticated === true && pages.includes('notifications'));
  const link = 'inline-flex min-h-11 items-center underline-offset-8 decoration-sun decoration-2 hover:underline aria-[current=page]:underline aria-[current=true]:underline';

  return (
    <div className="flex min-h-dvh flex-col">
      <header className="bg-deep text-white">
        <a href="#content" className="sr-only focus:not-sr-only focus:absolute focus:z-10 focus:bg-white focus:p-3 focus:text-ink">{t('nav.skip')}</a>
        <div className="page flex flex-wrap items-center gap-x-6 py-2">
          <Link to={`/${language}`} className="me-auto inline-flex min-h-11 items-center text-lg font-medium">{t('nav.title')}</Link>
          <nav aria-label={t('nav.language')} className="flex gap-4 text-sm">
            {languages.map((other) => (
              <Link key={other} lang={other} to={translatedPath(pathname, other) + search}
                    aria-current={other === language ? 'true' : undefined} className={link}>
                {languageNames[other]}
              </Link>
            ))}
          </nav>
          <nav aria-label={t('nav.main')} className="flex w-full flex-wrap items-center gap-x-5 text-sm">
            {pages.map((page) => <NavLink key={page} end={page === 'partner'} className={link} to={`/${language}/${page}`}>{page === 'notifications' && unread > 0 ? t('nav.unread', { unread }) : t(`nav.${page}`)}</NavLink>)}
            <span className="ms-auto flex min-h-11 items-center gap-4">
              <a className={link} href={`/${language}`}>{t('nav.site')}</a>
              {session.data?.authenticated && (
                <>
                  <a className={link} href={`/${language}/account`}><span className="sr-only">{t('nav.account')} </span><bdi>{session.data.name}</bdi></a>
                  <SignOut className="min-h-11 cursor-pointer underline-offset-8 hover:underline">{t('nav.signOut')}</SignOut>
                </>
              )}
            </span>
          </nav>
        </div>
      </header>
      <main id="content" className="on-light page flex-1 py-10">
        <Loaded query={session}>
          {({ authenticated }) => (wasSignedIn ? (
            <>
              {!authenticated && (
                <div role="alert" className="mb-8 border-s-4 border-sun py-2 ps-5">
                  <p>{t('common.sessionEnded')}</p>
                  <a className="button mt-4" href={signIn} target="_blank" rel="noreferrer">{t('nav.signIn')}</a>
                </div>
              )}
              <Outlet />
            </>
          ) : (
            <>
              <h1 className="mb-6 text-4xl">{t('nav.title')}</h1>
              <Notice>{t('common.signInFirst')}</Notice>
              <a className="button mt-6" href={signIn}>{t('nav.signIn')}</a>
            </>
          ))}
        </Loaded>
      </main>
      <footer className="page flex flex-wrap gap-x-6 border-t border-line py-4 text-sm">
        {['contact', 'terms', 'privacy'].map((page) => <a key={page} className="inline-flex min-h-11 items-center text-sea underline underline-offset-4" href={`/${language}/${page}`}>{t(`footer.${page}`)}</a>)}
      </footer>
    </div>
  );
}
