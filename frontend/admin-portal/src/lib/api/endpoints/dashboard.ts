import { apiClient } from '../client';
import type { DashboardMetrics, AnalyticsData } from '@/types';

export const dashboardApi = {
  getMetrics: () => apiClient.get<DashboardMetrics>('/admin/dashboard/metrics'),

  getAnalytics: (params: { from?: string; to?: string }) =>
    apiClient.get<AnalyticsData>('/admin/dashboard/analytics', params),

  getRecentActivities: (limit: number = 10) =>
    apiClient.get<unknown[]>('/admin/dashboard/recent-activities', { limit }),

  getAlerts: () => apiClient.get<unknown[]>('/admin/dashboard/alerts'),
};
