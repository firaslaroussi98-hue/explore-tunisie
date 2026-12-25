import { Bell, LogOut, Globe } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { logout, getUser } from '@/lib/auth/keycloak';
import { useState } from 'react';

export function Header() {
  const { i18n } = useTranslation();
  const [showLangMenu, setShowLangMenu] = useState(false);
  const user = getUser();

  const changeLanguage = (lang: string) => {
    i18n.changeLanguage(lang);
    localStorage.setItem('language', lang);
    setShowLangMenu(false);
  };

  return (
    <header
      style={{
        height: '64px',
        backgroundColor: 'var(--color-bg)',
        borderBottom: '1px solid var(--color-border)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        padding: '0 24px',
      }}
    >
      <div style={{ flex: 1 }} />

      <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
        <button
          style={{
            background: 'transparent',
            border: 'none',
            cursor: 'pointer',
            color: 'var(--color-text-secondary)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            padding: '8px',
            borderRadius: '6px',
          }}
        >
          <Bell size={20} />
        </button>

        <div style={{ position: 'relative' }}>
          <button
            onClick={() => setShowLangMenu(!showLangMenu)}
            style={{
              background: 'transparent',
              border: 'none',
              cursor: 'pointer',
              color: 'var(--color-text-secondary)',
              display: 'flex',
              alignItems: 'center',
              gap: '6px',
              padding: '8px',
              borderRadius: '6px',
            }}
          >
            <Globe size={20} />
            <span style={{ fontSize: '14px', textTransform: 'uppercase' }}>
              {i18n.language}
            </span>
          </button>

          {showLangMenu && (
            <div
              style={{
                position: 'absolute',
                top: '100%',
                right: 0,
                marginTop: '8px',
                backgroundColor: 'var(--color-bg)',
                border: '1px solid var(--color-border)',
                borderRadius: '8px',
                boxShadow: '0 4px 6px rgba(0, 0, 0, 0.1)',
                padding: '8px',
                minWidth: '120px',
                zIndex: 1000,
              }}
            >
              {['en', 'fr', 'ar'].map((lang) => (
                <button
                  key={lang}
                  onClick={() => changeLanguage(lang)}
                  style={{
                    width: '100%',
                    padding: '8px 12px',
                    border: 'none',
                    background:
                      i18n.language === lang
                        ? 'var(--color-bg-tertiary)'
                        : 'transparent',
                    color: 'var(--color-text)',
                    fontSize: '14px',
                    textAlign: 'left',
                    cursor: 'pointer',
                    borderRadius: '4px',
                  }}
                >
                  {lang.toUpperCase()}
                </button>
              ))}
            </div>
          )}
        </div>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '12px',
            paddingLeft: '16px',
            borderLeft: '1px solid var(--color-border)',
          }}
        >
          <div style={{ textAlign: 'right' }}>
            <div style={{ fontSize: '14px', fontWeight: '500' }}>
              {user.name || user.email}
            </div>
            <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
              {user.roles.includes('ADMIN') ? 'Administrator' : 'Staff'}
            </div>
          </div>

          <button
            onClick={logout}
            style={{
              background: 'transparent',
              border: 'none',
              cursor: 'pointer',
              color: 'var(--color-text-secondary)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              padding: '8px',
              borderRadius: '6px',
            }}
          >
            <LogOut size={20} />
          </button>
        </div>
      </div>
    </header>
  );
}
