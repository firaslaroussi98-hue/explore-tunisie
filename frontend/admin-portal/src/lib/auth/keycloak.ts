import Keycloak from 'keycloak-js';

const keycloakConfig = {
  url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180',
  realm: import.meta.env.VITE_KEYCLOAK_REALM || 'explore-tunisia',
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'admin-portal',
};

export const keycloak = new Keycloak(keycloakConfig);

export const initKeycloak = async (): Promise<boolean> => {
  try {
    const authenticated = await keycloak.init({
      onLoad: 'login-required',
      checkLoginIframe: false,
      pkceMethod: 'S256',
    });

    if (authenticated && keycloak.token) {
      localStorage.setItem('keycloak_token', keycloak.token);

      // Refresh token periodically
      setInterval(() => {
        keycloak
          .updateToken(70)
          .then((refreshed) => {
            if (refreshed && keycloak.token) {
              localStorage.setItem('keycloak_token', keycloak.token);
            }
          })
          .catch(() => {
            console.error('Failed to refresh token');
          });
      }, 60000);
    }

    return authenticated;
  } catch (error) {
    console.error('Keycloak initialization failed', error);
    return false;
  }
};

export const hasRole = (role: string): boolean => {
  return keycloak.hasRealmRole(role);
};

export const isAdmin = (): boolean => {
  return hasRole('ADMIN');
};

export const logout = () => {
  localStorage.removeItem('keycloak_token');
  keycloak.logout();
};

export const getUser = () => {
  return {
    id: keycloak.subject || '',
    email: keycloak.tokenParsed?.email || '',
    name: keycloak.tokenParsed?.name || '',
    roles: keycloak.realmAccess?.roles || [],
  };
};
