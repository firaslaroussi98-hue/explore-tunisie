import { describe, expect, it, vi, beforeEach } from 'vitest';
import { hasRole, isAdmin, getUser } from './keycloak';

vi.mock('keycloak-js', () => {
  const mockKeycloak = {
    hasRealmRole: vi.fn(),
    subject: 'admin-user-id',
    tokenParsed: {
      email: 'admin@explore-tunisia.tn',
      name: 'Admin User',
    },
    realmAccess: {
      roles: ['ADMIN', 'MODERATOR'],
    },
    init: vi.fn(),
    logout: vi.fn(),
  };

  return {
    default: vi.fn(() => mockKeycloak),
  };
});

describe('Admin Portal Auth & Permissions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('hasRole', () => {
    it('returns true when user has the specified role', () => {
      const { keycloak } = await import('./keycloak');
      vi.mocked(keycloak.hasRealmRole).mockReturnValue(true);

      expect(hasRole('ADMIN')).toBe(true);
      expect(keycloak.hasRealmRole).toHaveBeenCalledWith('ADMIN');
    });

    it('returns false when user does not have the specified role', () => {
      const { keycloak } = await import('./keycloak');
      vi.mocked(keycloak.hasRealmRole).mockReturnValue(false);

      expect(hasRole('SUPER_ADMIN')).toBe(false);
      expect(keycloak.hasRealmRole).toHaveBeenCalledWith('SUPER_ADMIN');
    });
  });

  describe('isAdmin', () => {
    it('checks for ADMIN role', () => {
      const { keycloak } = await import('./keycloak');
      vi.mocked(keycloak.hasRealmRole).mockReturnValue(true);

      expect(isAdmin()).toBe(true);
      expect(keycloak.hasRealmRole).toHaveBeenCalledWith('ADMIN');
    });
  });

  describe('getUser', () => {
    it('returns formatted user details', () => {
      const user = getUser();

      expect(user.id).toBe('admin-user-id');
      expect(user.email).toBe('admin@explore-tunisia.tn');
      expect(user.name).toBe('Admin User');
      expect(user.roles).toContain('ADMIN');
    });
  });
});
