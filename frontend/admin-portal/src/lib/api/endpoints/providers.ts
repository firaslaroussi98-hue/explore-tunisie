import { apiClient } from '../client';
import type {
  Provider,
  ProviderFilters,
  PaginatedResponse,
  VerificationDecision,
  SuspensionAction,
} from '@/types';

export const providersApi = {
  getProviders: (filters: ProviderFilters) =>
    apiClient.get<PaginatedResponse<Provider>>('/admin/providers', filters),

  getProvider: (id: string) =>
    apiClient.get<Provider>(`/admin/providers/${id}`),

  getPendingVerifications: (page = 1, pageSize = 20) =>
    apiClient.get<PaginatedResponse<Provider>>('/admin/providers/pending', {
      page,
      pageSize,
    }),

  verifyProvider: (decision: VerificationDecision) =>
    apiClient.post<void>('/admin/providers/verify', decision),

  suspendProvider: (action: SuspensionAction) =>
    apiClient.post<void>('/admin/providers/suspend', action),

  getProviderActivities: (providerId: string) =>
    apiClient.get<unknown[]>(`/admin/providers/${providerId}/activities`),

  getProviderBookings: (providerId: string) =>
    apiClient.get<unknown[]>(`/admin/providers/${providerId}/bookings`),
};
