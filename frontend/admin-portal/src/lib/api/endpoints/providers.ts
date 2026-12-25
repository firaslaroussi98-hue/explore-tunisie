import { notBuilt } from '@shared/Portal';
import type {
  Provider,
  ProviderFilters,
  PaginatedResponse,
  VerificationDecision,
  SuspensionAction,
} from '@/types';

export const providersApi = {
  getProviders: (_filters: ProviderFilters): Promise<PaginatedResponse<Provider>> => notBuilt(),

  getProvider: (_id: string): Promise<Provider> => notBuilt(),

  getPendingVerifications: (_page = 1, _pageSize = 20): Promise<PaginatedResponse<Provider>> => notBuilt(),

  verifyProvider: (_decision: VerificationDecision): Promise<void> => notBuilt(),

  suspendProvider: (_action: SuspensionAction): Promise<void> => notBuilt(),

  getProviderActivities: (_providerId: string): Promise<unknown[]> => notBuilt(),

  getProviderBookings: (_providerId: string): Promise<unknown[]> => notBuilt(),
};
