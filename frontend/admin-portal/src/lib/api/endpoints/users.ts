import { apiClient } from '../client';
import type {
  User,
  UserFilters,
  PaginatedResponse,
  SuspensionAction,
} from '@/types';

export const usersApi = {
  getUsers: (filters: UserFilters) =>
    apiClient.get<PaginatedResponse<User>>('/admin/users', filters),

  getUser: (id: string) => apiClient.get<User>(`/admin/users/${id}`),

  suspendUser: (action: SuspensionAction) =>
    apiClient.post<void>('/admin/users/suspend', action),

  updateUserRole: (userId: string, role: string) =>
    apiClient.patch<void>(`/admin/users/${userId}/role`, { role }),

  getUserActivity: (userId: string) =>
    apiClient.get<unknown[]>(`/admin/users/${userId}/activity`),
};
