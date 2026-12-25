import { useTranslation } from 'react-i18next';
import { Link, Outlet } from 'react-router-dom';
import { LanguageSwitcher } from '@/components/LanguageSwitcher';

export function RootLayout() {
  const { t } = useTranslation();

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      <header className="bg-white border-b border-slate-200 sticky top-0 z-40">
        <div className="container mx-auto max-w-6xl px-4 h-16 flex items-center justify-between">
          <Link to="/" className="text-xl font-bold text-emerald-600 flex items-center gap-2">
            <span>🇹🇳</span> Explore Tunisia
          </Link>
          <nav className="hidden md:flex items-center gap-6" aria-label="Main">
            <Link to="/" className="text-slate-600 hover:text-emerald-600 font-medium">
              {t('nav.home', 'Home')}
            </Link>
            <Link to="/activities" className="text-slate-600 hover:text-emerald-600 font-medium">
              {t('nav.explore', 'Explore')}
            </Link>
            <Link to="/bookings" className="text-slate-600 hover:text-emerald-600 font-medium">
              {t('nav.bookings', 'My Bookings')}
            </Link>
          </nav>
          <div className="flex items-center gap-4">
            <Link
              to="/notifications"
              className="p-2 text-slate-600 hover:text-slate-900 rounded-lg hover:bg-slate-100 relative"
            >
              <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9" />
              </svg>
            </Link>
            <Link
              to="/profile"
              className="p-2 text-slate-600 hover:text-slate-900 rounded-lg hover:bg-slate-100"
            >
              <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
              </svg>
            </Link>
            <LanguageSwitcher />
          </div>
        </div>
      </header>
      <main className="flex-1">
        <Outlet />
      </main>
      <footer className="bg-white border-t border-slate-200 py-8">
        <div className="container mx-auto max-w-6xl px-4 text-center text-slate-500 text-sm">
          <p>© {new Date().getFullYear()} Explore Tunisia. All rights reserved.</p>
        </div>
      </footer>
    </div>
  );
}
