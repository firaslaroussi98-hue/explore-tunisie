import Keycloak from 'keycloak-js';

const keycloak = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8081',
  realm: import.meta.env.VITE_KEYCLOAK_REALM || 'explore-tunisia',
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'provider-portal',
});

export const initKeycloak = async (): Promise<boolean> => {
  try {
    const authenticated = await keycloak.init({
      onLoad: 'login-required',
      checkLoginIframe: false,
      pkceMethod: 'S256',
    });

    if (authenticated) {
      // Check if user has PROVIDER role
      const hasProviderRole = keycloak.hasRealmRole('PROVIDER');
      if (!hasProviderRole) {
        throw new Error('User does not have PROVIDER role');
      }
    }

    return authenticated;
  } catch (error) {
    console.error('Failed to initialize Keycloak', error);
    throw error;
  }
};

export const getToken = (): string | undefined => {
  return keycloak.token;
};

export const refreshToken = async (): Promise<boolean> => {
  try {
    return await keycloak.updateToken(30);
  } catch {
    keycloak.login();
    return false;
  }
};

export const logout = (): void => {
  keycloak.logout();
};

export const getUser = () => {
  return {
    id: keycloak.subject,
    username: keycloak.tokenParsed?.preferred_username,
    email: keycloak.tokenParsed?.email,
    name: keycloak.tokenParsed?.name,
  };
};

export default keycloak;
