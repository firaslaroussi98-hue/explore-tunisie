import { useTranslation } from 'react-i18next';
import { Link, NavLink, useLocation } from 'react-router';
import { useCarry } from '@/components/Hotel';
import { languageNames, languages, translatedPath } from '@shared/languages';
import { SignOut } from '@shared/components/SignOut';
import { useLanguage } from '@shared/useLanguage';
import { useUnread } from '@shared/useNotifications';
import { useSession } from '@shared/useSession';

export function SiteHeader({ siteName, overPhoto }: { siteName: string; overPhoto: boolean }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const { data: session } = useSession();
  const unread = useUnread('TRAVELER', session?.authenticated === true);
  const { pathname, search } = useLocation();
  const carry = useCarry();
  const link = 'inline-flex min-h-11 items-center hover:underline aria-[current=page]:underline underline-offset-8 decoration-sun decoration-2';

  return (
    <header className={`text-white ${overPhoto ? 'absolute inset-x-0 top-0 z-20' : 'bg-deep'}`}>
      <a href="#content" className="sr-only focus:not-sr-only focus:absolute focus:z-10 focus:bg-white focus:p-3 focus:text-ink">{t('nav.skip')}</a>
      <div className="page flex flex-wrap items-center gap-x-6 py-2">
        <Link to={`/${language}`} className="me-auto inline-flex min-h-11 items-center text-lg font-semibold">{siteName}</Link>
        <nav aria-label={t('nav.language')} className="flex gap-4 text-sm">
          {languages.map((other) => (
            <a key={other} lang={other} hrefLang={other} href={carry(translatedPath(pathname, other) + search)}
               aria-current={other === language ? 'true' : undefined}
               // Otherwise every page would load a second font for one word.
               className="inline-flex min-h-11 items-center font-[system-ui] underline-offset-8 hover:underline aria-[current=true]:underline aria-[current=true]:decoration-sun aria-[current=true]:decoration-2">
              {languageNames[other]}
            </a>
          ))}
        </nav>
        <nav aria-label={t('nav.main')} className="flex w-full flex-wrap items-center gap-x-5 text-sm">
          <NavLink className={link} to={`/${language}/activities`}>{t('nav.explore')}</NavLink>
          {session?.authenticated && (
            <>
              <NavLink className={link} to={`/${language}/bookings`}>{t('nav.bookings')}</NavLink>
              <NavLink className={link} to={`/${language}/notifications`}>{unread > 0 ? t('nav.unread', { unread }) : t('nav.notifications')}</NavLink>
              <NavLink className={link} to={`/${language}/account`}>{t('nav.account')}</NavLink>
            </>
          )}
          <span className="ms-auto flex min-h-11 items-center gap-4">
            {session?.authenticated && <><bdi>{session.name}</bdi><SignOut className="min-h-11 cursor-pointer underline-offset-8 hover:underline">{t('nav.signOut')}</SignOut></>}
            {session && !session.authenticated && (
              <a className={link} href={`/login?returnTo=${encodeURIComponent(carry(pathname))}`}>{t('nav.signIn')}</a>
            )}
          </span>
        </nav>
      </div>
    </header>
  );
}
