import { useState, useEffect } from 'react';
import { AppProviders } from './providers/AppProviders';
import { AppRouter } from './router/AppRouter';
import { initKeycloak } from '@/lib/auth/keycloak';

export function App() {
  const [authenticated, setAuthenticated] = useState<boolean | null>(null);

  useEffect(() => {
    initKeycloak().then((auth) => {
      setAuthenticated(auth);
    });
  }, []);

  if (authenticated === null) {
    return (
      <div style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: '100vh',
        fontSize: '18px',
        color: 'var(--color-text-secondary)'
      }}>
        Loading...
      </div>
    );
  }

  if (!authenticated) {
    return (
      <div style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: '100vh',
        fontSize: '18px',
        color: 'var(--color-danger)'
      }}>
        Authentication failed
      </div>
    );
  }

  return (
    <AppProviders>
      <AppRouter />
    </AppProviders>
  );
}
