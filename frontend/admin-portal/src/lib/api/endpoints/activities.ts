import { apiClient } from '../client';
import type {
  Activity,
  ActivityFilters,
  PaginatedResponse,
  ModerationDecision,
  SuspensionAction,
} from '@/types';

export const activitiesApi = {
  getActivities: (filters: ActivityFilters) =>
    apiClient.get<PaginatedResponse<Activity>>('/admin/activities', filters),

  getActivity: (id: string) =>
    apiClient.get<Activity>(`/admin/activities/${id}`),

  getPendingModerations: (page = 1, pageSize = 20) =>
    apiClient.get<PaginatedResponse<Activity>>('/admin/activities/pending', {
      page,
      pageSize,
    }),

  moderateActivity: (decision: ModerationDecision) =>
    apiClient.post<void>('/admin/activities/moderate', decision),

  suspendActivity: (action: SuspensionAction) =>
    apiClient.post<void>('/admin/activities/suspend', action),

  getActivityHistory: (activityId: string) =>
    apiClient.get<unknown[]>(`/admin/activities/${activityId}/history`),
};
