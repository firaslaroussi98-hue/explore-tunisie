import { api, ApiError } from '@shared/api/client';
import type { ProviderApplication, ProviderDocument } from '@shared/api/types';

/** To become a provider, and to be allowed to sell trips with nights. Both have the same steps. */
export const businessPath = '/me/provider-application';
export const staysPath = '/provider/stays-application';

/** Null when this person never applied. */
export async function loadApplication(path: string): Promise<ProviderApplication | null> {
  try {
    return await api<ProviderApplication>(path);
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  }
}

export const missingDocuments = ({ requiredDocuments, documents }: ProviderApplication): ProviderDocument['type'][] =>
  requiredDocuments.filter((type) => !documents.some((document) => document.type === type && document.status === 'READY'));
