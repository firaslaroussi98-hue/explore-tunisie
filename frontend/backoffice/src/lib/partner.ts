import { api, ApiError } from '@shared/api/client';
import type { Partner } from '@shared/api/types';

export const partnerPath = '/me/partner-application';

/** Null when this person never asked. An error when they never did and the site takes no partners. */
export async function loadPartner(): Promise<Partner | null> {
  try {
    return await api<Partner>(partnerPath);
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  }
}
